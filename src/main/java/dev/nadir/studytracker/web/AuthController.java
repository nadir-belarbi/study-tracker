package dev.nadir.studytracker.web;

import dev.nadir.studytracker.config.RuntimeModeService;
import dev.nadir.studytracker.security.SingleUserCredentialsProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AuthController {

    private final SingleUserCredentialsProvider credentialsProvider;
    private final RuntimeModeService runtimeModeService;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public AuthController(
            SingleUserCredentialsProvider credentialsProvider,
            RuntimeModeService runtimeModeService
    ) {
        this.credentialsProvider = credentialsProvider;
        this.runtimeModeService = runtimeModeService;
    }

    @GetMapping("/login")
    public String loginPage(Authentication authentication, Model model) {
        if (authentication != null && authentication.isAuthenticated()) {
            return "redirect:/plan";
        }
        model.addAttribute("defaultUsername", credentialsProvider.getUsername());
        model.addAttribute("zeroKeyDemoAuth", credentialsProvider.isZeroKeyDemoAuth());
        return "login";
    }

    @PostMapping("/auth/demo-login")
    public String demoLogin(HttpServletRequest request, HttpServletResponse response) {
        if (!credentialsProvider.isZeroKeyDemoAuth()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Demo sign-in is disabled when explicit credentials are configured."
            );
        }
        UserDetails principal = credentialsProvider.buildPrincipal();
        UsernamePasswordAuthenticationToken authentication =
                UsernamePasswordAuthenticationToken.authenticated(
                        principal,
                        null,
                        principal.getAuthorities()
                );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        if (request.getSession(false) != null) {
            request.changeSessionId();
        } else {
            request.getSession(true);
        }
        securityContextRepository.saveContext(context, request, response);
        return "redirect:/plan";
    }

    @PostMapping("/mode/toggle")
    public String toggleMode(
            @RequestParam(name = "returnTo", defaultValue = "/plan") String returnTo,
            RedirectAttributes redirectAttributes
    ) {
        boolean liveNow = runtimeModeService.toggleMode();
        redirectAttributes.addFlashAttribute(
                "toastMessage",
                liveNow
                        ? "Switched to Live Mode (live GitHub API & configured runtime)."
                        : "Switched to Demo Mode (offline-safe sandbox preview)."
        );
        return "redirect:" + sanitizeLocalPath(returnTo);
    }

    static String sanitizeLocalPath(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return "/plan";
        }
        String trimmed = candidate.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch <= 0x20 || ch >= 0x7F || ch == '\\') {
                return "/plan";
            }
        }
        if (!trimmed.startsWith("/") || trimmed.startsWith("//")) {
            return "/plan";
        }
        try {
            java.net.URI uri = new java.net.URI(trimmed);
            String path = uri.getPath();
            if (uri.getScheme() != null
                    || uri.getHost() != null
                    || uri.getRawAuthority() != null
                    || path == null
                    || !path.startsWith("/")
                    || path.startsWith("//")) {
                return "/plan";
            }
            return trimmed;
        } catch (java.net.URISyntaxException ex) {
            return "/plan";
        }
    }
}
