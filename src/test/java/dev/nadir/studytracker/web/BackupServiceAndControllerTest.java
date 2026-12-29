package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.BackupService;
import dev.nadir.studytracker.service.DailyLogService;
import dev.nadir.studytracker.service.GateService;
import dev.nadir.studytracker.service.WeeklyReviewService;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:v102backup;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class BackupServiceAndControllerTest {

    @TempDir
    static Path tempBackupDir;

    @DynamicPropertySource
    static void registerBackupDir(DynamicPropertyRegistry registry) {
        registry.add("app.backup.dir", () -> tempBackupDir.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DailyLogService dailyLogService;

    @Autowired
    private WeeklyReviewService weeklyReviewService;

    @Autowired
    private GateService gateService;

    @BeforeEach
    void clearTempBackups() throws IOException {
        if (Files.exists(tempBackupDir)) {
            try (Stream<Path> files = Files.list(tempBackupDir)) {
                for (Path p : files.toList()) {
                    Files.deleteIfExists(p);
                }
            }
        }
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void exportsAndRestoresValidJsonBackupAtomically() throws Exception {
        dailyLogService.recordLog(LocalDate.of(2027, 1, 5), new BigDecimal("2.00"), "Original log", "", "Next");
        weeklyReviewService.addExam("BBDD", "SQL Exam", LocalDate.of(2027, 2, 18), "Chapter 1-4");

        GateService.PhaseGateSection phase1 = gateService.loadGateSections().get(0);
        gateService.toggleChecklistItem(phase1.items().get(0).id());
        gateService.saveEvidenceAndSignOff(
                phase1.phase().id(),
                "https://github.com/nadir-belarbi/study-tracker",
                null,
                null,
                true
        );

        byte[] backupBytes = mockMvc.perform(get("/export/backup.json"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", containsString("study-tracker-backup.json")))
                .andExpect(content().string(containsString("Original log")))
                .andReturn()
                .getResponse()
                .getContentAsByteArray();

        // Mutate database state after export
        dailyLogService.recordLog(LocalDate.of(2027, 1, 6), new BigDecimal("4.00"), "Extra later log", "", "None");
        weeklyReviewService.deleteExam(weeklyReviewService.loadExamCalendar().exams().get(0).id());
        gateService.saveEvidenceAndSignOff(phase1.phase().id(), null, null, null, false);

        // Restore original snapshot
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "backup.json",
                "application/json",
                backupBytes
        );

        // 1. Missing CSRF token -> 403 Forbidden, state untouched, no backup file created
        mockMvc.perform(multipart("/export/restore").file(file).param("confirmReplace", "true"))
                .andExpect(status().isForbidden());
        assertThat(dailyLogService.loadDashboard().logs()).hasSize(2);
        assertThat(listPreRestoreFiles()).isEmpty();

        // 2. Missing explicit confirmation checkbox -> 400 Bad Request, state untouched, no backup file created
        mockMvc.perform(multipart("/export/restore").file(file).with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("Please confirm that restoring will replace")));
        assertThat(dailyLogService.loadDashboard().logs()).hasSize(2);
        assertThat(listPreRestoreFiles()).isEmpty();

        // 3. Confirmed restore with CSRF -> saves automatic pre-restore backup first, then restores original snapshot
        mockMvc.perform(multipart("/export/restore")
                        .file(file)
                        .param("confirmReplace", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/export"));

        List<Path> autoBackups = listPreRestoreFiles();
        assertThat(autoBackups).hasSize(1);
        Path autoBackupFile = autoBackups.get(0);
        assertThat(autoBackupFile.getFileName().toString()).startsWith("pre-restore-").endsWith(".json");
        assertThat(Files.readString(autoBackupFile)).contains("Extra later log");

        assertThat(dailyLogService.loadDashboard().logs()).hasSize(1);
        assertThat(dailyLogService.loadDashboard().logs().get(0).shipped()).isEqualTo("Original log");
        assertThat(weeklyReviewService.loadExamCalendar().exams()).hasSize(1);
        assertThat(weeklyReviewService.loadExamCalendar().exams().get(0).title()).isEqualTo("SQL Exam");

        GateService.PhaseGateSection restoredPhase1 = gateService.loadGateSections().get(0);
        assertThat(restoredPhase1.phase().gateCompleted()).isTrue();
        assertThat(restoredPhase1.phase().repoUrl()).isEqualTo("https://github.com/nadir-belarbi/study-tracker");
        assertThat(restoredPhase1.items().get(0).completed()).isTrue();

        // 4. Restoring from the automatically saved pre-restore file recovers the pre-restore state
        MockMultipartFile safetyRestore = new MockMultipartFile(
                "file",
                autoBackupFile.getFileName().toString(),
                "application/json",
                Files.readAllBytes(autoBackupFile)
        );
        mockMvc.perform(multipart("/export/restore")
                        .file(safetyRestore)
                        .param("confirmReplace", "true")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/export"));

        assertThat(dailyLogService.loadDashboard().logs()).hasSize(2);
        assertThat(listPreRestoreFiles()).hasSize(2);
    }

    @Test
    @WithMockUser(username = "nadir", roles = "STUDENT")
    void rejectsMalformedWrongTypeUnsafeUrlAndOversizedBackupsWithoutTouchingData() throws Exception {
        dailyLogService.recordLog(LocalDate.of(2027, 1, 5), new BigDecimal("1.50"), "Protected log", "", "Keep");

        // 1. Malformed JSON
        uploadAndExpect400("{not valid json", "not valid JSON");

        // 2. Wrong types: string instead of number for hoursStudied
        uploadAndExpect400("""
                {
                  "schemaVersion": 1,
                  "logs": [{"logDate":"2027-01-05","hoursStudied":"two","shipped":"X","blockers":"","nextStep":"Y"}],
                  "exams": [],
                  "gates": []
                }
                """, "must be a number");

        // 3. Wrong types: string instead of boolean for completed
        uploadAndExpect400("""
                {
                  "schemaVersion": 1,
                  "logs": [],
                  "exams": [],
                  "gates": [{"phaseNumber":1,"gateCompleted":"true","items":[]}]
                }
                """, "must be a boolean");

        // 4. Wrong schemaVersion
        uploadAndExpect400("""
                {
                  "schemaVersion": 99,
                  "logs": [],
                  "exams": [],
                  "gates": []
                }
                """, "Unsupported backup schemaVersion");

        // 5. Duplicate logDate inside backup
        uploadAndExpect400("""
                {
                  "schemaVersion": 1,
                  "logs": [
                    {"logDate":"2027-01-05","hoursStudied":1.0,"shipped":"A","blockers":"","nextStep":"B"},
                    {"logDate":"2027-01-05","hoursStudied":2.0,"shipped":"C","blockers":"","nextStep":"D"}
                  ],
                  "exams": [],
                  "gates": []
                }
                """, "duplicates date");

        // 6. Unsafe javascript: URL in gate evidence
        uploadAndExpect400("""
                {
                  "schemaVersion": 1,
                  "logs": [],
                  "exams": [],
                  "gates": [{"phaseNumber":1,"gateCompleted":false,"repoUrl":"javascript:alert(1)","items":[]}]
                }
                """, "Disallowed URL scheme");

        // 7. Oversized file (> 1 MiB)
        byte[] oversized = new byte[BackupService.MAX_BACKUP_BYTES + 10];
        MockMultipartFile bigFile = new MockMultipartFile("file", "big.json", "application/json", oversized);
        mockMvc.perform(multipart("/export/restore")
                        .file(bigFile)
                        .param("confirmReplace", "true")
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("1 MiB size limit")));

        // 8. Empty file
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.json", "application/json", new byte[0]);
        mockMvc.perform(multipart("/export/restore")
                        .file(emptyFile)
                        .param("confirmReplace", "true")
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("non-empty")));

        // Existing data remained completely untouched and no pre-restore files were written
        assertThat(dailyLogService.loadDashboard().logs()).hasSize(1);
        assertThat(dailyLogService.loadDashboard().logs().get(0).shipped()).isEqualTo("Protected log");
        assertThat(listPreRestoreFiles()).isEmpty();
    }

    private void uploadAndExpect400(String json, String expectedMessage) throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "bad.json",
                "application/json",
                json.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/export/restore")
                        .file(file)
                        .param("confirmReplace", "true")
                        .with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(containsString(expectedMessage)));
    }

    private static List<Path> listPreRestoreFiles() throws IOException {
        if (!Files.exists(tempBackupDir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(tempBackupDir)) {
            return stream
                    .filter(p -> p.getFileName().toString().startsWith("pre-restore-"))
                    .toList();
        }
    }
}
