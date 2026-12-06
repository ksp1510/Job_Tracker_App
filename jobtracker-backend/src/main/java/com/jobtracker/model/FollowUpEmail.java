package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/** An AI-drafted email about one application, for the user to edit and send themselves. */
@Data
@Document(collection = "follow_up_emails")
@CompoundIndex(name = "user_app_created_idx", def = "{'userId': 1, 'applicationId': 1, 'createdAt': -1}")
@CompoundIndex(name = "user_created_idx", def = "{'userId': 1, 'createdAt': -1}")
public class FollowUpEmail {

    public enum Purpose {
        /** No reply some time after applying. */
        FOLLOW_UP,
        /** Thanks after an interview. */
        THANK_YOU,
        /** Asking about a decision after an interview. */
        CHECK_IN,
        /** A gracious reply to a rejection. */
        KEEP_IN_TOUCH
    }

    @Id
    private String id;
    private String userId;
    private String applicationId;
    private Purpose purpose;
    private String recipientName;
    private String notes;
    private String subject;
    private String body;
    private Instant createdAt;
}
