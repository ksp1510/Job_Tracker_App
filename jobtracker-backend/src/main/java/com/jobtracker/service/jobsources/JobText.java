package com.jobtracker.service.jobsources;

import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Text helpers shared by the job sources: HTML to text, countries, and who a remote job is open to. */
public final class JobText {

    private JobText() {}

    private static final Pattern BLOCK_END = Pattern.compile("(?i)<\\s*(br\\s*/?|/p|/div|/h[1-6]|/li|/ul|/ol|/tr)\\s*>");
    private static final Pattern LIST_ITEM = Pattern.compile("(?i)<\\s*li[^>]*>");
    private static final Pattern DROP = Pattern.compile("(?is)<\\s*(script|style)[^>]*>.*?<\\s*/\\s*\\1\\s*>");
    private static final Pattern TAG = Pattern.compile("(?s)<[^>]*>");

    /** Readable plain text from a job description's HTML: paragraphs and list items on their own lines. */
    public static String htmlToText(String html) {
        if (html == null || html.isBlank()) return "";
        String s = DROP.matcher(html).replaceAll(" ");
        s = LIST_ITEM.matcher(s).replaceAll("\n• ");
        s = BLOCK_END.matcher(s).replaceAll("\n");
        s = TAG.matcher(s).replaceAll("");
        s = HtmlUtils.htmlUnescape(s).replace(' ', ' ');
        s = s.replaceAll("[ \\t]+", " ").replaceAll(" *\\n *", "\n").replaceAll("\\n{3,}", "\n\n")
                .replaceAll("\\n+• ", "\n• ");                 // list items on consecutive lines
        return s.strip();
    }

    // Words in a search location that tell us the country. Deliberately small: unknown places
    // only see remote jobs open to anyone.
    private static final Map<String, String> COUNTRY_WORDS = Map.ofEntries(
            Map.entry("canada", "Canada"), Map.entry("ontario", "Canada"), Map.entry("on", "Canada"),
            Map.entry("british columbia", "Canada"), Map.entry("bc", "Canada"), Map.entry("alberta", "Canada"),
            Map.entry("ab", "Canada"), Map.entry("quebec", "Canada"), Map.entry("qc", "Canada"),
            Map.entry("manitoba", "Canada"), Map.entry("mb", "Canada"), Map.entry("saskatchewan", "Canada"),
            Map.entry("sk", "Canada"), Map.entry("nova scotia", "Canada"), Map.entry("ns", "Canada"),
            Map.entry("new brunswick", "Canada"), Map.entry("nb", "Canada"), Map.entry("newfoundland", "Canada"),
            Map.entry("toronto", "Canada"), Map.entry("vancouver", "Canada"), Map.entry("montreal", "Canada"),
            Map.entry("calgary", "Canada"), Map.entry("ottawa", "Canada"), Map.entry("edmonton", "Canada"),
            Map.entry("winnipeg", "Canada"), Map.entry("mississauga", "Canada"), Map.entry("brampton", "Canada"),
            Map.entry("waterloo", "Canada"), Map.entry("halifax", "Canada"), Map.entry("gta", "Canada"),
            Map.entry("united states", "United States"), Map.entry("usa", "United States"), Map.entry("us", "United States"),
            Map.entry("new york", "United States"), Map.entry("san francisco", "United States"),
            Map.entry("seattle", "United States"), Map.entry("austin", "United States"), Map.entry("boston", "United States"),
            Map.entry("chicago", "United States"), Map.entry("los angeles", "United States"),
            Map.entry("united kingdom", "United Kingdom"), Map.entry("uk", "United Kingdom"),
            Map.entry("england", "United Kingdom"), Map.entry("london", "United Kingdom"),
            Map.entry("india", "India"), Map.entry("bangalore", "India"), Map.entry("bengaluru", "India"),
            Map.entry("mumbai", "India"), Map.entry("delhi", "India"), Map.entry("pune", "India"),
            Map.entry("hyderabad", "India"), Map.entry("chennai", "India"), Map.entry("ahmedabad", "India"),
            Map.entry("germany", "Germany"), Map.entry("berlin", "Germany"), Map.entry("france", "France"),
            Map.entry("paris", "France"), Map.entry("australia", "Australia"), Map.entry("sydney", "Australia"),
            Map.entry("melbourne", "Australia"), Map.entry("ireland", "Ireland"), Map.entry("dublin", "Ireland"),
            Map.entry("netherlands", "Netherlands"), Map.entry("amsterdam", "Netherlands"),
            Map.entry("spain", "Spain"), Map.entry("mexico", "Mexico"), Map.entry("brazil", "Brazil"),
            Map.entry("singapore", "Singapore"), Map.entry("remote", ""));

