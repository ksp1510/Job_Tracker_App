package com.jobtracker.service;

import com.jobtracker.model.CandidateProfile;
import com.jobtracker.model.Embedding;
import com.jobtracker.model.JobListing;
import com.jobtracker.repository.EmbeddingRepository;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmbeddingServiceTest {

    private final OpenAIService openAI = mock(OpenAIService.class);
    private final EmbeddingRepository repo = mock(EmbeddingRepository.class);
    private final Map<String, Embedding> store = new HashMap<>();
    private final EmbeddingService service = new EmbeddingService(openAI, repo);

    EmbeddingServiceTest() {
        when(openAI.embeddingModel()).thenReturn("m@512");
        when(openAI.embed(anyList())).thenAnswer(i -> {
            List<String> in = i.getArgument(0);
            List<double[]> out = new ArrayList<>();
            for (String s : in) out.add(new double[]{s.length(), 1});
            return out;
        });
        when(repo.findAllById(anyIterable())).thenAnswer(i -> {
            List<Embedding> found = new ArrayList<>();
            for (Object id : (Iterable<?>) i.getArgument(0)) if (store.containsKey(id)) found.add(store.get(id));
            return found;
        });
        when(repo.saveAll(anyIterable())).thenAnswer(i -> {
            for (Object e : (Iterable<?>) i.getArgument(0)) store.put(((Embedding) e).getId(), (Embedding) e);
            return i.getArgument(0);
        });
    }

    private static JobListing job(String id, String title) {
        JobListing j = new JobListing();
        j.setId(id);
        j.setTitle(title);
        j.setDescription("Build things");
        return j;
    }

    @Test
    void embedsOnceThenReusesTheCache() {
        List<JobListing> jobs = List.of(job("1", "Java developer"), job("2", "Data engineer"));

        Map<String, double[]> first = service.forJobs(jobs);
        Map<String, double[]> second = service.forJobs(jobs);

        assertThat(first).containsOnlyKeys("1", "2");
        assertThat(second.get("1")).containsExactly(first.get("1"));
        verify(openAI, times(1)).embed(anyList());
        assertThat(store).containsOnlyKeys("job:1", "job:2");
    }

    @Test
    void changedTextIsEmbeddedAgain() {
        service.forJobs(List.of(job("1", "Java developer")));
        service.forJobs(List.of(job("1", "Senior Java developer")));
        verify(openAI, times(2)).embed(anyList());
    }

    @Test
    void largeSetsAreSentInBatches() {
        List<JobListing> jobs = new ArrayList<>();
        for (int i = 0; i < EmbeddingService.BATCH_SIZE * 2 + 5; i++) jobs.add(job("j" + i, "Job " + i));

        assertThat(service.forJobs(jobs)).hasSize(jobs.size());
        verify(openAI, times(3)).embed(anyList());
    }

    @Test
    void profileTextCoversTheUsefulFields() {
        CandidateProfile p = new CandidateProfile();
        p.setId("p1");
        p.setTitles(List.of("Backend Engineer"));
        p.setSkills(List.of("Java", "Spring"));
        p.setTotalExperienceMonths(50);
        p.setSummary("Builds APIs");

        assertThat(EmbeddingService.profileText(p))
                .contains("Titles: Backend Engineer", "Skills: Java, Spring", "Experience: 4.2 years", "Summary: Builds APIs");
        assertThat(service.forProfile(p)).isNotNull();
        verify(repo, never()).deleteAll();
    }

    @Test
    void cosine() {
        assertThat(EmbeddingService.cosine(new double[]{1, 0}, new double[]{1, 0})).isEqualTo(1.0);
        assertThat(EmbeddingService.cosine(new double[]{1, 0}, new double[]{0, 1})).isEqualTo(0.0);
        assertThat(EmbeddingService.cosine(null, new double[]{1})).isEqualTo(0.0);
    }
}
