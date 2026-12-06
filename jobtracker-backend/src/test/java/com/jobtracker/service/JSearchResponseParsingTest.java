package com.jobtracker.service;

import com.jobtracker.model.JobListing;
import com.jobtracker.repository.JobListingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class JSearchResponseParsingTest {

    private final ExternalJobApiService service =
            new ExternalJobApiService(WebClient.builder(), mock(JobListingRepository.class));

    private static final String JOB_IN_TORONTO = """
            {"job_id":"a1","job_title":"Full Stack Developer","employer_name":"Acme",
             "job_city":"Toronto","job_state":"Ontario","job_location":"Toronto, ON",
             "job_description":"Java and Angular","job_employment_type":"Full-time","job_publisher":"LinkedIn",
             "job_apply_link":"https://example.com/a1","job_min_salary":90000,
             "job_posted_at_datetime_utc":"2026-12-01T10:00:00.000Z"}""";

    private static final String JOB_WITHOUT_CITY = """
            {"job_id":"b2","job_title":"Developer","employer_name":"Remote Co",
             "job_city":null,"job_state":null,"job_location":"Canada","job_country":"CA",
             "job_description":"Remote","job_employment_type":null,"job_apply_link":"https://example.com/b2",
             "job_is_remote":true}""";

    @Test
    void readsSearchV2Format() {
        List<JobListing> jobs = service.parseJSearchResponse(
                "{\"status\":\"OK\",\"data\":{\"jobs\":[" + JOB_IN_TORONTO + "," + JOB_WITHOUT_CITY + "]}}");

        assertThat(jobs).hasSize(2);
        JobListing first = jobs.get(0);
        assertThat(first.getExternalId()).isEqualTo("JSEARCH-a1");
        assertThat(first.getTitle()).isEqualTo("Full Stack Developer");
        assertThat(first.getLocation()).isEqualTo("Toronto, Ontario");
        assertThat(first.getSalary()).isEqualTo(90000.0);

        JobListing second = jobs.get(1);
        assertThat(second.getLocation()).isEqualTo("Canada");
        assertThat(second.getJobType()).isEmpty();
        assertThat(first.getVia()).isEqualTo("LinkedIn");
        assertThat(first.isRemote()).isFalse();
        assertThat(second.getVia()).isEqualTo("JSearch");
        assertThat(second.isRemote()).isTrue();
        assertThat(second.getRemoteCountries()).containsExactly("Canada");
    }

    @Test
    void stillReadsTheRetiredSearchFormat() {
        List<JobListing> jobs = service.parseJSearchResponse("{\"status\":\"OK\",\"data\":[" + JOB_IN_TORONTO + "]}");
        assertThat(jobs).extracting(JobListing::getTitle).containsExactly("Full Stack Developer");
    }

    @Test
    void noJobsWhenTheResponseHasNone() {
        assertThat(service.parseJSearchResponse("{\"status\":\"OK\",\"data\":{\"jobs\":[]}}")).isEmpty();
        assertThat(service.parseJSearchResponse("{\"message\":\"Endpoint '/search' does not exist\"}")).isEmpty();
    }
}
