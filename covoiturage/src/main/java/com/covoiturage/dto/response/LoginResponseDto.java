package com.covoiturage.dto.response;

import com.covoiturage.enums.Role;

public record LoginResponseDto(
        String accessToken,
        String refreshToken,
        String tokenType,
        String email,
        Role role
) {}
