package com.jobtracker.dto;

import com.jobtracker.model.InterviewAnswer;
import com.jobtracker.model.InterviewPrep;

import java.util.List;

/** The newest prep for an application (or null), whether it's out of date, and its practice answers, newest first. */
public record InterviewPrepState(InterviewPrep prep, boolean stale, List<InterviewAnswer> answers) {
}
