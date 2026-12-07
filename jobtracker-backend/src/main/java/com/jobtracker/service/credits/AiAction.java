package com.jobtracker.service.credits;

/** The AI actions that cost credits, with their default price. Prices can be changed in settings (credits.costs). */
public enum AiAction {
    RESUME_PROFILE("resume-profile", "Build profile from resume", 5),
    COVER_LETTER("cover-letter", "Cover letter", 3),
    INTERVIEW_QUESTIONS("interview-questions", "Interview questions", 3),
    FIT_ANALYSIS("fit-analysis", "Fit analysis", 2),
    RESUME_BULLETS("resume-bullets", "Resume bullets", 2),
    ANSWER_FEEDBACK("answer-feedback", "Interview answer feedback", 1),
    FOLLOW_UP_EMAIL("follow-up-email", "Follow-up email", 1),
    MATCH_EXPLANATION("match-explanation", "Match explanation", 1);

    private final String key;
    private final String label;
    private final int defaultCost;

    AiAction(String key, String label, int defaultCost) {
        this.key = key;
        this.label = label;
        this.defaultCost = defaultCost;
    }

    /** The settings key, e.g. credits.costs.cover-letter. */
    public String key() { return key; }

    public String label() { return label; }

    public int defaultCost() { return defaultCost; }
}
