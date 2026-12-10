package com.covoiturage.service;

import com.covoiturage.dto.request.InscriptionConducteurRequestDto;
import com.covoiturage.dto.request.InscriptionPassagerRequestDto;
import com.covoiturage.dto.request.LoginRequestDto;
import com.covoiturage.dto.request.RefreshTokenRequestDto;
import com.covoiturage.dto.response.InscriptionResponseDto;
import com.covoiturage.dto.response.LoginResponseDto;

public interface AuthService {

    InscriptionResponseDto registerConducteur(InscriptionConducteurRequestDto dto);

    InscriptionResponseDto registerPassager(InscriptionPassagerRequestDto dto);

    LoginResponseDto login(LoginRequestDto dto);

    LoginResponseDto refresh(RefreshTokenRequestDto dto);

    void logout(RefreshTokenRequestDto dto);
}
