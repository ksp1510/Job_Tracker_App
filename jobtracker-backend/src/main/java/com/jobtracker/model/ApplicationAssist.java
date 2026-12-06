package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * AI help for one application: a fit analysis, tailored resume bullets, or a cover letter draft.
 * Each generation is kept; the newest per kind is shown. It's "stale" once the profile or the
 * application's job details change.
 */
@Data
@Document(collection = "application_assists")
@CompoundIndex(name = "user_app_kind_idx", def = "{'userId': 1, 'applicationId': 1, 'kind': 1, 'createdAt': -1}")
@CompoundIndex(name = "user_created_idx", def = "{'userId': 1, 'createdAt': -1}")
public class ApplicationAssist {

    public enum Kind { FIT, BULLETS, COVER_LETTER }

    public enum FitRating { STRONG, GOOD, PARTIAL, WEAK }

    @Data
    public static class Bullet {
        private String role;      // "Backend Engineer at Acme"
        private String text;      // the tailored bullet
        private String basedOn;   // the original resume bullet it rewrites
    }

    @Id
    private String id;
    private String userId;
    private String applicationId;
    private Kind kind;
    private String profileId;
    private String profileVersion;
    private String applicationVersion;
    private String instructions;   // the user's optional guidance for this generation

    // FIT
    private FitRating fitRating;
    private String fitSummary;
    private List<String> strengths;
    private List<String> gaps;
    private List<String> suggestions;

    // BULLETS
    private List<Bullet> bullets;

    // COVER_LETTER
    private String coverLetter;

    private Instant createdAt;
}
