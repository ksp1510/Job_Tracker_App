package com.jobtracker.service.jobsources;

import com.jobtracker.model.JobListing;
import com.jobtracker.service.ApiUsageTracker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Remote jobs from We Work Remotely's public RSS feeds. Feeds are read at most once an hour (their
 * ttl is 60 minutes) and filtered here, since RSS has no search. Every job links to its page on
 * We Work Remotely, which is where Apply goes too.
 */
@Component
public class WeWorkRemotelySource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(WeWorkRemotelySource.class);
    private static final Duration FEED_TTL = Duration.ofHours(1);
    private static final int MAX_FEED_BYTES = 8 * 1024 * 1024;

    private final WebClient webClient;
    private final ApiUsageTracker usage;
    private final boolean enabled;
    private final List<String> feeds;
    private final Map<String, CachedFeed> cache = new ConcurrentHashMap<>();

    private record CachedFeed(Instant fetchedAt, List<JobListing> jobs) {}

    public WeWorkRemotelySource(WebClient.Builder builder, ApiUsageTracker usage,
                                @Value("${jobs.sources.wwr.enabled:true}") boolean enabled,
                                @Value("${jobs.sources.wwr.feeds:https://weworkremotely.com/categories/remote-full-stack-programming-jobs.rss,https://weworkremotely.com/categories/remote-back-end-programming-jobs.rss,https://weworkremotely.com/categories/remote-front-end-programming-jobs.rss,https://weworkremotely.com/categories/remote-devops-sysadmin-jobs.rss,https://weworkremotely.com/remote-jobs.rss}") String feeds) {
        this.webClient = builder.codecs(c -> c.defaultCodecs().maxInMemorySize(MAX_FEED_BYTES)).build();
        this.usage = usage;
        this.enabled = enabled;
        this.feeds = Arrays.stream(feeds.split(",")).map(String::strip)
                .filter(f -> f.startsWith("https://weworkremotely.com/")).toList();
    }

    @Override public String id() { return "WEWORKREMOTELY"; }
    @Override public boolean enabled() { return enabled && !feeds.isEmpty(); }

    @Override
    public List<JobListing> fetch(Query query) {
        List<String> words = queryWords(query.text());
        if (words.isEmpty()) return List.of();
        String country = JobText.countryOf(query.location());
        boolean anyLocation = query.location() == null || query.location().isBlank();
        Map<String, JobListing> out = new LinkedHashMap<>();
        Instant now = Instant.now();
        for (String feed : feeds) {
            for (JobListing j : feed(feed)) {
                if (j.getExpiresAt() != null && j.getExpiresAt().isBefore(now)) continue;
                if (!mentionsAny(j, words)) continue;
                if (!anyLocation && !JobText.remoteFits(j.getRemoteCountries(), country)) continue;
                out.putIfAbsent(j.getExternalId(), j);
            }
        }
        return new ArrayList<>(out.values());
    }

    /** Search words worth matching on: generic words like "developer" alone would match everything. */
    static List<String> queryWords(String text) {
        if (text == null) return List.of();
        List<String> generic = List.of("developer", "engineer", "senior", "junior", "remote", "the", "and", "for", "lead", "jobs", "job");
        List<String> all = Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9+#.]+"))
                .filter(w -> w.length() >= 2).toList();
        List<String> specific = all.stream().filter(w -> !generic.contains(w)).toList();
        return specific.isEmpty() ? all : specific;
    }

    private static boolean mentionsAny(JobListing j, List<String> words) {
        String hay = (j.getTitle() + " " + String.join(" ", j.getSkills() == null ? List.of() : j.getSkills()))
                .toLowerCase(Locale.ROOT);
        return words.stream().anyMatch(w -> java.util.regex.Pattern
                .compile("(?<![a-z0-9])" + java.util.regex.Pattern.quote(w) + "(?![a-z0-9])").matcher(hay).find());
    }

    private List<JobListing> feed(String url) {
        CachedFeed cached = cache.get(url);
        if (cached != null && cached.fetchedAt().plus(FEED_TTL).isAfter(Instant.now())) return cached.jobs();
        try {
            usage.trackApiCall("weworkremotely");
            byte[] body = webClient.get().uri(url)
                    .header("Accept", "application/rss+xml, application/xml")
                    .retrieve().bodyToMono(byte[].class).block(Duration.ofSeconds(30));
            List<JobListing> jobs = parse(body);
            cache.put(url, new CachedFeed(Instant.now(), jobs));
            return jobs;
        } catch (Exception e) {
            log.warn("We Work Remotely feed {} failed: {}", url, e.getMessage());
            return cached != null ? cached.jobs() : List.of();   // stale beats nothing
        }
    }

    List<JobListing> parse(byte[] xml) {
        List<JobListing> jobs = new ArrayList<>();
        if (xml == null || xml.length == 0) return jobs;
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            // Untrusted XML: no DOCTYPEs, external entities or includes (prevents XXE).
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setFeature("http://xml.org/sax/features/external-general-entities", false);
            f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            f.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            f.setXIncludeAware(false);
            f.setExpandEntityReferences(false);
            Document doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
            NodeList items = doc.getElementsByTagName("item");
            for (int i = 0; i < items.getLength(); i++) {
                JobListing j = item((Element) items.item(i));
                if (j != null) jobs.add(j);
            }
        } catch (Exception e) {
            log.warn("Couldn't read a We Work Remotely feed: {}", e.getMessage());
        }
        return jobs;
    }

    private JobListing item(Element e) {
        String rawTitle = text(e, "title");
        String link = text(e, "link");
        if (rawTitle.isBlank() || !link.startsWith("https://weworkremotely.com/")) return null;
        // Titles are "Company: Job title".
        int colon = rawTitle.indexOf(": ");
        String company = colon > 0 ? rawTitle.substring(0, colon).strip() : "";
        String title = colon > 0 ? rawTitle.substring(colon + 2).strip() : rawTitle.strip();

        JobListing j = new JobListing();
        String guid = text(e, "guid");
        j.setExternalId("WWR-" + (guid.isBlank() ? link : guid));
        j.setSource(id());
        j.setVia("We Work Remotely");
        j.setSourceUrl(link);
        j.setApplyUrl(link);
        j.setTitle(title);
        j.setCompany(company);
        List<String> countries = regionCountries(text(e, "region"), text(e, "country"));
        j.setRemote(true);
        j.setRemoteCountries(countries);
        j.setLocation(JobText.remoteLocation(countries));
        // Some descriptions carry a literal backslash-n; make those real line breaks.
        j.setDescription(JobText.htmlToText(text(e, "description").replace("\\n", "\n")));
        j.setJobType(text(e, "type"));
        String skills = text(e, "skills");
        if (!skills.isBlank()) {
            j.setSkills(Arrays.stream(skills.split(",")).map(String::strip).filter(s -> !s.isEmpty()).toList());
        }
        Instant posted = date(text(e, "pubDate"));
        j.setPostedDate(posted != null ? posted : Instant.now());
        j.setExpiresAt(date(text(e, "expires_at")));
        j.setActive(true);
        return j;
    }

    /** "Anywhere in the World" is anywhere; "Canada Only" or "USA Only" is that country. */
    static List<String> regionCountries(String region, String country) {
        String r = region == null ? "" : region.strip();
        if (r.isEmpty() || r.toLowerCase(Locale.ROOT).startsWith("anywhere")) {
            return country == null || country.isBlank() ? List.of() : List.of(JobText.countryName(country));
        }
        String name = r.replaceAll("(?i)\\s+only$", "").strip();
        return switch (name.toLowerCase(Locale.ROOT)) {
            case "usa", "us", "united states" -> List.of("United States");
            case "uk", "united kingdom" -> List.of("United Kingdom");
            default -> List.of(name);
        };
    }

    private static String text(Element e, String tag) {
        NodeList n = e.getElementsByTagName(tag);
        return n.getLength() == 0 || n.item(0).getTextContent() == null ? "" : n.item(0).getTextContent().strip();
    }

    private static Instant date(String rfc1123) {
        if (rfc1123 == null || rfc1123.isBlank()) return null;
        try {
            return ZonedDateTime.parse(rfc1123, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (Exception e) {
            return null;
        }
    }
}
