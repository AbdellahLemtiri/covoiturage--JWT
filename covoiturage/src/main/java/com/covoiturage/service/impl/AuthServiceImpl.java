package com.covoiturage.service.impl;

import com.covoiturage.dto.request.InscriptionConducteurRequestDto;
import com.covoiturage.dto.request.InscriptionPassagerRequestDto;
import com.covoiturage.dto.request.LoginRequestDto;
import com.covoiturage.dto.request.RefreshTokenRequestDto;
import com.covoiturage.dto.response.InscriptionResponseDto;
import com.covoiturage.dto.response.LoginResponseDto;
import com.covoiturage.entity.Conducteur;
import com.covoiturage.entity.Passager;
import com.covoiturage.entity.Utilisateur;
import com.covoiturage.enums.Role;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.exception.UnauthorizedException;
import com.covoiturage.repository.ConducteurRepository;
import com.covoiturage.repository.PassagerRepository;
import com.covoiturage.repository.UtilisateurRepository;
import com.covoiturage.security.JwtService;
import com.covoiturage.security.RefreshTokenService;
import com.covoiturage.service.AuthService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthServiceImpl implements AuthService {

    private final UtilisateurRepository utilisateurRepository;
    private final ConducteurRepository conducteurRepository;
    private final PassagerRepository passagerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;

    @Override
    public InscriptionResponseDto registerConducteur(InscriptionConducteurRequestDto dto) {
        if (utilisateurRepository.existsByEmail(dto.email())
                || conducteurRepository.existsByEmailIgnoreCase(dto.email())) {
            throw new BusinessRuleException("Un compte avec cet email existe déjà.");
        }

        if (conducteurRepository.existsByNumeroPermisIgnoreCase(dto.numeroPermis())) {
            throw new BusinessRuleException("Ce numéro de permis est déjà utilisé.");
        }

        Conducteur conducteur = Conducteur.builder()
                .nom(dto.nom())
                .prenom(dto.prenom())
                .email(dto.email())
                .telephone(dto.telephone())
                .numeroPermis(dto.numeroPermis())
                .build();
        Conducteur savedConducteur = conducteurRepository.save(conducteur);

        Utilisateur utilisateur = Utilisateur.builder()
                .email(dto.email())
                .motDePasse(passwordEncoder.encode(dto.motDePasse()))
                .role(Role.CONDUCTEUR)
                .conducteur(savedConducteur)
                .build();
        Utilisateur savedUtilisateur = utilisateurRepository.save(utilisateur);

        return new InscriptionResponseDto(
                savedUtilisateur.getId(),
                savedUtilisateur.getEmail(),
                savedUtilisateur.getRole(),
                savedConducteur.getId(),
                savedConducteur.getNom(),
                savedConducteur.getPrenom()
        );
    }

    @Override
    public InscriptionResponseDto registerPassager(InscriptionPassagerRequestDto dto) {
        if (utilisateurRepository.existsByEmail(dto.email())
                || passagerRepository.existsByEmailIgnoreCase(dto.email())) {
            throw new BusinessRuleException("Un compte avec cet email existe déjà.");
        }

        Passager passager = Passager.builder()
                .nom(dto.nom())
                .prenom(dto.prenom())
                .email(dto.email())
                .telephone(dto.telephone())
                .build();
        Passager savedPassager = passagerRepository.save(passager);

        Utilisateur utilisateur = Utilisateur.builder()
                .email(dto.email())
                .motDePasse(passwordEncoder.encode(dto.motDePasse()))
                .role(Role.PASSAGER)
                .passager(savedPassager)
                .build();
        Utilisateur savedUtilisateur = utilisateurRepository.save(utilisateur);

        return new InscriptionResponseDto(
                savedUtilisateur.getId(),
                savedUtilisateur.getEmail(),
                savedUtilisateur.getRole(),
                savedPassager.getId(),
                savedPassager.getNom(),
                savedPassager.getPrenom()
        );
    }

    @Override
    public LoginResponseDto login(LoginRequestDto dto) {
        Utilisateur utilisateur = utilisateurRepository.findByEmail(dto.getEmail())
                .orElseThrow(() -> {
                    log.warn("Échec login (401) : email inconnu ({})", dto.getEmail());
                    return new UnauthorizedException("Email ou mot de passe incorrect.");
                });

        if (!passwordEncoder.matches(dto.getPassword(), utilisateur.getMotDePasse())) {
            log.warn("Échec login (401) : mot de passe incorrect pour {}", dto.getEmail());
            throw new UnauthorizedException("Email ou mot de passe incorrect.");
        }

        String accessToken = jwtService.generateAccessToken(utilisateur);
        String refreshToken = refreshTokenService.createRefreshToken(utilisateur);
        log.info("Login réussi pour {} (role={})", utilisateur.getEmail(), utilisateur.getRole());

        return new LoginResponseDto(
                accessToken,
                refreshToken,
                "Bearer",
                utilisateur.getEmail(),
                utilisateur.getRole()
        );
    }

    @Override
    public LoginResponseDto refresh(RefreshTokenRequestDto dto) {
        RefreshTokenService.RotationResult rotation = refreshTokenService.rotateRefreshToken(dto.refreshToken());
        Utilisateur utilisateur = rotation.utilisateur();
        String newAccessToken = jwtService.generateAccessToken(utilisateur);
        log.info("Refresh token renouvelé avec rotation pour {} (role={})", utilisateur.getEmail(), utilisateur.getRole());

        return new LoginResponseDto(
                newAccessToken,
                rotation.newRawRefreshToken(),
                "Bearer",
                utilisateur.getEmail(),
                utilisateur.getRole()
        );
    }

    @Override
    public void logout(RefreshTokenRequestDto dto) {
        refreshTokenService.revokeRefreshToken(dto.refreshToken());
        log.info("Logout effectué : refresh token révoqué");
    }
}
