package dev.nadir.studytracker.web;

import dev.nadir.studytracker.service.GateService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class GateController {

    private final GateService gateService;

    public GateController(GateService gateService) {
        this.gateService = gateService;
    }

    @GetMapping("/gates")
    public String showGates(Model model) {
        model.addAttribute("sections", gateService.loadGateSections());
        return "gates";
    }

    @PostMapping("/gates/items/{itemId}/toggle")
    public String toggleItem(
            @PathVariable long itemId,
            RedirectAttributes redirectAttributes
    ) {
        gateService.toggleChecklistItem(itemId);
        redirectAttributes.addFlashAttribute("toastMessage", "Updated gate checklist item.");
        return "redirect:/gates";
    }

    @PostMapping("/gates/phases/{phaseId}/items")
    public String addItem(
            @PathVariable long phaseId,
            @Valid @ModelAttribute NewGateItemForm form,
            RedirectAttributes redirectAttributes
    ) {
        gateService.addChecklistItem(phaseId, form.label());
        redirectAttributes.addFlashAttribute("toastMessage", "Added gate checklist criterion.");
        return "redirect:/gates#gate-phase-" + phaseId;
    }

    @PostMapping("/gates/items/{itemId}/delete")
    public String deleteItem(
            @PathVariable long itemId,
            RedirectAttributes redirectAttributes
    ) {
        gateService.deleteChecklistItem(itemId);
        redirectAttributes.addFlashAttribute("toastMessage", "Removed gate checklist item.");
        return "redirect:/gates";
    }

    @PostMapping("/gates/phases/{phaseId}/evidence")
    public String saveEvidence(
            @PathVariable long phaseId,
            @Valid @ModelAttribute EvidenceForm form,
            RedirectAttributes redirectAttributes
    ) {
        gateService.saveEvidenceAndSignOff(
                phaseId,
                form.repoUrl(),
                form.liveUrl(),
                form.writeupUrl(),
                Boolean.TRUE.equals(form.gateCompleted())
        );
        redirectAttributes.addFlashAttribute("toastMessage", "Saved phase gate evidence links.");
        return "redirect:/gates#gate-phase-" + phaseId;
    }

    public record NewGateItemForm(@NotBlank @Size(max = 300) String label) {
    }

    public record EvidenceForm(
            @Size(max = 500) String repoUrl,
            @Size(max = 500) String liveUrl,
            @Size(max = 500) String writeupUrl,
            Boolean gateCompleted
    ) {
    }
}
