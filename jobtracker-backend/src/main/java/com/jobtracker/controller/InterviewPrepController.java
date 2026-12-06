package com.jobtracker.controller;

import com.jobtracker.dto.InterviewAnswerRequest;
import com.jobtracker.dto.InterviewPrepRequest;
import com.jobtracker.dto.InterviewPrepState;
import com.jobtracker.model.InterviewAnswer;
import com.jobtracker.service.InterviewPrepService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Interview prep for one application: likely questions, and practice answers with feedback. */
@RestController
@RequestMapping("/applications/{applicationId}/interview")
@RequiredArgsConstructor
public class InterviewPrepController {

    private final InterviewPrepService interviews;

    @GetMapping
    public ResponseEntity<InterviewPrepState> state(@PathVariable String applicationId, Authentication auth) {
        return ResponseEntity.ok(interviews.state(auth.getName(), applicationId));
    }

    @PostMapping("/questions")
    public ResponseEntity<InterviewPrepState> prepare(@PathVariable String applicationId,
                                                      @Valid @RequestBody(required = false) InterviewPrepRequest request,
                                                      Authentication auth) {
        InterviewPrepRequest req = request == null ? new InterviewPrepRequest() : request;
        return ResponseEntity.ok(interviews.prepare(auth.getName(), applicationId, req.getFocus(), req.isRegenerate()));
    }

    @PostMapping("/answers")
    public ResponseEntity<InterviewAnswer> practice(@PathVariable String applicationId,
                                                    @Valid @RequestBody InterviewAnswerRequest request,
                                                    Authentication auth) {
        return ResponseEntity.ok(interviews.feedback(auth.getName(), applicationId, request.getQuestionId(), request.getAnswer()));
    }
}
