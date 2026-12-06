package com.jobtracker.service.jobsources;

import com.jobtracker.model.JobListing;
import com.jobtracker.service.ApiUsageTracker;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class JobSourcesTest {

    private final HimalayasSource himalayas = new HimalayasSource(WebClient.builder(), mock(ApiUsageTracker.class), true, 2);
    private final WeWorkRemotelySource wwr = new WeWorkRemotelySource(WebClient.builder(), mock(ApiUsageTracker.class), true,
            "https://weworkremotely.com/remote-jobs.rss");

    @Test
    void htmlBecomesReadableText() {
        String html = "<p>We build <b>payments</b>&nbsp;&amp; more.</p><ul><li>Java</li><li>Kafka</li></ul>"
                + "<script>alert(1)</script><p>Apply&#33;</p>";
        assertThat(JobText.htmlToText(html)).isEqualTo("We build payments & more.\n• Java\n• Kafka\n\nApply!");
        assertThat(JobText.htmlToText(null)).isEmpty();
    }

    @Test
    void searchLocationsGiveACountry() {
        assertThat(JobText.countryOf("Toronto, ON")).isEqualTo("Canada");
        assertThat(JobText.countryOf("Vancouver, British Columbia")).isEqualTo("Canada");
        assertThat(JobText.countryOf("New York, NY")).isEqualTo("United States");
        assertThat(JobText.countryOf("Bengaluru")).isEqualTo("India");
        assertThat(JobText.countryOf("Remote")).isNull();
        assertThat(JobText.countryOf("Lagos")).isNull();
        assertThat(JobText.countryOf("Toronto")).isEqualTo("Canada");
        assertThat(JobText.countryOf("Montrose")).isNull();                // "on" only as a whole word
    }

    @Test
    void remoteJobsFitTheirCountriesOrAnyone() {
        assertThat(JobText.remoteFits(List.of(), "Canada")).isTrue();
        assertThat(JobText.remoteFits(List.of(), null)).isTrue();
        assertThat(JobText.remoteFits(List.of("United States", "Canada"), "Canada")).isTrue();
        assertThat(JobText.remoteFits(List.of("CA"), "Canada")).isTrue();
        assertThat(JobText.remoteFits(List.of("North America"), "Canada")).isTrue();
        assertThat(JobText.remoteFits(List.of("United States"), "Canada")).isFalse();
        assertThat(JobText.remoteFits(List.of("Canada"), null)).isFalse();
        assertThat(JobText.remoteLocation(List.of("Mexico", "Brazil", "United States", "Canada")))
                .isEqualTo("Remote: 4 countries incl. Canada, United States");
        assertThat(JobText.remoteLocation(List.of("Canada", "Mexico"))).isEqualTo("Remote: Canada, Mexico");
        assertThat(JobText.remoteLocation(List.of())).isEqualTo("Remote, anywhere");
    }

    @Test
    void sameJobOnTwoBoardsHasOneKey() {
        assertThat(JobText.sameJobKey("Acme Inc.", "Senior Java Developer"))
                .isEqualTo(JobText.sameJobKey("ACME", "Senior Java Developer "));
    }

    @Test
    void readsHimalayasJobs() {
        long future = Instant.now().plus(20, ChronoUnit.DAYS).getEpochSecond();
        long past = Instant.now().minus(1, ChronoUnit.DAYS).getEpochSecond();
        String json = """
                {"totalCount": 2, "jobs": [
                  {"guid": "https://himalayas.app/companies/acme/jobs/java-dev", "title": "Java Developer",
                   "companyName": "Acme", "applicationLink": "https://himalayas.app/companies/acme/jobs/java-dev",
                   "locationRestrictions": ["Canada", "United States"], "employmentType": "Full Time",
                   "seniority": ["Senior"], "minSalary": 90000, "maxSalary": 120000, "currency": "USD",
                   "salaryPeriod": "annual", "description": "<p>Build <b>APIs</b></p>",
                   "pubDate": 1795719509, "expiryDate": %d},
                  {"guid": "https://himalayas.app/companies/old/jobs/x", "title": "Expired", "companyName": "Old",
                   "applicationLink": "https://himalayas.app/companies/old/jobs/x", "expiryDate": %d},
                  {"guid": "g3", "title": "Bad link", "applicationLink": "javascript:alert(1)"}]}
                """.formatted(future, past);
        List<JobListing> jobs = himalayas.parse(json);
        assertThat(jobs).hasSize(1);
        JobListing j = jobs.get(0);
        assertThat(j.getExternalId()).isEqualTo("HIMALAYAS-https://himalayas.app/companies/acme/jobs/java-dev");
        assertThat(j.getVia()).isEqualTo("Himalayas");
        assertThat(j.getApplyUrl()).isEqualTo("https://himalayas.app/companies/acme/jobs/java-dev");
        assertThat(j.isRemote()).isTrue();
        assertThat(j.getRemoteCountries()).containsExactly("Canada", "United States");
        assertThat(j.getLocation()).isEqualTo("Remote: Canada, United States");
        assertThat(j.getDescription()).isEqualTo("Build APIs");
        assertThat(j.getSalaryRange()).isEqualTo("USD 90,000–120,000 a year");
        assertThat(j.getExperienceLevel()).isEqualTo("Senior");
        assertThat(j.getPostedDate()).isEqualTo(Instant.ofEpochSecond(1795719509));
        assertThat(himalayas.parse("{\"error\":\"rate limited\"}")).isEmpty();
        assertThat(himalayas.parse("not json")).isEmpty();
    }

    private static final String FEED = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0"><channel><title>WWR</title>
            <item><title>Acme: Senior Java Engineer</title><region>Canada Only</region><country></country>
              <skills>Java, Kafka</skills><category>Back-End Programming</category><type>Full-Time</type>
              <description>&lt;p&gt;Hello &amp;amp; welcome&lt;/p&gt;</description>
              <pubDate>Sun, 06 Dec 2026 18:35:06 +0000</pubDate><expires_at>Tue, 05 Jan 2099 18:35:06 +0000</expires_at>
              <guid>https://weworkremotely.com/remote-jobs/acme-senior-java-engineer</guid>
              <link>https://weworkremotely.com/remote-jobs/acme-senior-java-engineer</link></item>
            <item><title>Globex: Python Developer</title><region>Anywhere in the World</region>
              <pubDate>Sun, 06 Dec 2026 18:35:06 +0000</pubDate><expires_at>Mon, 13 May 2024 03:14:30 +0000</expires_at>
              <link>https://weworkremotely.com/remote-jobs/globex-python</link></item>
            <item><title>Evil: Phish</title><link>https://evil.example/x</link></item>
            </channel></rss>""";

    @Test
    void readsWeWorkRemotelyItems() {
        List<JobListing> jobs = wwr.parse(FEED.getBytes(StandardCharsets.UTF_8));
        assertThat(jobs).extracting(JobListing::getTitle).containsExactly("Senior Java Engineer", "Python Developer");
        JobListing j = jobs.get(0);
        assertThat(j.getCompany()).isEqualTo("Acme");
        assertThat(j.getVia()).isEqualTo("We Work Remotely");
        assertThat(j.getRemoteCountries()).containsExactly("Canada");
        assertThat(j.getSkills()).containsExactly("Java", "Kafka");
        assertThat(j.getDescription()).isEqualTo("Hello & welcome");
        assertThat(j.getPostedDate()).isEqualTo(Instant.parse("2026-12-06T18:35:06Z"));
        assertThat(jobs.get(1).getRemoteCountries()).isEmpty();
        assertThat(jobs.get(1).getExpiresAt()).isBefore(Instant.now());
    }

    @Test
    void feedsWithEntityTricksAreRejected() {
        String xxe = """
                <?xml version="1.0"?><!DOCTYPE r [<!ENTITY x SYSTEM "file:///etc/passwd">]>
                <rss><channel><item><title>A: &x;</title><link>https://weworkremotely.com/x</link></item></channel></rss>""";
        assertThat(wwr.parse(xxe.getBytes(StandardCharsets.UTF_8))).isEmpty();
    }

    @Test
    void wwrRegionsAndSearchWords() {
        assertThat(WeWorkRemotelySource.regionCountries("USA Only", "")).containsExactly("United States");
        assertThat(WeWorkRemotelySource.regionCountries("Anywhere in the World", "")).isEmpty();
        assertThat(WeWorkRemotelySource.regionCountries("Europe Only", "")).containsExactly("Europe");
        assertThat(WeWorkRemotelySource.queryWords("Senior Java Developer")).containsExactly("java");
        assertThat(WeWorkRemotelySource.queryWords("developer")).containsExactly("developer");
    }
}
