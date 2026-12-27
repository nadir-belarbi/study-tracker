package dev.nadir.studytracker.web;

import dev.nadir.studytracker.domain.ResourceStatus;
import dev.nadir.studytracker.service.ResourceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ResourceController {

    private final ResourceService resourceService;

    public ResourceController(ResourceService resourceService) {
        this.resourceService = resourceService;
    }

    @GetMapping("/resources")
    public String showResources(
            @RequestParam(name = "phaseId", required = false) Long phaseId,
            @RequestParam(name = "status", required = false) ResourceStatus status,
            Model model
    ) {
        model.addAttribute("board", resourceService.loadBoard(phaseId, status));
        model.addAttribute("statuses", ResourceStatus.values());
        return "resources";
    }

    @PostMapping("/resources")
    public String addResource(
            @Valid @ModelAttribute CreateResourceForm form,
            RedirectAttributes redirectAttributes
    ) {
        resourceService.addResource(
                form.phaseId(),
                form.title(),
                form.url(),
                form.category(),
                form.status(),
                form.hoursSpent(),
                form.notes()
        );
        redirectAttributes.addFlashAttribute("toastMessage", "Added resource to tracker.");
        return "redirect:/resources";
    }

    @PostMapping("/resources/{id}")
    public String updateResource(
            @PathVariable long id,
            @Valid @ModelAttribute UpdateResourceForm form,
            RedirectAttributes redirectAttributes
    ) {
        resourceService.updateResource(
                id,
                form.title(),
                form.url(),
                form.category(),
                form.status(),
                form.hoursSpent(),
                form.notes()
        );
        redirectAttributes.addFlashAttribute("toastMessage", "Updated resource status, hours, and notes.");
        return "redirect:/resources";
    }

    @PostMapping("/resources/{id}/delete")
    public String deleteResource(
            @PathVariable long id,
            RedirectAttributes redirectAttributes
    ) {
        resourceService.deleteResource(id);
        redirectAttributes.addFlashAttribute("toastMessage", "Deleted resource.");
        return "redirect:/resources";
    }

    public record CreateResourceForm(
            @NotNull Long phaseId,
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 500) String url,
            @NotBlank @Size(max = 80) String category,
            @NotNull ResourceStatus status,
            @NotNull @DecimalMin("0.0") @DecimalMax("2000.0") BigDecimal hoursSpent,
            @Size(max = 2000) String notes
    ) {
    }

    public record UpdateResourceForm(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 500) String url,
            @NotBlank @Size(max = 80) String category,
            @NotNull ResourceStatus status,
            @NotNull @DecimalMin("0.0") @DecimalMax("2000.0") BigDecimal hoursSpent,
            @Size(max = 2000) String notes
    ) {
    }
}
