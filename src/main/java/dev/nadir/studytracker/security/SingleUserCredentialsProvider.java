package dev.nadir.studytracker.security;

import dev.nadir.studytracker.config.AppProperties;
import java.security.SecureRandom;
import java.util.HexFormat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class SingleUserCredentialsProvider implements UserDetailsService {

    private static final Logger LOG = LoggerFactory.getLogger(SingleUserCredentialsProvider.class);

    private final String username;
    private final String encodedPassword;
    private final boolean zeroKeyDemoAuth;

    public SingleUserCredentialsProvider(AppProperties properties, PasswordEncoder passwordEncoder) {
        String configuredUser = properties.auth().username();
        this.username = (configuredUser == null || configuredUser.isBlank()) ? "nadir" : configuredUser.trim();

        String configuredHash = properties.auth().passwordHash();
        String initialPassword = properties.auth().initialPassword();

        if (configuredHash != null && !configuredHash.isBlank()) {
            if (!isBcryptHash(configuredHash.trim())) {
                throw new IllegalStateException("APP_PASSWORD_HASH must be a valid BCrypt hash ($2a$, $2b$, or $2y$)");
            }
            this.encodedPassword = configuredHash.trim();
            this.zeroKeyDemoAuth = false;
        } else if (initialPassword != null && !initialPassword.isBlank()) {
            this.encodedPassword = passwordEncoder.encode(initialPassword);
            this.zeroKeyDemoAuth = false;
        } else {
            byte[] randomBytes = new byte[12];
            new SecureRandom().nextBytes(randomBytes);
            String ephemeralSecret = HexFormat.of().formatHex(randomBytes);
            this.encodedPassword = passwordEncoder.encode(ephemeralSecret);
            this.zeroKeyDemoAuth = true;
            LOG.info("Zero-Key Demo Mode active: no APP_PASSWORD_HASH configured. One-click Demo Mode sign-in is enabled.");
        }
    }

    @Override
    public UserDetails loadUserByUsername(String candidateUsername) throws UsernameNotFoundException {
        if (!username.equals(candidateUsername)) {
            throw new UsernameNotFoundException("Unknown user");
        }
        return buildPrincipal();
    }

    public UserDetails buildPrincipal() {
        return User.withUsername(username)
                .password(encodedPassword)
                .roles("STUDENT")
                .build();
    }

    public String getUsername() {
        return username;
    }

    public boolean isZeroKeyDemoAuth() {
        return zeroKeyDemoAuth;
    }

    private static boolean isBcryptHash(String hash) {
        return hash.startsWith("$2a$") || hash.startsWith("$2b$") || hash.startsWith("$2y$");
    }
}
