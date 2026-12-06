// Scheduled clean-up of job listings
package com.jobtracker.jobs;

import com.jobtracker.model.JobListing;
import com.jobtracker.repository.JobListingRepository;
import com.jobtracker.service.JobSearchService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Once a day: switch off listings whose board says they've closed (Himalayas asks for expired
 * jobs to be removed), and listings nobody has fetched for 30 days.
 */
@Component
public class JobDataRefreshJob {

    private static final Logger log = LoggerFactory.getLogger(JobDataRefreshJob.class);

    private final JobListingRepository jobListingRepository;
    private final JobSearchService jobSearchService;

    public JobDataRefreshJob(JobListingRepository jobListingRepository, JobSearchService jobSearchService) {
        this.jobListingRepository = jobListingRepository;
        this.jobSearchService = jobSearchService;
    }

    @Scheduled(cron = "${jobs.cleanup-cron:0 30 3 * * *}")
    public void cleanUp() {
        try {
            List<JobListing> expired = jobListingRepository.findByIsActiveTrueAndExpiresAtBefore(Instant.now());
            expired.forEach(j -> j.setActive(false));
            jobListingRepository.saveAll(expired);
            log.info("Switched off {} expired job listings", expired.size());
            jobSearchService.cleanOldJobListings();
        } catch (Exception e) {
            log.warn("Job listing clean-up failed: {}", e.getMessage());
        }
    }
}
