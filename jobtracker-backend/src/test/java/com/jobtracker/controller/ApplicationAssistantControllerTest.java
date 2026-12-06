package com.jobtracker.controller;

import com.jobtracker.model.ApplicationAssist.Kind;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ApplicationAssistantControllerTest {

    @Test
    void parsesKindsFromThePath() {
        assertThat(ApplicationAssistantController.parseKind("fit")).isEqualTo(Kind.FIT);
        assertThat(ApplicationAssistantController.parseKind("bullets")).isEqualTo(Kind.BULLETS);
        assertThat(ApplicationAssistantController.parseKind("cover-letter")).isEqualTo(Kind.COVER_LETTER);
        assertThatThrownBy(() -> ApplicationAssistantController.parseKind("essay"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
