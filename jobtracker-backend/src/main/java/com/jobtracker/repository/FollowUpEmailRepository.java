package com.jobtracker.repository;

import com.jobtracker.model.FollowUpEmail;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;

public interface FollowUpEmailRepository extends MongoRepository<FollowUpEmail, String> {
    List<FollowUpEmail> findTop20ByUserIdAndApplicationIdOrderByCreatedAtDesc(String userId, String applicationId);
    long countByUserIdAndCreatedAtAfter(String userId, Instant since);
    void deleteByUserIdAndApplicationId(String userId, String applicationId);
}
