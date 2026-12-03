package com.covoiturage.dto.response;

import com.covoiturage.enums.Role;

public record InscriptionResponseDto(
        Long id,
        String email,
        Role role,
        Long profilId,
        String nom,
        String prenom
) {}
