package dev.nadir.studytracker.service;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlPolicyValidatorTest {

    private final UrlPolicyValidator validator = new UrlPolicyValidator();

    @Test
    void acceptsValidHttpAndHttpsUrlsAndNullOptionalUrls() {
        assertThat(validator.validateRequiredHttpUrl(" https://github.com/nadir-belarbi/study-tracker "))
                .isEqualTo("https://github.com/nadir-belarbi/study-tracker");
        assertThat(validator.validateOptionalHttpUrl("http://localhost:8080/demo"))
                .isEqualTo("http://localhost:8080/demo");
        assertThat(validator.validateOptionalHttpUrl("   ")).isNull();
        assertThat(validator.validateOptionalHttpUrl(null)).isNull();
    }

    @Test
    void blocksJavascriptDataAndFileSchemeXssVectors() {
        assertThatThrownBy(() -> validator.validateRequiredHttpUrl("javascript:alert(document.cookie)"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Disallowed URL scheme");

        assertThatThrownBy(() -> validator.validateOptionalHttpUrl("data:text/html,<script>alert(1)</script>"))
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> validator.validateRequiredHttpUrl("file:///etc/passwd"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsBlankRelativeOrHostlessUrls() {
        assertThatThrownBy(() -> validator.validateRequiredHttpUrl(" "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> validator.validateRequiredHttpUrl("/relative/path"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> validator.validateRequiredHttpUrl("https:///no-host"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
