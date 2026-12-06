package com.jobtracker.service.jobsources;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jobtracker.model.JobListing;
import com.jobtracker.service.ApiUsageTracker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Remote jobs from Himalayas' public API (https://himalayas.app/api). No key needed. Their terms:
 * use applicationLink unchanged for Apply, show a visible link back to Himalayas (we show
 * "via Himalayas" linking to the listing), show jobs only in our own app, and drop expired jobs.
 */
@Component
public class HimalayasSource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(HimalayasSource.class);
    static final String SEARCH_URL = "https://himalayas.app/jobs/api/search";

    private final WebClient webClient;
    private final ApiUsageTracker usage;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final boolean enabled;
    private final int pages;

    public HimalayasSource(WebClient.Builder builder, ApiUsageTracker usage,
                           @Value("${jobs.sources.himalayas.enabled:true}") boolean enabled,
                           @Value("${jobs.sources.himalayas.pages:2}") int pages) {
        this.webClient = builder.codecs(c -> c.defaultCodecs().maxInMemorySize(4 * 1024 * 1024)).build();
        this.usage = usage;
        this.enabled = enabled;
        this.pages = Math.max(1, Math.min(pages, 5));
    }

    @Override public String id() { return "HIMALAYAS"; }
    @Override public boolean enabled() { return enabled; }

    @Override
    public List<JobListing> fetch(Query query) {
        String text = query.text() == null ? "" : query.text().strip();
        if (text.isEmpty()) return List.of();
        String country = JobText.countryOf(query.location());
        List<JobListing> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (int page = 1; page <= pages; page++) {
            final int p = page;
            String body;
            try {
                usage.trackApiCall("himalayas");
                body = webClient.get()
                        .uri(SEARCH_URL, b -> {
                            b.queryParam("q", text).queryParam("sort", "recent").queryParam("page", p);
                            if (country != null) b.queryParam("country", country);
                            return b.build();
                        })
                        .retrieve().bodyToMono(String.class).block(Duration.ofSeconds(30));
            } catch (WebClientResponseException e) {
                log.warn("Himalayas search failed: {} {}", e.getStatusCode(), e.getStatusText());
                break;
            } catch (Exception e) {
                log.warn("Himalayas search failed: {}", e.getMessage());
                break;
            }
            List<JobListing> jobs = parse(body);
            jobs.removeIf(j -> !seen.add(j.getExternalId()));
            out.addAll(jobs);
            if (jobs.isEmpty()) break;   // pages can be short; stop at the first empty one
        }
        return out;
    }

    List<JobListing> parse(String json) {
        List<JobListing> jobs = new ArrayList<>();
        if (json == null) return jobs;
        try {
            JsonNode root = objectMapper.readTree(json);
            for (JsonNode j : root.path("jobs")) {
                String guid = j.path("guid").asText("");
                String title = j.path("title").asText("");
                String link = j.path("applicationLink").asText("");
                if (guid.isBlank() || title.isBlank() || !link.startsWith("https://")) continue;
                Instant expires = seconds(j.path("expiryDate"));
                if (expires != null && expires.isBefore(Instant.now())) continue;

                JobListing job = new JobListing();
                job.setExternalId("HIMALAYAS-" + guid);
                job.setSource(id());
                job.setVia("Himalayas");
                job.setSourceUrl(guid.startsWith("https://") ? guid : link);
                job.setApplyUrl(link);                      // unchanged, as their terms ask
                job.setTitle(title);
                job.setCompany(j.path("companyName").asText(""));
                List<String> countries = new ArrayList<>();
                j.path("locationRestrictions").forEach(c -> { if (!c.asText("").isBlank()) countries.add(c.asText()); });
                job.setRemote(true);
                job.setRemoteCountries(countries);
                job.setLocation(JobText.remoteLocation(countries));
                job.setDescription(JobText.htmlToText(j.path("description").asText(j.path("excerpt").asText(""))));
                job.setJobType(j.path("employmentType").asText(""));
                JsonNode seniority = j.path("seniority");
                if (seniority.isArray() && !seniority.isEmpty()) job.setExperienceLevel(seniority.get(0).asText(""));
                job.setSalaryRange(salary(j));
                if (j.path("minSalary").isNumber()) job.setSalary(j.path("minSalary").asDouble());
                Instant posted = seconds(j.path("pubDate"));
                job.setPostedDate(posted != null ? posted : Instant.now());
                job.setExpiresAt(expires);
                job.setActive(true);
                jobs.add(job);
            }
        } catch (Exception e) {
            log.warn("Couldn't read the Himalayas response: {}", e.getMessage());
        }
        return jobs;
    }

    private static Instant seconds(JsonNode n) {
        if (n == null || n.isNull() || n.isMissingNode()) return null;
        try {
            long v = n.isNumber() ? n.asLong() : Long.parseLong(n.asText().strip());
            return v > 0 ? Instant.ofEpochSecond(v) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** "USD 90,000–120,000 a year", or null when not given. */
    static String salary(JsonNode j) {
        JsonNode min = j.path("minSalary"), max = j.path("maxSalary");
        if (!min.isNumber() && !max.isNumber()) return null;
        String currency = j.path("currency").asText("");
        String period = switch (j.path("salaryPeriod").asText("annual")) {
            case "hourly" -> " an hour";
            case "weekly" -> " a week";
            case "fortnightly" -> " a fortnight";
            case "monthly" -> " a month";
            default -> " a year";
        };
        String range = min.isNumber() && max.isNumber() && min.asLong() != max.asLong()
                ? String.format(java.util.Locale.US, "%,d–%,d", min.asLong(), max.asLong())
                : String.format(java.util.Locale.US, "%,d", (min.isNumber() ? min : max).asLong());
        return (currency.isBlank() ? "" : currency + " ") + range + period;
    }
}
