package dev.nadir.studytracker.web;

import dev.nadir.studytracker.config.RuntimeModeService;
import dev.nadir.studytracker.security.SingleUserCredentialsProvider;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class GlobalModelAdvice {

    private static final int MAX_COLLECTION_AUTO_GROW = 32;

    private final RuntimeModeService runtimeModeService;
    private final SingleUserCredentialsProvider credentialsProvider;

    public GlobalModelAdvice(
            RuntimeModeService runtimeModeService,
            SingleUserCredentialsProvider credentialsProvider
    ) {
        this.runtimeModeService = runtimeModeService;
        this.credentialsProvider = credentialsProvider;
    }

    @InitBinder
    public void configureDataBinder(WebDataBinder binder) {
        binder.setAutoGrowCollectionLimit(MAX_COLLECTION_AUTO_GROW);
    }

    @ModelAttribute("liveMode")
    public boolean liveMode() {
        return runtimeModeService.isLiveMode();
    }

    @ModelAttribute("modeBadgeLabel")
    public String modeBadgeLabel() {
        return runtimeModeService.getModeBadgeLabel();
    }

    @ModelAttribute("databaseEngine")
    public String databaseEngine() {
        return runtimeModeService.getDatabaseEngine();
    }

    @ModelAttribute("zeroKeyDemoAuth")
    public boolean zeroKeyDemoAuth() {
        return credentialsProvider.isZeroKeyDemoAuth();
    }

    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI();
    }
}
