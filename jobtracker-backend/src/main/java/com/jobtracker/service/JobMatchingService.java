package com.jobtracker.service;

import com.jobtracker.dto.jobmatch.JobMatchResult;
import com.jobtracker.model.CandidateProfile;
import com.jobtracker.model.JobListing;
import com.jobtracker.repository.JobListingRepository;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class JobMatchingService {

    private final JobListingRepository jobListingRepository;
    private final EmbeddingService embeddingService;

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(JobMatchingService.class);

    // Combined score = SEMANTIC_WEIGHT * meaning + (1 - SEMANTIC_WEIGHT) * keywords.
    static final double SEMANTIC_WEIGHT = 0.7;
    // Cosine similarity of text-embedding-3-small (512 dims) vectors for profile/job pairs.
    // Measured 2026-12-06 on a real profile: unrelated jobs (other fields) 0.47-0.55, related
    // developer jobs 0.65-0.76. Map 0.35 (unrelated) .. 0.80 (very close) onto 0..1.
    static final double COSINE_FLOOR = 0.35;
    static final double COSINE_CEILING = 0.80;
    // Keyword F1 scores rarely exceed ~0.5 even for strong matches; map 0..0.5 onto 0..1.
    // Only used for jobs where no known skills were found.
    static final double KEYWORD_CEILING = 0.5;
    // With skills: keyword score = SKILL_WEIGHT * skill coverage + (1 - SKILL_WEIGHT) * title similarity.
    static final double SKILL_WEIGHT = 0.7;
    private static final int MAX_MATCHED_SHOWN = 15;
    private static final int MAX_MISSING_SHOWN = 10;

    private static final Set<String> STOPWORDS = Set.of(
        "a","an","and","or","the","to","of","in","on","for","with","as","at","by","from",
        "is","are","was","were","be","been","being",
        "this","that","these","those",
        "we","our","you","your","they","their","them",
        "will","can","may","must","should","could","would",

        // generic resume/job filler (job-agnostic)
        "across","communication","skilled","experienced","experience",
        "strong","excellent","good","great",
        "team","member","work","working",
        "role","responsibilities","requirements","required",
        "skills","skill","years","year",
        "technical","technologies","technology",
        "user","customers","customer",
        "variety","functional","cross","two",

        // common verbs that add noise
        "using","used","use","develop","developed","design","designed",
        "implement","implemented","provide","provided","support","supporting"
    );




    public List<JobMatchResult> matchTopJobs(CandidateProfile profile, int limit) {
        int pool = Math.min(Math.max(limit * 30, 200), 2000);
        Pageable p = PageRequest.of(0, pool, Sort.by(Sort.Direction.DESC, "postedDate"));

        List<JobListing> jobs = jobListingRepository.findByIsActiveTrue(p);

        // Dedupe (externalId preferred, fallback to title+company+location)
        Map<String, JobListing> unique = new LinkedHashMap<>();
        for (JobListing j : jobs) {
            String key = (j.getExternalId() != null && !j.getExternalId().isBlank())
                    ? "ext:" + j.getExternalId()
                    : "tcl:" + norm(j.getTitle()) + "|" + norm(j.getCompany()) + "|" + norm(j.getLocation());
            unique.putIfAbsent(key, j);
        }

        List<JobListing> candidates = new ArrayList<>(unique.values());
        Map<String, double[]> jobVectors = Map.of();
        double[] profileVector = null;
        if (embeddingService.isAvailable() && !candidates.isEmpty()) {
            try {
                profileVector = embeddingService.forProfile(profile);
                jobVectors = embeddingService.forJobs(candidates);
            } catch (Exception e) {
                log.warn("Meaning-based matching unavailable, using keywords only: {}", e.getMessage());
                profileVector = null;
            }
        }

        final double[] pv = profileVector;
        final Map<String, double[]> jv = jobVectors;
        final Set<String> candidateSkills = candidateSkills(profile);
        return candidates.stream()
                .map(j -> {
                    JobMatchResult r = score(profile, candidateSkills, j);
                    double keyword = r.getKeywordScore();
                    double[] v = pv == null ? null : jv.get(j.getId());
                    if (v != null) {
                        double cos = EmbeddingService.cosine(pv, v);
                        double semantic = clamp01((cos - COSINE_FLOOR) / (COSINE_CEILING - COSINE_FLOOR));
                        r.setSemanticScore(round3(semantic));
                        r.setScore(round3(SEMANTIC_WEIGHT * semantic + (1 - SEMANTIC_WEIGHT) * keyword));
                    } else {
                        r.setScore(round3(keyword));
                    }
                    return r;
                })
                .sorted(Comparator.comparingDouble(JobMatchResult::getScore).reversed())
                .limit(limit)
                .toList();
    }

    private static double clamp01(double x) {
        return Math.max(0.0, Math.min(1.0, x));
    }


    /** The candidate's known skills (lower case), from the profile's skills, technologies, titles and summary. */
    static Set<String> candidateSkills(CandidateProfile p) {
        List<String> texts = new ArrayList<>();
        if (p.getSkills() != null) texts.addAll(p.getSkills());
        if (p.getTechnologies() != null) texts.addAll(p.getTechnologies());
        if (p.getTitles() != null) texts.addAll(p.getTitles());
        texts.add(p.getSummary());
        Set<String> out = new HashSet<>();
        SkillCatalog.find(texts).forEach(s -> out.add(s.toLowerCase(Locale.ROOT)));
        // Keep the profile's own entries too, for job skill lists with skills the catalogue doesn't know.
        for (String s : texts.subList(0, texts.size() - 1)) {
            if (s != null && !s.isBlank()) out.add(s.strip().toLowerCase(Locale.ROOT));
        }
        return out;
    }

    // Skills found in job text, by job id and text: descriptions don't change, and every
    // matches request scores the same few hundred jobs. Bounded, least recently used out first.
    private static final int SKILL_CACHE_SIZE = 5000;
    private static final Map<String, Set<String>> SKILL_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, Set<String>> eldest) {
                    return size() > SKILL_CACHE_SIZE;
                }
            });

    /** The job's skills: its own list when it has one, otherwise the known skills in its title and description. */
    static Set<String> jobSkills(JobListing j) {
        if (j.getId() == null) return findJobSkills(j);
        String key = j.getId() + ":" + Objects.hashCode(j.getTitle()) + ":" + Objects.hashCode(j.getDescription())
                + ":" + Objects.hashCode(j.getSkills());
        return SKILL_CACHE.computeIfAbsent(key, k -> Collections.unmodifiableSet(findJobSkills(j)));
    }

    private static Set<String> findJobSkills(JobListing j) {
        Set<String> out = new LinkedHashSet<>();
        if (j.getSkills() != null && j.getSkills().stream().anyMatch(s -> s != null && !s.isBlank())) {
            for (String s : j.getSkills()) {
                if (s == null || s.isBlank()) continue;
                Set<String> known = SkillCatalog.find(s);
                if (known.isEmpty()) out.add(s.strip()); else out.addAll(known);
            }
            return out;
        }
        out.addAll(SkillCatalog.find(j.getTitle()));
        out.addAll(SkillCatalog.find(j.getDescription()));
        return out;
    }

    JobMatchResult score(CandidateProfile p, Set<String> candidateSkills, JobListing j) {
        // Skills, by name, in the order the job mentions them.
        Set<String> skills = jobSkills(j);
        List<String> matchedSkills = skills.stream()
                .filter(s -> candidateSkills.contains(s.toLowerCase(Locale.ROOT))).toList();
        List<String> missingSkills = skills.stream()
                .filter(s -> !candidateSkills.contains(s.toLowerCase(Locale.ROOT))).toList();

        // Candidate terms
        Set<String> candidate = new HashSet<>();
        candidate.addAll(toSet(p.getSkills(), p.getTechnologies(), p.getTitles()));
        // Words of multi-word entries too: "Registered Nurse" should meet "nurse" in a job title.
        for (List<String> list : Arrays.asList(p.getSkills(), p.getTechnologies(), p.getTitles())) {
            if (list != null) list.forEach(x -> addTokens(candidate, x));
        }
        addTokens(candidate, p.getSummary());

        // Job primary terms (high signal)
        Set<String> jobPrimary = new HashSet<>();
        addTokens(jobPrimary, j.getTitle());
        addTokens(jobPrimary, j.getCompany());
        addTokens(jobPrimary, j.getLocation());
        addTokens(jobPrimary, j.getJobType());
        addTokens(jobPrimary, j.getExperienceLevel());

        // Job full terms (includes description)
        Set<String> jobAll = new HashSet<>(jobPrimary);
        addTokens(jobAll, j.getDescription());

        // Matched keywords based on full set (for display)
        Set<String> matched = new HashSet<>(candidate);
        matched.retainAll(jobAll);

        double keyword;
        if (!skills.isEmpty()) {
            // Share of the job's skills the candidate has, pulled towards one half when the job
            // names only a few (one matching skill out of one isn't a perfect match).
            double coverage = (matchedSkills.size() + 1.0) / (skills.size() + 2.0);
            double title = titleSimilarity(p.getTitles(), j.getTitle());
            keyword = SKILL_WEIGHT * coverage + (1 - SKILL_WEIGHT) * title;
        } else {
            // No known skills: fall back to word overlap, weighted towards the title.
            keyword = Math.min(1.0, (0.65 * f1(candidate, jobPrimary) + 0.25 * f1(candidate, jobAll)) / KEYWORD_CEILING);
        }

        return new JobMatchResult(
                j.getId(),
                j.getTitle(),
                j.getCompany(),
                j.getLocation(),
                j.isRemote(),
                round3(keyword),
                matchedSkills.stream().limit(MAX_MATCHED_SHOWN).toList(),
                missingSkills.stream().limit(MAX_MISSING_SHOWN).toList(),
                matched.stream().sorted().limit(30).toList(),
                round3(keyword),
                null,
                j.getApplyUrl(),
                j.getSalaryRange(),
                j.getPostedDate()
        );
    }

    private double f1(Set<String> candidate, Set<String> job) {
        if (candidate.isEmpty() || job.isEmpty()) return 0.0;

        Set<String> inter = new HashSet<>(candidate);
        inter.retainAll(job);

        double precision = (double) inter.size() / (double) job.size();
        double recall = (double) inter.size() / (double) candidate.size();

        return (precision + recall) == 0.0 ? 0.0 : (2.0 * precision * recall) / (precision + recall);
    }



