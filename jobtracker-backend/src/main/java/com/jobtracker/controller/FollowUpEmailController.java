package com.jobtracker.controller;

import com.jobtracker.dto.FollowUpEmailRequest;
import com.jobtracker.model.FollowUpEmail;
import com.jobtracker.service.FollowUpEmailService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** AI-drafted emails about one application. Drafts only: the user sends them from their own email. */
@RestController
@RequestMapping("/applications/{applicationId}/emails")
@RequiredArgsConstructor
public class FollowUpEmailController {

    private final FollowUpEmailService emails;

    @GetMapping
    public ResponseEntity<List<FollowUpEmail>> list(@PathVariable String applicationId, Authentication auth) {
        return ResponseEntity.ok(emails.list(auth.getName(), applicationId));
    }

    @PostMapping
    public ResponseEntity<FollowUpEmail> draft(@PathVariable String applicationId,
                                               @Valid @RequestBody FollowUpEmailRequest request,
                                               Authentication auth) {
        return ResponseEntity.ok(emails.draft(auth.getName(), applicationId, request.getPurpose(),
                request.getRecipientName(), request.getNotes()));
    }
}
