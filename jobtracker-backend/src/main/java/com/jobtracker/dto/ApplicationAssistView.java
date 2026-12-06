package com.jobtracker.dto;

import com.jobtracker.model.ApplicationAssist;

/** The latest result of one kind, and whether the profile or job details changed since. */
public record ApplicationAssistView(ApplicationAssist result, boolean stale) {
}
