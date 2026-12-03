package com.covoiturage.service;

import com.covoiturage.dto.request.InscriptionConducteurRequestDto;
import com.covoiturage.dto.request.InscriptionPassagerRequestDto;
import com.covoiturage.dto.response.InscriptionResponseDto;

public interface AuthService {

    InscriptionResponseDto registerConducteur(InscriptionConducteurRequestDto dto);

    InscriptionResponseDto registerPassager(InscriptionPassagerRequestDto dto);
}
