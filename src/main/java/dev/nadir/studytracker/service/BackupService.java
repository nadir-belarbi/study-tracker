package dev.nadir.studytracker.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.nadir.studytracker.domain.DailyLog;
import dev.nadir.studytracker.domain.GateItem;
import dev.nadir.studytracker.domain.Phase;
import dev.nadir.studytracker.repository.DailyLogRepository;
import dev.nadir.studytracker.repository.ExamRepository;
import dev.nadir.studytracker.repository.GateRepository;
import dev.nadir.studytracker.repository.PlanRepository;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BackupService {

    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_BACKUP_BYTES = 1_048_576;

    private static final int MAX_LOGS = 5_000;
    private static final int MAX_EXAMS = 500;
    private static final int MAX_GATES = 20;
    private static final int MAX_GATE_ITEMS = 200;
    private static final BigDecimal MAX_LOG_HOURS = new BigDecimal("24.00");

    private static final Set<String> TOP_KEYS = Set.of("schemaVersion", "exportedAt", "logs", "exams", "gates");
    private static final Set<String> LOG_KEYS = Set.of("logDate", "hoursStudied", "shipped", "blockers", "nextStep");
    private static final Set<String> EXAM_KEYS = Set.of("subject", "title", "examDate", "notes");
    private static final Set<String> GATE_KEYS = Set.of(
            "phaseNumber", "gateCompleted", "repoUrl", "liveUrl", "writeupUrl", "items"
    );
    private static final Set<String> GATE_ITEM_KEYS = Set.of("label", "completed");
    private static final DateTimeFormatter BACKUP_TS_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    private final PlanRepository planRepository;
    private final DailyLogRepository dailyLogRepository;
    private final ExamRepository examRepository;
    private final GateRepository gateRepository;
    private final UrlPolicyValidator urlPolicyValidator;
    private final ObjectMapper strictMapper;
    private final Clock clock;
    private final Path backupDirectory;

    public BackupService(
            PlanRepository planRepository,
            DailyLogRepository dailyLogRepository,
            ExamRepository examRepository,
            GateRepository gateRepository,
            UrlPolicyValidator urlPolicyValidator,
            ObjectMapper objectMapper,
            Clock clock,
            @Value("${app.backup.dir:./data/backups}") String backupDir
    ) {
        this.planRepository = planRepository;
        this.dailyLogRepository = dailyLogRepository;
        this.examRepository = examRepository;
        this.gateRepository = gateRepository;
        this.urlPolicyValidator = urlPolicyValidator;
        this.strictMapper = objectMapper.copy()
                .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
                .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.clock = clock;
        this.backupDirectory = Path.of(backupDir);
    }

    @Transactional(readOnly = true)
    public byte[] exportJson() {
        List<LogBackup> logs = dailyLogRepository.findAllOrderByDateDesc().stream()
                .sorted(Comparator.comparing(DailyLog::logDate))
                .map(l -> new LogBackup(
                        l.logDate().toString(),
                        l.hoursStudied(),
                        l.shipped(),
                        l.blockers(),
                        l.nextStep()
                ))
                .toList();

        List<ExamBackup> exams = examRepository.findAllOrderedByDate().stream()
                .map(e -> new ExamBackup(e.subject(), e.title(), e.examDate().toString(), e.notes()))
                .toList();

        Map<Long, List<GateItem>> itemsByPhase = planRepository.findAllGateItems().stream()
                .collect(Collectors.groupingBy(GateItem::phaseId));

        List<GateBackup> gates = planRepository.findAllPhases().stream()
                .map(p -> new GateBackup(
                        p.phaseNumber(),
                        p.gateCompleted(),
                        p.repoUrl(),
                        p.liveUrl(),
                        p.writeupUrl(),
                        itemsByPhase.getOrDefault(p.id(), List.of()).stream()
                                .map(item -> new GateItemBackup(item.label(), item.completed()))
                                .toList()
                ))
                .toList();

        BackupPayload payload = new BackupPayload(SCHEMA_VERSION, clock.instant().toString(), logs, exams, gates);
        try {
            return strictMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(payload);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to serialize backup JSON.", ex);
        }
    }

    @Transactional
    public RestoreSummary restoreJson(byte[] jsonBytes) {
        if (jsonBytes == null || jsonBytes.length == 0) {
            throw new IllegalArgumentException("Backup file is empty.");
        }
        if (jsonBytes.length > MAX_BACKUP_BYTES) {
            throw new IllegalArgumentException("Backup file exceeds the 1 MiB size limit.");
        }

        JsonNode root;
        try {
            root = strictMapper.readTree(jsonBytes);
        } catch (IOException ex) {
            throw new IllegalArgumentException("Backup file is not valid JSON.");
        }

        if (root == null || !root.isObject()) {
            throw new IllegalArgumentException("Backup root must be a JSON object.");
        }
        rejectUnknownFields(root, TOP_KEYS, "backup");

        int version = requireExactInt(root, "schemaVersion", "backup");
        if (version != SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported backup schemaVersion: " + version + " (expected 1).");
        }
        if (root.has("exportedAt") && !root.get("exportedAt").isNull()) {
            requireText(root, "exportedAt", 64, false, "backup");
        }

        Map<Integer, Long> phaseIdByNumber = new HashMap<>();
        for (Phase phase : planRepository.findAllPhases()) {
            phaseIdByNumber.put(phase.phaseNumber(), phase.id());
        }

        List<ValidatedLog> logs = parseLogs(requireArray(root, "logs", MAX_LOGS, "backup"));
        List<ValidatedExam> exams = parseExams(requireArray(root, "exams", MAX_EXAMS, "backup"));
        List<ValidatedGate> gates = parseGates(requireArray(root, "gates", MAX_GATES, "backup"), phaseIdByNumber);

        // Save an automatic timestamped backup of current data before replacing anything.
        Path safetyBackup = writeAutomaticPreRestoreBackup();

        // Apply atomically after full validation and pre-restore safety backup succeed.
        dailyLogRepository.deleteAll();
        for (ValidatedLog log : logs) {
            Long weekId = dailyLogRepository.resolveWeekIdForDate(log.logDate()).orElse(null);
            dailyLogRepository.saveOrUpdateForDate(
                    log.logDate(),
                    weekId,
                    log.hoursStudied(),
                    log.shipped(),
                    log.blockers(),
                    log.nextStep()
            );
        }

        examRepository.deleteAll();
        for (ValidatedExam exam : exams) {
            examRepository.create(exam.subject(), exam.title(), exam.examDate(), exam.notes());
        }

        int totalItems = 0;
        for (ValidatedGate gate : gates) {
            gateRepository.updatePhaseEvidence(
                    gate.phaseId(),
                    gate.repoUrl(),
                    gate.liveUrl(),
                    gate.writeupUrl(),
                    gate.gateCompleted()
            );
            gateRepository.replaceItemsForPhase(gate.phaseId(), gate.items());
            totalItems += gate.items().size();
        }

        return new RestoreSummary(
                logs.size(),
                exams.size(),
                gates.size(),
                totalItems,
                safetyBackup.getFileName().toString()
        );
    }

    private Path writeAutomaticPreRestoreBackup() {
        byte[] currentSnapshot = exportJson();
        String timestamp = BACKUP_TS_FORMAT.format(clock.instant());
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String filename = "pre-restore-" + timestamp + "-" + suffix + ".json";
        try {
            Files.createDirectories(backupDirectory);
            Path target = backupDirectory.resolve(filename);
            Files.write(target, currentSnapshot, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return target;
        } catch (IOException ex) {
            throw new IllegalStateException(
                    "Restore aborted because automatic pre-restore backup could not be saved.",
                    ex
            );
        }
    }

    private List<ValidatedLog> parseLogs(JsonNode logsNode) {
        List<ValidatedLog> result = new ArrayList<>(logsNode.size());
        Set<LocalDate> seenDates = new HashSet<>();
        for (int i = 0; i < logsNode.size(); i++) {
            String ctx = "logs[" + i + "]";
            JsonNode node = requireObject(logsNode.get(i), ctx);
            rejectUnknownFields(node, LOG_KEYS, ctx);

            LocalDate logDate = requireDate(node, "logDate", ctx);
            if (!seenDates.add(logDate)) {
                throw new IllegalArgumentException(ctx + ".logDate duplicates date " + logDate + ".");
            }
            BigDecimal hours = requireDecimal(node, "hoursStudied", BigDecimal.ZERO, MAX_LOG_HOURS, ctx);
            String shipped = requireText(node, "shipped", 600, true, ctx);
            String blockers = optionalText(node, "blockers", 600, ctx);
            String nextStep = requireText(node, "nextStep", 600, true, ctx);
            result.add(new ValidatedLog(logDate, hours, shipped, blockers, nextStep));
        }
        return result;
    }

    private List<ValidatedExam> parseExams(JsonNode examsNode) {
        List<ValidatedExam> result = new ArrayList<>(examsNode.size());
        for (int i = 0; i < examsNode.size(); i++) {
            String ctx = "exams[" + i + "]";
            JsonNode node = requireObject(examsNode.get(i), ctx);
            rejectUnknownFields(node, EXAM_KEYS, ctx);

            String subject = requireText(node, "subject", 120, true, ctx);
            String title = requireText(node, "title", 200, true, ctx);
            LocalDate examDate = requireDate(node, "examDate", ctx);
            String notes = optionalText(node, "notes", 500, ctx);
            result.add(new ValidatedExam(subject, title, examDate, notes));
        }
        return result;
    }

    private List<ValidatedGate> parseGates(JsonNode gatesNode, Map<Integer, Long> phaseIdByNumber) {
        List<ValidatedGate> result = new ArrayList<>(gatesNode.size());
        Set<Integer> seenPhases = new HashSet<>();
        for (int i = 0; i < gatesNode.size(); i++) {
            String ctx = "gates[" + i + "]";
            JsonNode node = requireObject(gatesNode.get(i), ctx);
            rejectUnknownFields(node, GATE_KEYS, ctx);

            int phaseNumber = requireExactInt(node, "phaseNumber", ctx);
            Long phaseId = phaseIdByNumber.get(phaseNumber);
            if (phaseId == null) {
                throw new IllegalArgumentException(ctx + ".phaseNumber does not match any phase: " + phaseNumber);
            }
            if (!seenPhases.add(phaseNumber)) {
                throw new IllegalArgumentException(ctx + ".phaseNumber duplicates phase " + phaseNumber + ".");
            }
            boolean gateCompleted = requireBoolean(node, "gateCompleted", ctx);
            String repoUrl = optionalSafeUrl(node, "repoUrl", ctx);
            String liveUrl = optionalSafeUrl(node, "liveUrl", ctx);
            String writeupUrl = optionalSafeUrl(node, "writeupUrl", ctx);

            JsonNode itemsNode = requireArray(node, "items", MAX_GATE_ITEMS, ctx);
            List<GateRepository.RestoredGateItem> items = new ArrayList<>(itemsNode.size());
            for (int j = 0; j < itemsNode.size(); j++) {
                String itemCtx = ctx + ".items[" + j + "]";
                JsonNode itemNode = requireObject(itemsNode.get(j), itemCtx);
                rejectUnknownFields(itemNode, GATE_ITEM_KEYS, itemCtx);
                String label = requireText(itemNode, "label", 300, true, itemCtx);
                boolean completed = requireBoolean(itemNode, "completed", itemCtx);
                items.add(new GateRepository.RestoredGateItem(label, completed));
            }
            result.add(new ValidatedGate(phaseId, gateCompleted, repoUrl, liveUrl, writeupUrl, items));
        }
        return result;
    }

    private String optionalSafeUrl(JsonNode parent, String field, String ctx) {
        if (!parent.has(field) || parent.get(field).isNull()) {
            return null;
        }
        String raw = requireText(parent, field, 500, false, ctx);
        return urlPolicyValidator.validateOptionalHttpUrl(raw);
    }

    private static void rejectUnknownFields(JsonNode obj, Set<String> allowed, String ctx) {
        Iterator<String> fieldNames = obj.fieldNames();
        while (fieldNames.hasNext()) {
            String field = fieldNames.next();
            if (!allowed.contains(field)) {
                throw new IllegalArgumentException("Unexpected field '" + field + "' in " + ctx + ".");
            }
        }
    }

    private static JsonNode requireObject(JsonNode node, String ctx) {
        if (node == null || !node.isObject()) {
            throw new IllegalArgumentException(ctx + " must be a JSON object.");
        }
        return node;
    }

    private static JsonNode requireArray(JsonNode parent, String field, int maxSize, String ctx) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isArray()) {
            throw new IllegalArgumentException(ctx + "." + field + " must be a JSON array.");
        }
        if (node.size() > maxSize) {
            throw new IllegalArgumentException(ctx + "." + field + " exceeds maximum count of " + maxSize + ".");
        }
        return node;
    }

    private static int requireExactInt(JsonNode parent, String field, String ctx) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isIntegralNumber() || !node.canConvertToInt()) {
            throw new IllegalArgumentException(ctx + "." + field + " must be an integer.");
        }
        return node.intValue();
    }

    private static BigDecimal requireDecimal(
            JsonNode parent,
            String field,
            BigDecimal min,
            BigDecimal max,
            String ctx
    ) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isNumber()) {
            throw new IllegalArgumentException(ctx + "." + field + " must be a number.");
        }
        BigDecimal value = node.decimalValue();
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new IllegalArgumentException(ctx + "." + field + " must be between " + min + " and " + max + ".");
        }
        return value;
    }

    private static boolean requireBoolean(JsonNode parent, String field, String ctx) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isBoolean()) {
            throw new IllegalArgumentException(ctx + "." + field + " must be a boolean.");
        }
        return node.booleanValue();
    }

    private static LocalDate requireDate(JsonNode parent, String field, String ctx) {
        String text = requireText(parent, field, 16, true, ctx);
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException(ctx + "." + field + " must be an ISO date (YYYY-MM-DD).");
        }
    }

    private static String requireText(JsonNode parent, String field, int maxLen, boolean nonBlank, String ctx) {
        JsonNode node = parent.get(field);
        if (node == null || !node.isTextual()) {
            throw new IllegalArgumentException(ctx + "." + field + " must be a string.");
        }
        String value = node.textValue().trim();
        if (nonBlank && value.isEmpty()) {
            throw new IllegalArgumentException(ctx + "." + field + " must not be blank.");
        }
        if (value.length() > maxLen) {
            throw new IllegalArgumentException(ctx + "." + field + " exceeds max length of " + maxLen + ".");
        }
        return value;
    }

    private static String optionalText(JsonNode parent, String field, int maxLen, String ctx) {
        if (!parent.has(field) || parent.get(field).isNull()) {
            return "";
        }
        return requireText(parent, field, maxLen, false, ctx);
    }

    private record ValidatedLog(
            LocalDate logDate,
            BigDecimal hoursStudied,
            String shipped,
            String blockers,
            String nextStep
    ) {
    }

    private record ValidatedExam(String subject, String title, LocalDate examDate, String notes) {
    }

    private record ValidatedGate(
            long phaseId,
            boolean gateCompleted,
            String repoUrl,
            String liveUrl,
            String writeupUrl,
            List<GateRepository.RestoredGateItem> items
    ) {
    }

    public record LogBackup(
            String logDate,
            BigDecimal hoursStudied,
            String shipped,
            String blockers,
            String nextStep
    ) {
    }

    public record ExamBackup(String subject, String title, String examDate, String notes) {
    }

    public record GateItemBackup(String label, boolean completed) {
    }

    public record GateBackup(
            int phaseNumber,
            boolean gateCompleted,
            String repoUrl,
            String liveUrl,
            String writeupUrl,
            List<GateItemBackup> items
    ) {
    }

    public record BackupPayload(
            int schemaVersion,
            String exportedAt,
            List<LogBackup> logs,
            List<ExamBackup> exams,
            List<GateBackup> gates
    ) {
    }

    public record RestoreSummary(
            int logsRestored,
            int examsRestored,
            int gatesRestored,
            int gateItemsRestored,
            String safetyBackupFilename
    ) {
    }
}
