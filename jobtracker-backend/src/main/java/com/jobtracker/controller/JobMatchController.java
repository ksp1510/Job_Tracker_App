package com.jobtracker.controller;

import com.jobtracker.dto.jobmatch.JobMatchResult;
import com.jobtracker.model.CandidateProfile;
import com.jobtracker.service.CandidateProfileService;
import com.jobtracker.service.JobMatchingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/matches")
@RequiredArgsConstructor
public class JobMatchController {

    private final CandidateProfileService candidateProfileService;
    private final JobMatchingService jobMatchingService;
    private final com.jobtracker.service.MatchExplanationService matchExplanationService;

    @GetMapping("/jobs")
    public ResponseEntity<List<JobMatchResult>> matchJobs(
            @RequestParam(defaultValue = "20") int limit,
            Authentication auth
    ) {
        String userId = auth.getName();
        CandidateProfile profile = candidateProfileService.getLatest(userId);
        return ResponseEntity.ok(jobMatchingService.matchTopJobs(profile, Math.max(1, Math.min(limit, 50))));
    }

    /** An AI explanation of how this job fits the user's profile; cached, so repeat calls are free. */
    @PostMapping("/jobs/{jobId}/explanation")
    public ResponseEntity<com.jobtracker.model.MatchExplanation> explain(@PathVariable String jobId, Authentication auth) {
        return ResponseEntity.ok(matchExplanationService.explain(auth.getName(), jobId));
    }
}
