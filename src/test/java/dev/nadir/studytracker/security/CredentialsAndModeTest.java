package dev.nadir.studytracker.security;

import dev.nadir.studytracker.config.AppProperties;
import dev.nadir.studytracker.config.RuntimeModeService;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CredentialsAndModeTest {

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);

    @Test
    void acceptsValidConfiguredBcryptHashAndDisablesZeroKeyDemoAuth() {
        String hash = encoder.encode("StrongPass#2026");
        AppProperties props = new AppProperties(
                new AppProperties.Auth("nadir", hash, "", 5, 900),
                new AppProperties.Mode(true, "PostgreSQL 16"),
                null
        );

        SingleUserCredentialsProvider provider = new SingleUserCredentialsProvider(props, encoder);
        assertThat(provider.isZeroKeyDemoAuth()).isFalse();

        UserDetails details = provider.loadUserByUsername("nadir");
        assertThat(encoder.matches("StrongPass#2026", details.getPassword())).isTrue();
        assertThatThrownBy(() -> provider.loadUserByUsername("other"))
                .isInstanceOf(UsernameNotFoundException.class);
    }

    @Test
    void rejectsMalformedNonBcryptPasswordHash() {
        AppProperties props = new AppProperties(
                new AppProperties.Auth("nadir", "plain-text-not-bcrypt", "", 5, 900),
                null,
                null
        );

        assertThatThrownBy(() -> new SingleUserCredentialsProvider(props, encoder))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BCrypt");
    }

    @Test
    void enablesZeroKeyDemoModeWhenNoSecretsConfiguredAndTogglesRuntimeMode() {
        AppProperties props = new AppProperties(null, null, null);
        SingleUserCredentialsProvider provider = new SingleUserCredentialsProvider(props, encoder);

        assertThat(provider.isZeroKeyDemoAuth()).isTrue();
        assertThat(provider.getUsername()).isEqualTo("nadir");

        RuntimeModeService modeService = new RuntimeModeService(props);
        assertThat(modeService.isLiveMode()).isFalse();
        assertThat(modeService.getModeBadgeLabel()).isEqualTo("Demo Mode");

        assertThat(modeService.toggleMode()).isTrue();
        assertThat(modeService.getModeBadgeLabel()).isEqualTo("Live Mode");
        modeService.setLiveMode(false);
        assertThat(modeService.isLiveMode()).isFalse();
    }
}
