package com.jobtracker.service;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Deletes everything a user has in CareerTrackr when they delete their account: their content,
 * uploaded files (S3), AI results, credits and sign-in identity. Payment orders are kept, as
 * accounting law requires, and feedback is kept without the name, email or account link.
 */
@Service
public class AccountDeletionService {

    private static final Logger log = LoggerFactory.getLogger(AccountDeletionService.class);

    /** Collections whose documents belong to one user through a "userId" field. */
    static final List<String> USER_COLLECTIONS = List.of(
            "applications", "application_assists", "candidate_profiles", "files", "follow_up_emails",
            "interview_answers", "interview_preps", "job_searches", "match_explanations", "notifications",
            "notification_preferences", "parsed_resumes", "saved_jobs", "credit_transactions");

    private final MongoTemplate mongo;
    private final S3Service s3;
    private final Auth0Service auth0;
    private final String bucket;

    public AccountDeletionService(MongoTemplate mongo, S3Service s3, Auth0Service auth0,
                                  @Value("${aws.s3.bucket:job-tracker-app-v0.1}") String bucket) {
        this.mongo = mongo;
        this.s3 = s3;
        this.auth0 = auth0;
        this.bucket = bucket;
    }

    public record Result(long documentsDeleted, int filesDeleted, int fileErrors, boolean signInDeleted) {}

    public Result deleteEverything(String userId) {
        Query mine = Query.query(Criteria.where("userId").is(userId));

        // Uploaded files in S3. A failure is logged and doesn't stop the rest of the deletion.
        int filesDeleted = 0, fileErrors = 0;
        for (Document f : mongo.find(mine, Document.class, "files")) {
            String key = f.getString("s3Key");
            if (key == null || key.isBlank()) continue;
            try {
                s3.deleteFile(bucket, key);
                filesDeleted++;
            } catch (RuntimeException e) {
                fileErrors++;
                log.error("Account deletion: couldn't delete S3 object {} for user {}", key, userId, e);
            }
        }

        // Profile embeddings are keyed "profile:<profileId>", not by user.
        long deleted = 0;
        List<String> embeddingIds = mongo.find(mine, Document.class, "candidate_profiles").stream()
                .map(p -> "profile:" + p.get("_id")).toList();
        if (!embeddingIds.isEmpty()) {
            deleted += mongo.remove(Query.query(Criteria.where("_id").in(embeddingIds)), "embeddings").getDeletedCount();
        }

        for (String collection : USER_COLLECTIONS) {
            deleted += mongo.remove(mine, collection).getDeletedCount();
        }
        deleted += mongo.remove(Query.query(Criteria.where("_id").is(userId)), "credit_accounts").getDeletedCount();
        mongo.updateMulti(mine, new Update().unset("userId").unset("name").unset("email"), "feedback");
        deleted += mongo.remove(Query.query(Criteria.where("_id").is(userId)), "users").getDeletedCount();

        boolean signInDeleted = false;
        try {
            auth0.deleteUser(userId);
            signInDeleted = true;
        } catch (RuntimeException e) {
            log.error("Account deletion: couldn't delete Auth0 user {}; delete it in the Auth0 dashboard", userId, e);
        }

        log.info("Deleted account {}: {} documents, {} files ({} file errors), sign-in deleted: {}",
                userId, deleted, filesDeleted, fileErrors, signInDeleted);
        return new Result(deleted, filesDeleted, fileErrors, signInDeleted);
    }
}
