package com.covoiturage.controller;

import com.covoiturage.dto.request.InscriptionConducteurRequestDto;
import com.covoiturage.dto.request.InscriptionPassagerRequestDto;
import com.covoiturage.dto.request.LoginRequestDto;
import com.covoiturage.dto.request.RefreshTokenRequestDto;
import com.covoiturage.dto.response.InscriptionResponseDto;
import com.covoiturage.dto.response.LoginResponseDto;
import com.covoiturage.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register/conducteur")
    public ResponseEntity<InscriptionResponseDto> registerConducteur(
            @Valid @RequestBody InscriptionConducteurRequestDto dto) {
        InscriptionResponseDto response = authService.registerConducteur(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/register/passager")
    public ResponseEntity<InscriptionResponseDto> registerPassager(
            @Valid @RequestBody InscriptionPassagerRequestDto dto) {
        InscriptionResponseDto response = authService.registerPassager(dto);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(
            @Valid @RequestBody LoginRequestDto dto) {
        return ResponseEntity.ok(authService.login(dto));
    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponseDto> refresh(
            @Valid @RequestBody RefreshTokenRequestDto dto) {
        return ResponseEntity.ok(authService.refresh(dto));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshTokenRequestDto dto) {
        authService.logout(dto);
        return ResponseEntity.noContent().build();
    }
}
