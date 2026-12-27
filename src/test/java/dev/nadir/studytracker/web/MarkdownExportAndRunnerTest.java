package dev.nadir.studytracker.web;

import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.service.DailyLogService;
import dev.nadir.studytracker.service.GateService;
import dev.nadir.studytracker.service.ReportExportRunner;
import dev.nadir.studytracker.service.ResourceService;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:m7export;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class MarkdownExportAndRunnerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DailyLogService dailyLogService;

    @Autowired
    private GateService gateService;

    @Autowired
    private ResourceService resourceService;

    @Autowired
    private ReportExportRunner reportExportRunner;

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void rendersAndDownloadsMarkdownReportContainingLogsGatesAndResources() throws Exception {
        dailyLogService.recordLog(
                LocalDate.of(2027, 1, 6),
                new BigDecimal("2.50"),
                "Implemented Flyway V1 and V2 migrations",
                "Windows CRLF line-ending warning",
                "Add MockMvc CSRF checks"
        );

        long phase1Id = gateService.loadGateSections().get(0).phase().id();
        gateService.saveEvidenceAndSignOff(
                phase1Id,
                "https://github.com/nadir-belarbi/study-tracker",
                null,
                null,
                false
        );

        ResourceService.ResourceRow firstRes = resourceService.loadBoard(null, null).rows().get(0);
        resourceService.updateResource(
                firstRes.item().id(),
                firstRes.item().title(),
                firstRes.item().url(),
                firstRes.item().category(),
                ResourceStatus.DOING,
                new BigDecimal("5.00"),
                "Part 2 exercises completed"
        );

        mockMvc.perform(get("/export").param("week", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Weekly Study Report — Week 1")))
                .andExpect(content().string(containsString("Implemented Flyway V1 and V2 migrations")))
                .andExpect(content().string(containsString("Windows CRLF line-ending warning")));

        mockMvc.perform(get("/export/weekly.md").param("week", "1"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("weekly-report-w1.md")))
                .andExpect(content().string(containsString("https://github.com/nadir-belarbi/study-tracker")))
                .andExpect(content().string(containsString("Part 2 exercises completed")));
    }

    @Test
    void exportsReportFileViaApplicationRunnerAndNoOpsWithoutFlag(@TempDir Path tempDir) throws Exception {
        reportExportRunner.run(new DefaultApplicationArguments());

        Path outFile = tempDir.resolve("nested/WEEKLY_REPORT.md");
        reportExportRunner.run(new DefaultApplicationArguments(
                "--export.output=" + outFile,
                "--export.week=2"
        ));

        assertThat(Files.exists(outFile)).isTrue();
        String markdown = Files.readString(outFile);
        assertThat(markdown).contains("# Weekly Study Report — Week 2");

        assertThatThrownBy(() -> reportExportRunner.run(new DefaultApplicationArguments("--export.output=   ")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
