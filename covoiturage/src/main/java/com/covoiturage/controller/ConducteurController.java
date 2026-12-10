package com.covoiturage.controller;

import com.covoiturage.dto.request.ConducteurRequestDto;
import com.covoiturage.dto.response.ConducteurResponseDto;
import com.covoiturage.service.ConducteurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/conducteurs")
@RequiredArgsConstructor
public class ConducteurController {

    private final ConducteurService conducteurService;

    @PreAuthorize("hasRole('CONDUCTEUR')")
    @GetMapping("/{id}")
    public ResponseEntity<ConducteurResponseDto> findById(@PathVariable Long id) {
        return ResponseEntity.ok(conducteurService.findById(id));
    }

    @PreAuthorize("hasAnyRole('CONDUCTEUR', 'PASSAGER')")
    @GetMapping
    public ResponseEntity<List<ConducteurResponseDto>> findALl() {
        return ResponseEntity.ok(conducteurService.findAll());
    }

    @PreAuthorize("hasRole('CONDUCTEUR')")
    @PutMapping("/{id}")
    public ResponseEntity<ConducteurResponseDto> update(
            @PathVariable Long id,
            @Valid @RequestBody ConducteurRequestDto dto) {
        return ResponseEntity.ok(conducteurService.update(id, dto));
    }

    @PreAuthorize("hasRole('CONDUCTEUR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        conducteurService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('CONDUCTEUR', 'PASSAGER')")
    @GetMapping("/search")
    public ResponseEntity<List<ConducteurResponseDto>> searchByEmailAndNom(@RequestParam String keyword) {
        return ResponseEntity.ok(conducteurService.searchByEmailAndNom(keyword));
    }
}