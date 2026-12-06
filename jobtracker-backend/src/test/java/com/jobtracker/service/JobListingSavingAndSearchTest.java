package com.jobtracker.service;

import com.jobtracker.model.JobListing;
import com.jobtracker.repository.JobListingRepository;
import com.jobtracker.repository.JobSearchRepository;
import com.jobtracker.repository.SavedJobRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JobListingSavingAndSearchTest {

    private final JobListingRepository repo = mock(JobListingRepository.class);
    private final ExternalJobApiService external = new ExternalJobApiService(WebClient.builder(), repo);
    private final JobSearchService search = new JobSearchService(repo, mock(JobSearchRepository.class),
            mock(SavedJobRepository.class), external);

    private static JobListing job(String id, String ext, String company, String title) {
        JobListing j = new JobListing();
        j.setId(id);
        j.setExternalId(ext);
        j.setCompany(company);
        j.setTitle(title);
        j.setPostedDate(Instant.parse("2026-12-01T00:00:00Z"));
        return j;
    }

    @Test
    @SuppressWarnings("unchecked")
    void savingUpdatesKnownJobsAndSwitchesOffOldCopies() {
        JobListing older = job("old1", "JSEARCH-a", "Acme", "Dev");
        older.setFetchedAt(Instant.parse("2026-11-01T00:00:00Z"));
        JobListing newer = job("old2", "JSEARCH-a", "Acme", "Dev");
        newer.setFetchedAt(Instant.parse("2026-11-20T00:00:00Z"));
        when(repo.findByExternalIdIn(any())).thenReturn(List.of(older, newer));

        JobListing fresh = job(null, "JSEARCH-a", "Acme", "Dev");
        JobListing brandNew = job(null, "HIMALAYAS-b", "Globex", "Engineer");
        assertThat(external.saveListings(List.of(fresh, brandNew, job(null, "HIMALAYAS-b", "Globex", "Engineer")))).isEqualTo(2);

        assertThat(fresh.getId()).isEqualTo("old2");       // updates the newest copy
        assertThat(brandNew.getId()).isNull();             // inserted
        assertThat(older.isActive()).isFalse();            // the stale copy is switched off
        ArgumentCaptor<Iterable<JobListing>> saved = ArgumentCaptor.forClass(Iterable.class);
        verify(repo, times(2)).saveAll(saved.capture());
        assertThat(saved.getAllValues().get(0)).containsExactly(older);
    }

    @Test
    void locationSearchAddsRemoteJobsForThatCountryAndDropsRepeats() {
        JobListing local = job("1", "JSEARCH-1", "Acme Inc.", "Java Developer");
        JobListing remoteCanada = job("2", "HIMALAYAS-2", "Globex", "Java Developer");
        remoteCanada.setRemote(true);
        remoteCanada.setRemoteCountries(List.of("Canada"));
        remoteCanada.setPostedDate(Instant.parse("2026-12-05T00:00:00Z"));
        JobListing remoteUs = job("3", "WWR-3", "Initech", "Java Developer");
        remoteUs.setRemote(true);
        remoteUs.setRemoteCountries(List.of("United States"));
        JobListing remoteAnywhere = job("4", "WWR-4", "Umbrella", "Senior Java Developer");
        remoteAnywhere.setRemote(true);
        JobListing sameAsLocal = job("5", "WWR-5", "ACME", "Java Developer");   // same job, another board
        sameAsLocal.setRemote(true);
        sameAsLocal.setPostedDate(Instant.parse("2026-11-01T00:00:00Z"));
        JobListing expired = job("6", "HIMALAYAS-6", "Hooli", "Java Developer");
        expired.setRemote(true);
        expired.setExpiresAt(Instant.now().minus(1, ChronoUnit.DAYS));
        when(repo.findByIsActiveTrueAndRemoteTrueAndTitleRegex(anyString(), any()))
                .thenReturn(new ArrayList<>(List.of(remoteCanada, remoteUs, remoteAnywhere, sameAsLocal, expired)));

        Page<JobListing> base = new PageImpl<>(List.of(local));
        Page<JobListing> result = search.withRemoteJobs(base, "java developer", "Toronto, ON", PageRequest.of(0, 50));

        assertThat(result.getContent()).extracting(JobListing::getId).containsExactly("2", "1", "4");
    }

    @Test
    void searchesWithoutALocationOnlyTidyUp() {
        Page<JobListing> base = new PageImpl<>(List.of(job("1", "a", "Acme", "Dev"), job("2", "b", "Acme", "Dev")));
        assertThat(search.withRemoteJobs(base, "dev", "", PageRequest.of(0, 50)).getContent()).hasSize(1);
    }
}
