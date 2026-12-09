package com.covoiturage.controller;

import com.covoiturage.dto.request.VehiculeRequestDto;
import com.covoiturage.dto.response.VehiculeResponseDto;
import com.covoiturage.service.VehiculeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vehicules")
@RequiredArgsConstructor
public class VehiculeController {

    private final VehiculeService vehiculeService;

    @PreAuthorize("hasRole('CONDUCTEUR')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehiculeResponseDto create(@Valid @RequestBody VehiculeRequestDto dto) {
        return vehiculeService.creat(dto);
    }

    @PreAuthorize("hasRole('CONDUCTEUR')")
    @GetMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public VehiculeResponseDto findById(@PathVariable Long id) {
        return vehiculeService.findById(id);
    }

    @PreAuthorize("hasRole('CONDUCTEUR')")
    @ResponseStatus(HttpStatus.OK)
    @GetMapping
    public List<VehiculeResponseDto> findALl() {
        return vehiculeService.findALl();
    }

    @PreAuthorize("hasRole('CONDUCTEUR')")
    @PutMapping("/{id}")
    @ResponseStatus(HttpStatus.OK)
    public VehiculeResponseDto update(
            @PathVariable Long id,
            @Valid @RequestBody VehiculeRequestDto dto) {
        return vehiculeService.update(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        vehiculeService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/conducteur/{conducteurId}")
    public ResponseEntity<List<VehiculeResponseDto>> findByConducteurId(@PathVariable Long conducteurId) {
        return ResponseEntity.ok(vehiculeService.findByConducteurId(conducteurId));
    }
}
