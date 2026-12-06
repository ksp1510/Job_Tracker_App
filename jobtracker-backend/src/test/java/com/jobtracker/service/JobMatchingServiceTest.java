package com.jobtracker.service;

import com.jobtracker.dto.jobmatch.JobMatchResult;
import com.jobtracker.model.CandidateProfile;
import com.jobtracker.model.JobListing;
import com.jobtracker.repository.JobListingRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JobMatchingServiceTest {

    private final JobListingRepository jobs = mock(JobListingRepository.class);
    private final EmbeddingService embeddings = mock(EmbeddingService.class);
    private final JobMatchingService service = new JobMatchingService(jobs, embeddings);

    private final CandidateProfile profile = new CandidateProfile();
    private final JobListing wordy = new JobListing();
    private final JobListing close = new JobListing();

    JobMatchingServiceTest() {
        profile.setId("p");
        profile.setSkills(List.of("java", "spring", "kafka"));
        profile.setTitles(List.of("backend engineer"));

        // Shares many words with the profile but means something else.
        wordy.setId("wordy");
        wordy.setExternalId("e1");
        wordy.setTitle("Java Spring Kafka coffee barista");
        wordy.setSkills(List.of("java", "spring"));
        // Few shared words, close in meaning.
        close.setId("close");
        close.setExternalId("e2");
        close.setTitle("Server-side developer, JVM microservices");
        close.setSkills(List.of("jvm"));

        when(jobs.findByIsActiveTrue(any())).thenReturn(List.of(wordy, close));
    }

    @Test
    void meaningOutranksSharedWords() {
        when(embeddings.isAvailable()).thenReturn(true);
        when(embeddings.forProfile(profile)).thenReturn(new double[]{1, 0});
        when(embeddings.forJobs(anyList())).thenReturn(Map.of(
                "wordy", new double[]{0.1, 1},     // cosine ≈ 0.1
                "close", new double[]{1, 0.5}));   // cosine ≈ 0.89

        List<JobMatchResult> results = service.matchTopJobs(profile, 10);

        assertThat(results).extracting(JobMatchResult::getJobId).containsExactly("close", "wordy");
        assertThat(results.get(0).getSemanticScore()).isEqualTo(1.0);
        assertThat(results.get(1).getSemanticScore()).isEqualTo(0.0);
        assertThat(results.get(1).getKeywordScore()).isGreaterThan(results.get(0).getKeywordScore());
    }

    @Test
    void fallsBackToKeywordsWhenEmbeddingsFail() {
        when(embeddings.isAvailable()).thenReturn(true);
        when(embeddings.forProfile(profile)).thenThrow(new RuntimeException("OpenAI down"));

        List<JobMatchResult> results = service.matchTopJobs(profile, 10);

        assertThat(results).extracting(JobMatchResult::getJobId).first().isEqualTo("wordy");
        assertThat(results).allSatisfy(r -> assertThat(r.getSemanticScore()).isNull());
    }

    @Test
    void keywordsOnlyWithoutAnApiKey() {
        when(embeddings.isAvailable()).thenReturn(false);

        List<JobMatchResult> results = service.matchTopJobs(profile, 1);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getSemanticScore()).isNull();
        assertThat(results.get(0).getScore()).isBetween(0.0, 1.0);
    }

    @Test
    void jobsWithoutASkillsListGetSkillsFromTheirDescription() {
        CandidateProfile p = new CandidateProfile();
        p.setTitles(List.of("Full Stack Developer"));
        p.setSkills(List.of("Java", "Spring Boot", "AWS (Lambda, S3)", "PostgreSQL"));
        JobListing job = new JobListing();
        job.setTitle("Java Full Stack Developer");
        job.setDescription("You'll build Spring Boot services on AWS with Postgres and React. Kubernetes is a plus.");

        JobMatchResult r = service.score(p, JobMatchingService.candidateSkills(p), job);

        assertThat(r.getMatchedSkills()).containsExactlyInAnyOrder("Java", "Spring Boot", "Spring", "AWS", "PostgreSQL", "SQL");
        assertThat(r.getMissingSkills()).containsExactly("React", "Kubernetes");
        // (6 + 1) / (8 + 2) skill coverage and 3/4 title similarity
        assertThat(r.getKeywordScore()).isEqualTo(0.7 * 0.7 + 0.3 * 0.75, org.assertj.core.data.Offset.offset(0.001));
    }

    @Test
    void aJobsOwnSkillsListIsUsedAsIs() {
        CandidateProfile p = new CandidateProfile();
        p.setSkills(List.of("Java", "Underwater basket weaving"));
        JobListing job = new JobListing();
        job.setTitle("Engineer");
        job.setDescription("Python and Go are mentioned here but the list below is what counts.");
        job.setSkills(List.of("java", "Underwater Basket Weaving", "Haskell"));

        JobMatchResult r = service.score(p, JobMatchingService.candidateSkills(p), job);

        assertThat(r.getMatchedSkills()).containsExactly("Java", "Underwater Basket Weaving");
        assertThat(r.getMissingSkills()).containsExactly("Haskell");
    }

    @Test
    void jobsWithNoKnownSkillsFallBackToWordOverlap() {
        CandidateProfile p = new CandidateProfile();
        p.setSkills(List.of("Java"));
        p.setTitles(List.of("Registered Nurse"));
        JobListing job = new JobListing();
        job.setTitle("Registered Nurse, Emergency");
        job.setDescription("Patient care in a busy emergency department.");

        JobMatchResult r = service.score(p, JobMatchingService.candidateSkills(p), job);

        assertThat(r.getMatchedSkills()).isEmpty();
        assertThat(r.getMissingSkills()).isEmpty();
        assertThat(r.getKeywordScore()).isBetween(0.01, 1.0);
    }
}