    /** ISO codes the job boards use, to country names. */
    private static final Map<String, String> COUNTRY_CODES = Map.ofEntries(
            Map.entry("CA", "Canada"), Map.entry("US", "United States"), Map.entry("GB", "United Kingdom"),
            Map.entry("UK", "United Kingdom"), Map.entry("IN", "India"), Map.entry("DE", "Germany"),
            Map.entry("FR", "France"), Map.entry("AU", "Australia"), Map.entry("IE", "Ireland"),
            Map.entry("NL", "Netherlands"), Map.entry("ES", "Spain"), Map.entry("MX", "Mexico"),
            Map.entry("BR", "Brazil"), Map.entry("SG", "Singapore"));

    /** Country names (or regions) to the countries they cover, for remote-job regions. */
    private static final Map<String, Set<String>> REGIONS = Map.of(
            "north america", Set.of("Canada", "United States", "Mexico"),
            "americas", Set.of("Canada", "United States", "Mexico", "Brazil"),
            "europe", Set.of("United Kingdom", "Germany", "France", "Ireland", "Netherlands", "Spain"),
            "emea", Set.of("United Kingdom", "Germany", "France", "Ireland", "Netherlands", "Spain"));

    private record CountryWord(Pattern pattern, String country) {}

    // Longer names first, so "british columbia" and "new york" win over shorter words inside them.
    private static final List<CountryWord> COUNTRY_PATTERNS = COUNTRY_WORDS.entrySet().stream()
            .sorted((a, b) -> b.getKey().length() - a.getKey().length())
            .map(e -> new CountryWord(Pattern.compile("(?<![a-z])" + Pattern.quote(e.getKey()) + "(?![a-z])"), e.getValue()))
            .toList();

    /** The country a search location is in, e.g. "Toronto, ON" gives "Canada"; null if we can't tell. */
    public static String countryOf(String location) {
        if (location == null || location.isBlank()) return null;
        String l = location.toLowerCase(Locale.ROOT);
        for (CountryWord w : COUNTRY_PATTERNS) {
            if (!w.country().isEmpty() && w.pattern().matcher(l).find()) return w.country();
        }
        return null;
    }

    /** A country code ("CA") or name to its name; unknown codes are returned as given. */
    public static String countryName(String codeOrName) {
        if (codeOrName == null || codeOrName.isBlank()) return null;
        String s = codeOrName.strip();
        return COUNTRY_CODES.getOrDefault(s.toUpperCase(Locale.ROOT), s);
    }

    /**
     * Whether a remote job open to {@code countries} (empty: anywhere) suits someone searching in
     * {@code searchCountry}. When we don't know the searcher's country, only jobs open to anyone fit.
     */
    public static boolean remoteFits(List<String> countries, String searchCountry) {
        if (countries == null || countries.isEmpty()) return true;
        if (searchCountry == null) return false;
        for (String c : countries) {
            if (c == null) continue;
            String name = countryName(c);
            if (name.equalsIgnoreCase(searchCountry)) return true;
            Set<String> region = REGIONS.get(name.toLowerCase(Locale.ROOT));
            if (region != null && region.contains(searchCountry)) return true;
        }
        return false;
    }

    // Shown first when a job is open to many countries, so the likely ones are visible.
    private static final List<String> PROMINENT = List.of("Canada", "United States", "United Kingdom", "India",
            "Germany", "Australia", "North America", "Americas", "Europe");

    /** "Remote: Canada, United States", "Remote: 36 countries incl. Canada, United States", or "Remote, anywhere". */
    public static String remoteLocation(List<String> countries) {
        if (countries == null || countries.isEmpty()) return "Remote, anywhere";
        if (countries.size() <= 3) return "Remote: " + String.join(", ", countries);
        List<String> known = PROMINENT.stream().filter(countries::contains).limit(2).toList();
        return "Remote: " + countries.size() + " countries" + (known.isEmpty() ? "" : " incl. " + String.join(", ", known));
    }

    /** Lower-case key for spotting the same job on two boards. */
    public static String sameJobKey(String company, String title) {
        return norm(company) + "|" + norm(title);
    }

    private static String norm(String s) {
        if (s == null) return "";
        return s.toLowerCase(Locale.ROOT)
                .replaceAll("\\b(inc|llc|ltd|corp|corporation|co|limited|gmbh)\\b\\.?", "")
                .replaceAll("[^a-z0-9]+", " ").strip();
    }
}
