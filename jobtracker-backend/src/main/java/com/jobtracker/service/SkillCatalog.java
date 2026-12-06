package com.jobtracker.service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds known skills in free text (job descriptions, resume skills, summaries), so jobs without
 * a skills list can still be compared skill by skill. Aliases map to one display name, e.g.
 * "k8s" and "kubernetes" both give "Kubernetes".
 *
 * <p>Aliases match whole words, case-insensitively. An alias starting with "=" matches only with
 * that exact case: it's for words that are also ordinary English ("React", "REST", "Swift"). A
 * display name starting with "!" is never matched itself ("Go", "R"), only through its aliases.
 */
final class SkillCatalog {

    private SkillCatalog() {}

    /** "Display name|alias|alias…". The display name is an alias too, unless it has an "=Name" twin or starts with "!". */
    private static final String[] ENTRIES = {
            // Languages
            "Java", "Kotlin", "Scala", "Python", "C#|c sharp", "C++|cpp", "!Go|golang|go lang",
            "Rust|=Rust", "Ruby", "PHP", "Perl", "Swift|=Swift", "Objective-C|objective c",
            "JavaScript|java script|ecmascript|es6", "TypeScript", "SQL", "PL/SQL|plsql", "Bash|shell scripting",
            "PowerShell", "!R|=R programming|=R language", "MATLAB", "Groovy", "Dart", "Elixir", "Haskell",
            // Backend frameworks and libraries
            "Spring Boot|springboot|spring-boot", "!Spring|spring framework|spring mvc",
            "Spring Security", "Spring Cloud", "Hibernate", "JPA", "Node.js|nodejs|node js|=Node",
            "Express.js|expressjs|express js", "NestJS|nest.js", "Django", "Flask", "FastAPI",
            ".NET|dotnet|.net core|.net framework", "ASP.NET|asp.net core", "Ruby on Rails|rails|=Rails",
            "Laravel", "Quarkus", "Micronaut",
            // Frontend
            "React|react.js|reactjs|=React", "React Native", "Next.js|nextjs", "Angular|angularjs|angular.js",
            "Vue.js|vue|vuejs", "Svelte", "Redux", "RxJS", "jQuery", "HTML|html5", "CSS|css3",
            "Sass|scss", "Tailwind CSS|tailwind|tailwindcss", "Bootstrap", "Material UI|mui", "Webpack", "Vite",
            // Mobile
            "Android", "iOS|=iOS", "Flutter", "Xamarin",
            // APIs and architecture
            "REST APIs|rest api|rest apis|restful|restful apis|restful services|rest services|=REST",
            "GraphQL", "gRPC", "SOAP|=SOAP", "Microservices|microservice|micro-services|micro services",
            "Event-driven architecture|event-driven|event driven",
            "Kafka|apache kafka", "RabbitMQ", "ActiveMQ", "WebSockets|websocket",
            "OAuth|oauth2|oauth 2.0", "JWT|json web token|json web tokens", "Auth0", "SAML",
            "Keycloak", "OpenID Connect|oidc",
            // Data stores
            "MySQL", "PostgreSQL|postgres", "MongoDB|mongo", "Oracle Database|oracle db|=Oracle",
            "SQL Server|mssql|ms sql|microsoft sql server", "SQLite", "Redis", "Elasticsearch|elastic search",
            "DynamoDB", "Cassandra", "NoSQL", "Snowflake|=Snowflake", "BigQuery", "Firebase", "Neo4j",
            // Cloud and DevOps
            "AWS|amazon web services", "AWS Lambda|lambda", "Amazon S3|s3|=S3", "Amazon RDS|rds", "Amazon EC2|ec2",
            "Azure|microsoft azure", "GCP|google cloud|google cloud platform",
            "Docker", "Kubernetes|k8s", "OpenShift", "Terraform", "Ansible", "Helm",
            "Jenkins", "GitHub Actions", "GitLab CI|gitlab ci/cd", "CircleCI",
            "CI/CD|cicd|ci / cd|ci-cd|continuous integration|continuous delivery|continuous deployment",
            "Git", "GitHub", "GitLab", "Bitbucket", "Linux", "Unix", "Nginx", "Maven", "Gradle",
            "Prometheus", "Grafana", "Datadog", "Splunk", "ELK|elk stack",
            // Testing
            "JUnit|junit5", "Mockito", "Selenium", "Cypress", "Playwright", "Jest", "Postman",
            "TDD|test-driven development|test driven development|test-driven",
            "Unit testing|unit tests|unit test", "Integration testing|integration tests",
            // Data and AI
            "Machine learning|=ML", "Deep learning", "NLP|natural language processing",
            "LLMs|llm|large language models|large language model|generative ai|genai",
            "Pandas", "NumPy", "scikit-learn|sklearn", "TensorFlow", "PyTorch", "Apache Spark|pyspark|=Spark",
            "Hadoop", "Airflow|apache airflow", "dbt|=dbt", "ETL", "Power BI|powerbi", "Tableau",
            "Excel|microsoft excel|ms excel|=Excel",
            // Practices and tools
            "Agile", "Scrum", "Kanban", "Jira", "Confluence", "Figma",
            "OOP|object-oriented|object oriented", "Design patterns", "Data structures", "Algorithms",
            "System design", "Distributed systems", "Multithreading|concurrency",
    };

