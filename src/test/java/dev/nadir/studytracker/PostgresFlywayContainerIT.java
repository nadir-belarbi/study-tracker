package dev.nadir.studytracker;

import dev.nadir.studytracker.support.PostgresContainerTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import static org.assertj.core.api.Assertions.assertThat;

@PostgresContainerTest
@Testcontainers
@SpringBootTest
@ActiveProfiles("postgres")
class PostgresFlywayContainerIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("studytracker_it")
            .withUsername("studytracker")
            .withPassword("studytracker_it_pw");

    @DynamicPropertySource
    static void registerDatasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private JdbcClient jdbcClient;

    @Test
    void appliesAllFlywayMigrationsCleanlyOnRealPostgreSql16() {
        Integer appliedMigrations = jdbcClient
                .sql("SELECT COUNT(*) FROM flyway_schema_history WHERE success = TRUE")
                .query(Integer.class)
                .single();
        assertThat(appliedMigrations).isGreaterThanOrEqualTo(1);

        String serverVersion = jdbcClient
                .sql("SHOW server_version")
                .query(String.class)
                .single();
        assertThat(serverVersion).startsWith("16.");
    }
}
