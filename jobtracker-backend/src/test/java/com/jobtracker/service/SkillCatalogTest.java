package com.jobtracker.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SkillCatalogTest {

    @Test
    void findsSkillsAndAliasesAsWholeWords() {
        assertThat(SkillCatalog.find("Senior Java/Spring Boot developer. Postgres, k8s and CI-CD; Node.js a plus."))
                .contains("Java", "Spring Boot", "PostgreSQL", "Kubernetes", "CI/CD", "Node.js");
        assertThat(SkillCatalog.find("We use JavaScript")).containsExactly("JavaScript");   // not "Java"
        assertThat(SkillCatalog.find("C#, C++ and .NET Core")).contains("C#", "C++", ".NET");
        assertThat(SkillCatalog.find("Must know Java.")).contains("Java");                  // sentence end
    }

    @Test
    void longestAliasWins() {
        assertThat(SkillCatalog.find("Spring Security and React Native")).contains("Spring Security", "React Native")
                .doesNotContain("Spring Boot");
    }

    @Test
    void ordinaryWordsAreNotSkills() {
        assertThat(SkillCatalog.find("Go above and beyond in R&D; react quickly, get some rest, "
                + "swift decisions, our spring term, rust-coloured walls, excel at teamwork")).isEmpty();
    }

    @Test
    void caseSensitiveAliasesStillMatchTheTechnology() {
        assertThat(SkillCatalog.find("React, REST, Swift and Golang")).contains("React", "REST APIs", "Swift", "Go");
    }

    @Test
    void specificSkillsImplyBroaderOnes() {
        assertThat(SkillCatalog.find("AWS (Lambda, S3, RDS)")).contains("AWS", "AWS Lambda", "Amazon S3", "Amazon RDS");
        assertThat(SkillCatalog.find("Spring Boot")).contains("Spring Boot", "Spring");
        assertThat(SkillCatalog.find("MySQL")).contains("MySQL", "SQL");
    }

    @Test
    void handlesNothing() {
        assertThat(SkillCatalog.find((String) null)).isEmpty();
        assertThat(SkillCatalog.find(" ")).isEmpty();
        assertThat(SkillCatalog.find(List.of("Registered nurse, patient care, IV therapy"))).isEmpty();
    }
}
