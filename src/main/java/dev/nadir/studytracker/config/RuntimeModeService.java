package dev.nadir.studytracker.config;

import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.stereotype.Service;

@Service
public class RuntimeModeService {

    private final AtomicBoolean liveMode;
    private final String databaseEngine;

    public RuntimeModeService(AppProperties properties) {
        this.liveMode = new AtomicBoolean(properties.mode().liveDefault());
        this.databaseEngine = properties.mode().databaseEngine();
    }

    public boolean isLiveMode() {
        return liveMode.get();
    }

    public boolean toggleMode() {
        while (true) {
            boolean current = liveMode.get();
            boolean next = !current;
            if (liveMode.compareAndSet(current, next)) {
                return next;
            }
        }
    }

    public void setLiveMode(boolean enabled) {
        liveMode.set(enabled);
    }

    public String getModeBadgeLabel() {
        if (liveMode.get()) {
            return "Live Mode";
        }
        return "Demo Mode";
    }

    public String getDatabaseEngine() {
        return databaseEngine;
    }
}
