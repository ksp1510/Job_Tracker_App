package com.jobtracker.model;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * A cached embedding vector, kept apart from the documents it describes so that API
 * responses for jobs and profiles don't carry hundreds of numbers each.
 * id = kind + ":" + refId, e.g. "job:665f…" or "profile:665f…".
 */
@Data
@Document(collection = "embeddings")
public class Embedding {
    @Id
    private String id;
    private String kind;
    private String refId;
    private String model;      // e.g. text-embedding-3-small@512
    private String textHash;   // SHA-256 of the embedded text; a change triggers re-embedding
    private double[] vector;
    private Instant createdAt;

    public static String idFor(String kind, String refId) {
        return kind + ":" + refId;
    }
}
