package com.jobtracker.repository;

import com.jobtracker.model.ApplicationAssist;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.Optional;

public interface ApplicationAssistRepository extends MongoRepository<ApplicationAssist, String> {

    Optional<ApplicationAssist> findTopByUserIdAndApplicationIdAndKindOrderByCreatedAtDesc(
            String userId, String applicationId, ApplicationAssist.Kind kind);

    long countByUserIdAndCreatedAtAfter(String userId, Instant since);

    void deleteByUserIdAndApplicationId(String userId, String applicationId);
}
