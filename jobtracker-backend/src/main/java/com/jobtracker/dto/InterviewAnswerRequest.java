package com.jobtracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InterviewAnswerRequest {
    @NotBlank
    private String questionId;

    @NotBlank(message = "Write your answer first")
    @Size(min = 20, max = 4000, message = "Answers should be 20 to 4000 characters")
    private String answer;
}
