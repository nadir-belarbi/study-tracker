package dev.nadir.studytracker.support;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.testcontainers.DockerClientFactory;

public class DockerAvailableCondition implements ExecutionCondition {

    private static final Logger LOG = LoggerFactory.getLogger(DockerAvailableCondition.class);

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        boolean requireDocker = Boolean.parseBoolean(System.getProperty("requireDocker", "false"));
        boolean available = isDockerDaemonReachable();
        if (available) {
            return ConditionEvaluationResult.enabled("Docker daemon detected; executing PostgreSQL 16 container test.");
        }
        if (requireDocker) {
            throw new IllegalStateException(
                    "requireDocker=true is set, but no Docker daemon is reachable for PostgreSQL 16 Testcontainers."
            );
        }
        String message = "PostgreSQL 16 Testcontainers suite skipped locally: Docker is not installed on this host. "
                + "This suite runs in GitHub Actions CI with -DrequireDocker=true.";
        LOG.warn(message);
        return ConditionEvaluationResult.disabled(message);
    }

    private static boolean isDockerDaemonReachable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Throwable ex) {
            return false;
        }
    }
}
