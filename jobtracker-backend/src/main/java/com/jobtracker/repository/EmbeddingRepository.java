package com.jobtracker.repository;

import com.jobtracker.model.Embedding;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface EmbeddingRepository extends MongoRepository<Embedding, String> {
}
