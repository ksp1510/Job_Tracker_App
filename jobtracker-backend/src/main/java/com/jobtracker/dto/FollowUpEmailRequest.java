package com.jobtracker.dto;

import com.jobtracker.model.FollowUpEmail;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class FollowUpEmailRequest {
    @NotNull
    private FollowUpEmail.Purpose purpose;

    /** Who it's to, e.g. "Priya" or "the hiring team". Optional. */
    @Size(max = 100)
    private String recipientName;

    /** Anything to mention, e.g. "we talked about their move to Kafka". Optional. */
    @Size(max = 1000)
    private String notes;
}
