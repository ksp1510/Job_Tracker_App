package com.jobtracker.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ApplicationAssistRequest {
    /** Optional guidance, e.g. "keep it short" or "mention my open-source work". */
    @Size(max = 500)
    private String instructions;
    /** Make a new one even if an up-to-date result exists. */
    private boolean regenerate;
}
