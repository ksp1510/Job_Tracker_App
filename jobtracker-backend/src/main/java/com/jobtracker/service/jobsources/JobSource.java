package com.jobtracker.service.jobsources;

import com.jobtracker.model.JobListing;

import java.util.List;

/** A job board we read listings from. Implementations never throw: a failing board gives no jobs. */
public interface JobSource {

    /** What a user searched for. Any field may be blank. */
    record Query(String text, String location, String jobType) {}

    /** Short id stored as {@link JobListing#getSource()}, e.g. "HIMALAYAS". */
    String id();

    /** Whether this source is switched on and configured. */
    boolean enabled();

    /** Listings for the query, mapped to JobListing with externalId, source, via and sourceUrl set. */
    List<JobListing> fetch(Query query);
}
