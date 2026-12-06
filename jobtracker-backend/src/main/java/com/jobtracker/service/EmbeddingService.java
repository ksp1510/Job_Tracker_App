package com.jobtracker.service;

import com.jobtracker.model.CandidateProfile;
import com.jobtracker.model.Embedding;
import com.jobtracker.model.JobListing;
import com.jobtracker.repository.EmbeddingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Embeddings for jobs and candidate profiles, cached in Mongo. A vector is computed once and
 * reused until the text it was made from (or the model) changes.
 */
@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);
    static final int BATCH_SIZE = 64;
    private static final int MAX_DESCRIPTION_CHARS = 4000;

    private final OpenAIService openAI;
    private final EmbeddingRepository repository;

    public EmbeddingService(OpenAIService openAI, EmbeddingRepository repository) {
        this.openAI = openAI;
        this.repository = repository;
    }

    public boolean isAvailable() {
        return openAI.isConfigured();
    }

    public double[] forProfile(CandidateProfile profile) {
        return vectors("profile", Map.of(profile.getId(), profileText(profile))).get(profile.getId());
    }

    public Map<String, double[]> forJobs(List<JobListing> jobs) {
        Map<String, String> texts = new LinkedHashMap<>();
        for (JobListing j : jobs) texts.put(j.getId(), jobText(j));
        return vectors("job", texts);
    }

    /** refId → vector for every entry in texts, embedding only what's missing or changed. */
    Map<String, double[]> vectors(String kind, Map<String, String> textsByRefId) {
        String model = openAI.embeddingModel();
        Map<String, String> hashes = new HashMap<>();
        textsByRefId.forEach((refId, text) -> hashes.put(refId, sha256(model + "\n" + text)));

        List<String> ids = textsByRefId.keySet().stream().map(r -> Embedding.idFor(kind, r)).toList();
        Map<String, Embedding> cached = new HashMap<>();
        repository.findAllById(ids).forEach(e -> cached.put(e.getRefId(), e));

        Map<String, double[]> out = new HashMap<>();
        List<String> todo = new ArrayList<>();
        for (String refId : textsByRefId.keySet()) {
            Embedding e = cached.get(refId);
            if (e != null && model.equals(e.getModel()) && hashes.get(refId).equals(e.getTextHash()) && e.getVector() != null) {
                out.put(refId, e.getVector());
            } else {
                todo.add(refId);
            }
        }

        for (int start = 0; start < todo.size(); start += BATCH_SIZE) {
            List<String> batch = todo.subList(start, Math.min(todo.size(), start + BATCH_SIZE));
            List<double[]> vectors = openAI.embed(batch.stream().map(textsByRefId::get).toList());
            List<Embedding> toSave = new ArrayList<>();
            for (int i = 0; i < batch.size(); i++) {
                String refId = batch.get(i);
                Embedding e = new Embedding();
                e.setId(Embedding.idFor(kind, refId));
                e.setKind(kind);
                e.setRefId(refId);
                e.setModel(model);
                e.setTextHash(hashes.get(refId));
                e.setVector(vectors.get(i));
                e.setCreatedAt(Instant.now());
                toSave.add(e);
                out.put(refId, vectors.get(i));
            }
            repository.saveAll(toSave);
        }
        if (!todo.isEmpty()) log.info("Embedded {} new {} text(s)", todo.size(), kind);
        return out;
    }

    static String profileText(CandidateProfile p) {
        StringBuilder sb = new StringBuilder();
        append(sb, "Titles", join(p.getTitles()));
        append(sb, "Skills", join(p.getSkills()));
        append(sb, "Technologies", join(p.getTechnologies()));
        if (p.getTotalExperienceMonths() != null) {
            append(sb, "Experience", String.format(java.util.Locale.ROOT, "%.1f years", p.getTotalExperienceMonths() / 12.0));
        }
        append(sb, "Summary", p.getSummary());
        return sb.toString().strip();
    }

    static String jobText(JobListing j) {
        StringBuilder sb = new StringBuilder();
        append(sb, "Title", j.getTitle());
        append(sb, "Company", j.getCompany());
        append(sb, "Level", j.getExperienceLevel());
        append(sb, "Type", j.getJobType());
        append(sb, "Skills", join(j.getSkills()));
        String d = j.getDescription();
        if (d != null && d.length() > MAX_DESCRIPTION_CHARS) d = d.substring(0, MAX_DESCRIPTION_CHARS);
        append(sb, "Description", d);
        return sb.toString().strip();
    }

    public static double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length != b.length || a.length == 0) return 0.0;
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return (na == 0 || nb == 0) ? 0.0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private static void append(StringBuilder sb, String label, String value) {
        if (value != null && !value.isBlank()) sb.append(label).append(": ").append(value.strip()).append('\n');
    }

    private static String join(List<String> values) {
        return values == null ? null : values.stream().filter(v -> v != null && !v.isBlank()).collect(Collectors.joining(", "));
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
