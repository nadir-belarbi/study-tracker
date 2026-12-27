package dev.nadir.studytracker;

import dev.nadir.studytracker.domain.PlanOverview;
import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.domain.WeeklyReviewReport;
import dev.nadir.studytracker.service.DailyLogService;
import dev.nadir.studytracker.service.GateService;
import dev.nadir.studytracker.service.MarkdownReportService;
import dev.nadir.studytracker.service.PlanService;
import dev.nadir.studytracker.service.ResourceService;
import dev.nadir.studytracker.service.StatsService;
import dev.nadir.studytracker.service.WeeklyReviewService;
import dev.nadir.studytracker.support.PostgresContainerTest;
import java.math.BigDecimal;
import java.time.LocalDate;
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
@SpringBootTest(properties = "app.mode.live-default=false")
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

    @Autowired
    private PlanService planService;

    @Autowired
    private DailyLogService dailyLogService;

    @Autowired
    private WeeklyReviewService weeklyReviewService;

    @Autowired
    private GateService gateService;

    @Autowired
    private ResourceService resourceService;

    @Autowired
    private StatsService statsService;

    @Autowired
    private MarkdownReportService markdownReportService;

    @Test
    void verifiesFlywaySeedAndFullDomainWorkflowsOnRealPostgreSql16() {
        String serverVersion = jdbcClient.sql("SHOW server_version").query(String.class).single();
        assertThat(serverVersion).startsWith("16.");

        PlanOverview overview = planService.loadOverview();
        assertThat(overview.totalCoreWeeks()).isEqualTo(40);
        assertThat(overview.corePhases()).hasSize(6);
        assertThat(overview.sideTrackPhases()).hasSize(1);
        assertThat(overview.settings().planStartDate()).isEqualTo(LocalDate.of(2027, 1, 4));
        assertThat(overview.settings().summerStartDate()).isEqualTo(LocalDate.of(2027, 6, 7));
        assertThat(overview.settings().summerEndDate()).isEqualTo(LocalDate.of(2027, 9, 12));
        assertThat(overview.corePhases().get(0).weeks().get(0).startDate()).isEqualTo(LocalDate.of(2027, 1, 4));
        assertThat(overview.corePhases().get(5).weeks().get(3).endDate()).isEqualTo(LocalDate.of(2027, 10, 10));

        long week1Id = overview.corePhases().get(0).weeks().get(0).id();
        planService.toggleWeekCompleted(week1Id);

        dailyLogService.recordLog(
                LocalDate.of(2027, 2, 16),
                new BigDecimal("1.75"),
                "Verified Flyway SQL on PostgreSQL 16",
                "",
                "Run weekly review"
        );

        weeklyReviewService.addExam("Bases de Datos", "PostgreSQL 16 Practical", LocalDate.of(2027, 2, 18), "");
        WeeklyReviewReport w7 = weeklyReviewService.buildReview(7);
        assertThat(w7.budget().effectiveBudgetHours()).isEqualByComparingTo(new BigDecimal("2.00"));
        assertThat(w7.loggedHours()).isEqualByComparingTo(new BigDecimal("1.75"));

        long phase1Id = overview.corePhases().get(0).phase().id();
        gateService.addChecklistItem(phase1Id, "PostgreSQL 16 identity sequences advance cleanly");
        gateService.saveEvidenceAndSignOff(
                phase1Id,
                "https://github.com/nadir-belarbi/study-tracker",
                null,
                null,
                true
        );

        resourceService.addResource(
                phase1Id,
                "PostgreSQL 16 Official Manual",
                "https://www.postgresql.org/docs/16/",
                "SQL",
                ResourceStatus.DOING,
                new BigDecimal("3.00"),
                "Identity columns and indexing"
        );

        assertThat(statsService.buildStats().weeklyBars()).hasSize(40);
        assertThat(markdownReportService.generateWeeklyReport(7).markdown())
                .contains("Verified Flyway SQL on PostgreSQL 16")
                .contains("2.00h");
    }
}
