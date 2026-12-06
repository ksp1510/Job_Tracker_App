package com.jobtracker.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.LinkedHashSet;
import java.util.List;

/** The user's corrections to their profile. Null fields are left unchanged. */
@Data
public class CandidateProfileUpdateRequest {

    @Size(max = 20)
    private List<@Size(max = 100) String> titles;

    @Size(max = 150)
    private List<@Size(max = 80) String> skills;

    @Size(max = 150)
    private List<@Size(max = 80) String> technologies;

    @Size(max = 3000)
    private String summary;

    @Min(0)
    @Max(720)
    private Integer totalExperienceMonths;

    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String region;

    @Size(max = 100)
    private String country;

    /** Trims, drops blanks and case-insensitive duplicates, keeps order. */
    public static List<String> clean(List<String> values) {
        LinkedHashSet<String> seenLower = new LinkedHashSet<>();
        return values.stream()
                .filter(v -> v != null && !v.isBlank())
                .map(String::strip)
                .filter(v -> seenLower.add(v.toLowerCase(java.util.Locale.ROOT)))
                .toList();
    }
}
