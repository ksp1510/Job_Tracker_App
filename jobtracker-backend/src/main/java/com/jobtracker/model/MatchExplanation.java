package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/** An AI explanation of how well one job fits the user's profile, cached per profile version. */
@Data
@Document(collection = "match_explanations")
@CompoundIndex(name = "user_job_idx", def = "{'userId': 1, 'jobId': 1}")
@CompoundIndex(name = "user_created_idx", def = "{'userId': 1, 'createdAt': -1}")
public class MatchExplanation {
    @Id
    private String id;
    private String userId;
    private String jobId;
    private String profileId;
    private String profileVersion;   // profile edit time, so corrections produce a fresh explanation
    private String fitSummary;
    private List<String> strengths;
    private List<String> gaps;
    private List<String> suggestions;
    private String model;
    private Instant createdAt;
}
