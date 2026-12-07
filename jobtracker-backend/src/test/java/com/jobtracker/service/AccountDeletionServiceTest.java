package com.jobtracker.service;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** Against the local MongoDB, in a throwaway database. S3 and Auth0 are mocked. */
class AccountDeletionServiceTest {

    private static MongoClient client;
    private static MongoTemplate mongo;
    private S3Service s3;
    private Auth0Service auth0;
    private AccountDeletionService deletion;

    @BeforeAll
    static void connect() {
        client = MongoClients.create("mongodb://localhost:27017");
        mongo = new MongoTemplate(client, "jt_account_deletion_test");
    }

    @AfterAll
    static void cleanUp() {
        mongo.getDb().drop();
        client.close();
    }

    @BeforeEach
    void seed() {
        mongo.getDb().drop();
        s3 = mock(S3Service.class);
        auth0 = mock(Auth0Service.class);
        deletion = new AccountDeletionService(mongo, s3, auth0, "bucket");
        for (String user : new String[]{"leaving", "staying"}) {
            mongo.insert(new Document("_id", user).append("email", user + "@example.com"), "users");
            for (String c : AccountDeletionService.USER_COLLECTIONS) {
                mongo.insert(new Document("userId", user), c);
            }
            mongo.insert(new Document("userId", user).append("s3Key", "resumes/" + user + ".pdf"), "files");
            mongo.insert(new Document("_id", "p-" + user).append("userId", user), "candidate_profiles");
            mongo.insert(new Document("_id", "profile:p-" + user), "embeddings");
            mongo.insert(new Document("_id", user).append("bonusCredits", 50), "credit_accounts");
            mongo.insert(new Document("userId", user).append("status", "PAID"), "payment_orders");
            mongo.insert(new Document("userId", user).append("name", "N").append("email", "e").append("message", "hi"), "feedback");
        }
        mongo.insert(new Document("_id", "job:1"), "embeddings");
    }

    private long count(String collection, String user) {
        return mongo.count(Query.query(org.springframework.data.mongodb.core.query.Criteria.where("userId").is(user)), collection);
    }

    @Test
    void deletesEverythingOfTheUserAndNothingElse() {
        var result = deletion.deleteEverything("leaving");

        for (String c : AccountDeletionService.USER_COLLECTIONS) {
            assertThat(count(c, "leaving")).as(c).isZero();
            assertThat(count(c, "staying")).as(c).isPositive();
        }
        assertThat(mongo.findById("leaving", Document.class, "users")).isNull();
        assertThat(mongo.findById("leaving", Document.class, "credit_accounts")).isNull();
        assertThat(mongo.findById("profile:p-leaving", Document.class, "embeddings")).isNull();
        assertThat(mongo.findById("staying", Document.class, "users")).isNotNull();
        assertThat(mongo.findById("profile:p-staying", Document.class, "embeddings")).isNotNull();
        assertThat(mongo.findById("job:1", Document.class, "embeddings")).isNotNull();

        assertThat(count("payment_orders", "leaving")).isEqualTo(1);           // kept for accounting
        Document anonymous = mongo.findOne(Query.query(org.springframework.data.mongodb.core.query.Criteria
                .where("message").is("hi").and("userId").exists(false)), Document.class, "feedback");
        assertThat(anonymous).isNotNull();
        assertThat(anonymous.containsKey("email")).isFalse();
        assertThat(anonymous.containsKey("name")).isFalse();

        verify(s3).deleteFile("bucket", "resumes/leaving.pdf");
        verify(s3, never()).deleteFile("bucket", "resumes/staying.pdf");
        verify(auth0).deleteUser("leaving");
        assertThat(result.filesDeleted()).isEqualTo(1);
        assertThat(result.signInDeleted()).isTrue();
    }

    @Test
    void s3OrAuth0FailuresDontStopTheDeletion() {
        doThrow(new RuntimeException("s3 down")).when(s3).deleteFile(eq("bucket"), anyString());
        doThrow(new RuntimeException("no scope")).when(auth0).deleteUser("leaving");

        var result = deletion.deleteEverything("leaving");

        assertThat(result.fileErrors()).isEqualTo(1);
        assertThat(result.signInDeleted()).isFalse();
        assertThat(mongo.findById("leaving", Document.class, "users")).isNull();
        assertThat(count("applications", "leaving")).isZero();
    }
}
