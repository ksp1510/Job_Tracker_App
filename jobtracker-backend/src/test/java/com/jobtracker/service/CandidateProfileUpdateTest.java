package com.jobtracker.service;

import com.jobtracker.dto.CandidateProfileUpdateRequest;
import com.jobtracker.model.CandidateProfile;
import com.jobtracker.repository.CandidateProfileRepository;
import com.jobtracker.repository.ParsedResumeRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CandidateProfileUpdateTest {

    @Test
    void updatesOnlyTheGivenFieldsAndCleansLists() {
        CandidateProfileRepository repo = mock(CandidateProfileRepository.class);
        CandidateProfile existing = new CandidateProfile();
        existing.setSummary("Old summary");
        existing.setTitles(List.of("Engineer"));
        when(repo.findTopByUserIdOrderByGeneratedAtDesc("u1")).thenReturn(Optional.of(existing));
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        var service = new CandidateProfileService(mock(ParsedResumeRepository.class), repo, mock(CandidateProfileBuilderService.class));

        CandidateProfileUpdateRequest req = new CandidateProfileUpdateRequest();
        req.setSkills(List.of(" Java ", "java", "", "Spring"));

        CandidateProfile saved = service.updateLatest("u1", req);

        assertThat(saved.getSkills()).containsExactly("Java", "Spring");
        assertThat(saved.getSummary()).isEqualTo("Old summary");
        assertThat(saved.getTitles()).containsExactly("Engineer");
        assertThat(saved.getEditedAt()).isNotNull();
    }
}
