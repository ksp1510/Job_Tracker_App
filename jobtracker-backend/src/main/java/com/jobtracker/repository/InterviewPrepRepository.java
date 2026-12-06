package com.jobtracker.repository;

import com.jobtracker.model.InterviewPrep;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.Optional;

public interface InterviewPrepRepository extends MongoRepository<InterviewPrep, String> {
    Optional<InterviewPrep> findTopByUserIdAndApplicationIdOrderByCreatedAtDesc(String userId, String applicationId);
    long countByUserIdAndCreatedAtAfter(String userId, Instant since);
    void deleteByUserIdAndApplicationId(String userId, String applicationId);
}
