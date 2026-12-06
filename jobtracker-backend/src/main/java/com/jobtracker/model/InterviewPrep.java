package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Likely interview questions for one application, with tips grounded in the user's profile.
 * Each generation is kept; the newest is shown. It's "stale" once the profile or the
 * application's job details change.
 */
@Data
@Document(collection = "interview_preps")
@CompoundIndex(name = "user_app_created_idx", def = "{'userId': 1, 'applicationId': 1, 'createdAt': -1}")
@CompoundIndex(name = "user_created_idx", def = "{'userId': 1, 'createdAt': -1}")
public class InterviewPrep {

    public enum Category { TECHNICAL, BEHAVIOURAL, EXPERIENCE, GAP, MOTIVATION }

    @Data
    public static class Question {
        private String id;               // "q1", "q2", … stable within this prep
        private Category category;
        private String question;
        private String why;              // why an interviewer would ask it, for this job
        private List<String> tips = new ArrayList<>();
        private List<String> drawOn = new ArrayList<>(); // the candidate's real experiences to use
    }

    @Id
    private String id;
    private String userId;
    private String applicationId;

    private String profileId;
    private String profileVersion;
    private String applicationVersion;

    /** Optional note on the interview, e.g. "45-min technical with the team lead". */
    private String focus;

    private List<Question> questions = new ArrayList<>();
    /** Good questions for the candidate to ask the interviewer. */
    private List<String> questionsToAsk = new ArrayList<>();

    private Instant createdAt;
}
