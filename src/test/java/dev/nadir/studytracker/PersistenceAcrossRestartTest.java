package dev.nadir.studytracker;

import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.DawExam;
import dev.nadir.studytracker.service.DailyLogService;
import dev.nadir.studytracker.service.GateService;
import dev.nadir.studytracker.service.WeeklyReviewService;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.web.ServerProperties;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

class PersistenceAcrossRestartTest {

    @Test
    void persistsLogsExamsAndGateStatusAcrossApplicationRestarts(@TempDir Path tempDir) {
        String dbFile = tempDir.resolve("studytracker").toAbsolutePath().toString().replace('\\', '/');
        String jdbcUrl = "jdbc:h2:file:" + dbFile
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;WRITE_DELAY=0";

        // Boot 1: write a daily log, an exam, and update gate item + evidence URL
        long phase1Id;
        long firstGateItemId;
        try (ConfigurableApplicationContext ctx1 = startContext(jdbcUrl)) {
            DailyLogService logService = ctx1.getBean(DailyLogService.class);
            WeeklyReviewService reviewService = ctx1.getBean(WeeklyReviewService.class);
            GateService gateService = ctx1.getBean(GateService.class);

            logService.recordLog(
                    LocalDate.of(2027, 1, 5),
                    new BigDecimal("2.50"),
                    "Persisted across restart",
                    "",
                    "Verify on boot 2"
            );
            reviewService.addExam(
                    "Bases de Datos",
                    "SQL Restart Verification Exam",
                    LocalDate.of(2027, 2, 18),
                    "Keep notes"
            );

            GateService.PhaseGateSection phase1 = gateService.loadGateSections().get(0);
            phase1Id = phase1.phase().id();
            firstGateItemId = phase1.items().get(0).id();
            gateService.toggleChecklistItem(firstGateItemId);
            gateService.saveEvidenceAndSignOff(
                    phase1Id,
                    "https://github.com/nadir-belarbi/study-tracker",
                    null,
                    null,
                    true
            );
        }

        assertThat(Files.exists(tempDir.resolve("studytracker.mv.db"))).isTrue();

        // Boot 2: fresh Spring context pointing at the exact same file DB
        try (ConfigurableApplicationContext ctx2 = startContext(jdbcUrl)) {
            DailyLogService logService = ctx2.getBean(DailyLogService.class);
            WeeklyReviewService reviewService = ctx2.getBean(WeeklyReviewService.class);
            GateService gateService = ctx2.getBean(GateService.class);

            List<DailyLog> logs = logService.loadDashboard().logs();
            assertThat(logs).hasSize(1);
            assertThat(logs.get(0).shipped()).isEqualTo("Persisted across restart");
            assertThat(logs.get(0).hoursStudied()).isEqualByComparingTo(new BigDecimal("2.50"));

            List<DawExam> exams = reviewService.loadExamCalendar().exams();
            assertThat(exams).hasSize(1);
            assertThat(exams.get(0).title()).isEqualTo("SQL Restart Verification Exam");
            assertThat(exams.get(0).examDate()).isEqualTo(LocalDate.of(2027, 2, 18));

            GateService.PhaseGateSection phase1 = gateService.loadGateSections().stream()
                    .filter(s -> s.phase().id() == phase1Id)
                    .findFirst()
                    .orElseThrow();
            assertThat(phase1.phase().gateCompleted()).isTrue();
            assertThat(phase1.phase().repoUrl()).isEqualTo("https://github.com/nadir-belarbi/study-tracker");
            assertThat(phase1.items().stream().filter(i -> i.id() == firstGateItemId).findFirst().orElseThrow().completed())
                    .isTrue();
        }
    }

    @Test
    void bindsEmbeddedServerStrictlyToLocalhostByDefault(@TempDir Path tempDir) throws Exception {
        String dbFile = tempDir.resolve("bindtest").toAbsolutePath().toString().replace('\\', '/');
        String jdbcUrl = "jdbc:h2:file:" + dbFile + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE";

        try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(StudyTrackerApplication.class).run(
                "--server.port=0",
                "--spring.datasource.url=" + jdbcUrl,
                "--app.mode.live-default=false"
        )) {
            ServerProperties serverProperties = ctx.getBean(ServerProperties.class);
            assertThat(serverProperties.getAddress()).isEqualTo(InetAddress.getByName("127.0.0.1"));

            int port = ((ServletWebServerApplicationContext) ctx).getWebServer().getPort();
            try (Socket socket = new Socket("127.0.0.1", port)) {
                assertThat(socket.isConnected()).isTrue();
            }
        }
    }

    private static ConfigurableApplicationContext startContext(String jdbcUrl) {
        return new SpringApplicationBuilder(StudyTrackerApplication.class).run(
                "--spring.main.web-application-type=none",
                "--spring.datasource.url=" + jdbcUrl,
                "--app.mode.live-default=false"
        );
    }
}
