package com.jobtracker.controller;

import com.jobtracker.dto.ApplicationAssistRequest;
import com.jobtracker.dto.ApplicationAssistView;
import com.jobtracker.model.ApplicationAssist.Kind;
import com.jobtracker.service.ApplicationAssistantService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Locale;
import java.util.Map;

/** AI help for one application: fit analysis, tailored resume bullets, cover letter draft. */
@RestController
@RequestMapping("/applications/{applicationId}/assistant")
@RequiredArgsConstructor
public class ApplicationAssistantController {

    private final ApplicationAssistantService assistant;

    @GetMapping
    public ResponseEntity<Map<Kind, ApplicationAssistView>> latest(@PathVariable String applicationId, Authentication auth) {
        return ResponseEntity.ok(assistant.latest(auth.getName(), applicationId));
    }

    /** kind: fit, bullets or cover-letter. */
    @PostMapping("/{kind}")
    public ResponseEntity<ApplicationAssistView> generate(@PathVariable String applicationId,
                                                          @PathVariable String kind,
                                                          @Valid @RequestBody(required = false) ApplicationAssistRequest request,
                                                          Authentication auth) {
        ApplicationAssistRequest req = request == null ? new ApplicationAssistRequest() : request;
        return ResponseEntity.ok(assistant.generate(auth.getName(), applicationId, parseKind(kind),
                req.getInstructions(), req.isRegenerate()));
    }

    static Kind parseKind(String kind) {
        try {
            return Kind.valueOf(kind.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown assistant kind: use fit, bullets or cover-letter");
        }
    }
}
