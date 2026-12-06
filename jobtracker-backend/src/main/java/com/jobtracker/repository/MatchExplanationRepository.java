package com.jobtracker.repository;

import com.jobtracker.model.MatchExplanation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.Optional;

public interface MatchExplanationRepository extends MongoRepository<MatchExplanation, String> {

    Optional<MatchExplanation> findTopByUserIdAndJobIdAndProfileIdAndProfileVersionOrderByCreatedAtDesc(
            String userId, String jobId, String profileId, String profileVersion);

    long countByUserIdAndCreatedAtAfter(String userId, Instant since);
}