    private record Alias(String text, String skill) {}

    private static final Pattern INSENSITIVE;
    private static final Pattern SENSITIVE;
    private static final Map<String, String> INSENSITIVE_SKILL = new HashMap<>();
    private static final Map<String, String> SENSITIVE_SKILL = new HashMap<>();

    static {
        List<Alias> insensitive = new ArrayList<>();
        List<Alias> sensitive = new ArrayList<>();
        for (String entry : ENTRIES) {
            String[] parts = entry.split("\\|");
            boolean nameIsAlias = !parts[0].startsWith("!");
            String skill = nameIsAlias ? parts[0] : parts[0].substring(1);
            for (int i = nameIsAlias ? 0 : 1; i < parts.length; i++) {
                String a = parts[i];
                if (a.startsWith("=")) {
                    sensitive.add(new Alias(a.substring(1), skill));
                } else if (i > 0 || !hasCaseSensitiveTwin(parts)) {
                    insensitive.add(new Alias(a.toLowerCase(Locale.ROOT), skill));
                }
            }
        }
        insensitive.forEach(a -> INSENSITIVE_SKILL.putIfAbsent(a.text(), a.skill()));
        sensitive.forEach(a -> SENSITIVE_SKILL.putIfAbsent(a.text(), a.skill()));
        INSENSITIVE = compile(insensitive, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
        SENSITIVE = compile(sensitive, 0);
    }

    /** A display name that is also listed as "=Name" is matched only with that exact case. */
    private static boolean hasCaseSensitiveTwin(String[] parts) {
        for (int i = 1; i < parts.length; i++) {
            if (parts[i].equals("=" + parts[0])) return true;
        }
        return false;
    }

    /**
     * Whole-word alternation, longest alias first so "spring boot" wins over "spring". A token
     * can't continue into letters, digits, '+' or '#', or into '.' followed by a letter ("node.js"
     * isn't "node", but "Java." at the end of a sentence is "Java").
     */
    private static Pattern compile(List<Alias> aliases, int flags) {
        String alternation = aliases.stream().map(Alias::text).distinct()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote)
                .reduce((a, b) -> a + "|" + b).orElse("(?!)");
        return Pattern.compile("(?<![\\p{L}\\p{N}+#.])(" + alternation + ")(?![\\p{L}\\p{N}+#]|\\.[\\p{L}\\p{N}])", flags);
    }

    /** A specific skill implies its broader one: experience with AWS Lambda is AWS experience. */
    private static final Map<String, String> IMPLIES = Map.ofEntries(
            Map.entry("AWS Lambda", "AWS"), Map.entry("Amazon S3", "AWS"), Map.entry("Amazon RDS", "AWS"),
            Map.entry("Amazon EC2", "AWS"), Map.entry("DynamoDB", "AWS"),
            Map.entry("Spring Boot", "Spring"), Map.entry("Spring Security", "Spring"), Map.entry("Spring Cloud", "Spring"),
            Map.entry("Next.js", "React"), Map.entry("ASP.NET", ".NET"), Map.entry("Ruby on Rails", "Ruby"),
            Map.entry("Express.js", "Node.js"), Map.entry("NestJS", "Node.js"),
            Map.entry("GitHub", "Git"), Map.entry("GitLab", "Git"), Map.entry("Bitbucket", "Git"),
            Map.entry("PostgreSQL", "SQL"), Map.entry("MySQL", "SQL"), Map.entry("SQL Server", "SQL"),
            Map.entry("Oracle Database", "SQL"), Map.entry("TDD", "Unit testing"));

    /** Known skills in the text, by display name, in the order they first appear, plus the broader skills they imply. */
    static Set<String> find(String text) {
        Set<String> found = new LinkedHashSet<>();
        if (text == null || text.isBlank()) return found;
        List<int[]> at = new ArrayList<>();          // {position, index into names}
        List<String> names = new ArrayList<>();
        collect(INSENSITIVE.matcher(text), INSENSITIVE_SKILL, true, at, names);
        collect(SENSITIVE.matcher(text), SENSITIVE_SKILL, false, at, names);
        at.sort(Comparator.comparingInt(a -> a[0]));
        at.forEach(a -> found.add(names.get(a[1])));
        for (String skill : List.copyOf(found)) {
            String broader = IMPLIES.get(skill);
            if (broader != null) found.add(broader);
        }
        return found;
    }

    private static void collect(Matcher m, Map<String, String> skills, boolean lower, List<int[]> at, List<String> names) {
        while (m.find()) {
            String skill = skills.get(lower ? m.group(1).toLowerCase(Locale.ROOT) : m.group(1));
            if (skill != null) {
                at.add(new int[]{m.start(1), names.size()});
                names.add(skill);
            }
        }
    }

    /** Known skills across several pieces of text. */
    static Set<String> find(List<String> texts) {
        Set<String> found = new LinkedHashSet<>();
        if (texts != null) texts.forEach(t -> found.addAll(find(t)));
        return found;
    }
}
