package com.jobtracker.repository;

import com.jobtracker.model.InterviewAnswer;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface InterviewAnswerRepository extends MongoRepository<InterviewAnswer, String> {
    List<InterviewAnswer> findTop100ByUserIdAndPrepIdOrderByCreatedAtDesc(String userId, String prepId);
    long countByUserIdAndCreatedAtAfter(String userId, Instant since);
    void deleteByUserIdAndApplicationId(String userId, String applicationId);
}
