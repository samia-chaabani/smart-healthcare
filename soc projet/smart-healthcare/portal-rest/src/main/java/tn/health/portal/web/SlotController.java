package tn.health.portal.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.health.portal.model.Slot;
import tn.health.portal.repo.SlotRepository;

import java.util.List;

@RestController
@RequestMapping(value = "/slots", produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@RequiredArgsConstructor
@Tag(name = "Créneaux")
public class SlotController {

    private final SlotRepository slots;

    @GetMapping
    @Operation(summary = "Créneaux disponibles (filtrables par médecin ou spécialité)")
    public List<Slot> available(@RequestParam(required = false) String medecinId,
                                @RequestParam(required = false) String specialite) {
        return slots.findByBookedFalseOrderByStartTime().stream()
                .filter(s -> medecinId == null || s.getMedecinId().equals(medecinId))
                .filter(s -> specialite == null || s.getSpecialite().equalsIgnoreCase(specialite))
                .toList();
    }
}
