package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** A practice answer to one interview prep question, with AI feedback. */
@Data
@Document(collection = "interview_answers")
@CompoundIndex(name = "user_prep_created_idx", def = "{'userId': 1, 'prepId': 1, 'createdAt': -1}")
@CompoundIndex(name = "user_created_idx", def = "{'userId': 1, 'createdAt': -1}")
public class InterviewAnswer {

    @Id
    private String id;
    private String userId;
    private String applicationId;
    private String prepId;
    private String questionId;
    private String question;         // copied, so the answer still reads well on its own

    private String answer;           // what the user wrote

    private Integer score;           // 1-5
    private String summary;
    private List<String> strengths = new ArrayList<>();
    private List<String> improvements = new ArrayList<>();
    /** A stronger version using only facts from the answer and the profile. */
    private String improvedAnswer;

    private Instant createdAt;
}
