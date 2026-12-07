package com.jobtracker.controller;

import com.jobtracker.service.credits.CreditService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/credits")
@RequiredArgsConstructor
public class CreditController {

    private final CreditService credits;

    /** Plan, balance, when monthly credits reset, the price of each AI action, and recent activity. */
    @GetMapping
    public ResponseEntity<CreditService.Summary> summary(Authentication auth) {
        return ResponseEntity.ok(credits.summary(auth.getName()));
    }
}