private Set<String> intersection(Set<String> a, Set<String> b) {
    if (a.isEmpty() || b.isEmpty()) return Set.of();
    Set<String> x = new HashSet<>(a);
    x.retainAll(b);
    return x;
}


    private Set<String> toSet(List<String>... lists) {
        Set<String> s = new HashSet<>();
        if (lists != null) {
            for (List<String> l : lists) {
                if (l == null) continue;
                for (String x : l) {
                    if (x == null) continue;
                    String n = norm(x);
                    if (!n.isBlank()) s.add(n);
                }
            }
        }
        return s;
    }

    private List<String> tokensFromText(String text) {
        if (text == null) return List.of();
        Set<String> out = new HashSet<>();
        addTokens(out, text);
        return new ArrayList<>(out);
    }

    private double titleSimilarity(List<String> candidateTitles, String jobTitle) {
        if (candidateTitles == null || candidateTitles.isEmpty() || jobTitle == null) return 0.0;

        Set<String> jobTitleTokens = new HashSet<>();
        addTokens(jobTitleTokens, jobTitle);

        double best = 0.0;
        for (String t : candidateTitles) {
            if (t == null) continue;
            Set<String> candTitleTokens = new HashSet<>();
            addTokens(candTitleTokens, t);
            best = Math.max(best, jaccard(candTitleTokens, jobTitleTokens));
        }
        return best;
    }


    private void addTokens(Set<String> out, String text) {
        if (text == null || text.isBlank()) return;

        // Split on non-word-ish characters but keep + # . for tech tokens and dotted words
        String[] parts = text.split("[^A-Za-z0-9+#.]+");

        for (String raw : parts) {
            String n = norm(raw);
            if (n.isBlank()) continue;
            if (n.length() < 2) continue;
            if (STOPWORDS.contains(n)) continue;
            out.add(n);
        }
    }

    private String norm(String s) {
        if (s == null) return "";
        String x = s.trim().toLowerCase(Locale.ROOT);

        // remove leading/trailing non-token chars (but allow + # . inside token)
        x = x.replaceAll("^[^a-z0-9+#.]+|[^a-z0-9+#.]+$", "");

        // specifically strip trailing/leading dots (fix "skills.")
        x = x.replaceAll("^\\.+|\\.+$", "");

        // normalize a few common forms
        if (x.equals(".net") || x.equals("net")) x = "dotnet";

        return x;
    }


    private double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> inter = new HashSet<>(a);
        inter.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return (double) inter.size() / (double) union.size();
    }

    private double round3(double x) {
        return Math.round(x * 1000.0) / 1000.0;
    }
}
