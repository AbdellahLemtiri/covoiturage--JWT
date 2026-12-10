package com.covoiturage.security;

import com.covoiturage.entity.RefreshToken;
import com.covoiturage.entity.Utilisateur;
import com.covoiturage.exception.UnauthorizedException;
import com.covoiturage.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
@Transactional
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${jwt.refresh-token-expiration-ms}")
    private long refreshTokenExpirationMs;

    public record RotationResult(Utilisateur utilisateur, String newRawRefreshToken) {}

    public String createRefreshToken(Utilisateur utilisateur) {
        byte[] randomBytes = new byte[48];
        secureRandom.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        RefreshToken entity = RefreshToken.builder()
                .token(hashToken(rawToken))
                .expiryDate(Instant.now().plusMillis(refreshTokenExpirationMs))
                .revoked(false)
                .utilisateur(utilisateur)
                .build();

        refreshTokenRepository.save(entity);
        return rawToken;
    }

    public RotationResult rotateRefreshToken(String rawToken) {
        RefreshToken existing = refreshTokenRepository.findByToken(hashToken(rawToken))
                .orElseThrow(() -> new UnauthorizedException("Refresh token invalide."));

        if (existing.isRevoked()) {
            throw new UnauthorizedException("Refresh token révoqué.");
        }

        if (existing.getExpiryDate().isBefore(Instant.now())) {
            existing.setRevoked(true);
            refreshTokenRepository.save(existing);
            throw new UnauthorizedException("Refresh token expiré.");
        }

        existing.setRevoked(true);
        refreshTokenRepository.save(existing);

        Utilisateur utilisateur = existing.getUtilisateur();
        String newRawToken = createRefreshToken(utilisateur);
        return new RotationResult(utilisateur, newRawToken);
    }

    public void revokeRefreshToken(String rawToken) {
        RefreshToken existing = refreshTokenRepository.findByToken(hashToken(rawToken))
                .orElseThrow(() -> new UnauthorizedException("Refresh token invalide."));
        existing.setRevoked(true);
        refreshTokenRepository.save(existing);
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Algorithme SHA-256 indisponible", e);
        }
    }
}
