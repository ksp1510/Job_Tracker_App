package com.jobtracker.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InterviewPrepRequest {
    /** Optional note on the interview, e.g. "45-min technical with the team lead". */
    @Size(max = 500)
    private String focus;
    /** Make new questions even if up-to-date ones exist. */
    private boolean regenerate;
}
