package com.covoiturage.service;

import com.covoiturage.dto.request.InscriptionConducteurRequestDto;
import com.covoiturage.dto.request.InscriptionPassagerRequestDto;
import com.covoiturage.dto.response.InscriptionResponseDto;
import com.covoiturage.entity.Conducteur;
import com.covoiturage.entity.Passager;
import com.covoiturage.entity.Utilisateur;
import com.covoiturage.enums.Role;
import com.covoiturage.exception.BusinessRuleException;
import com.covoiturage.repository.ConducteurRepository;
import com.covoiturage.repository.PassagerRepository;
import com.covoiturage.repository.UtilisateurRepository;
import com.covoiturage.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock
    private UtilisateurRepository utilisateurRepository;
    @Mock
    private ConducteurRepository conducteurRepository;
    @Mock
    private PassagerRepository passagerRepository;
    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthServiceImpl authService;

    @Test
    @DisplayName("Inscription conducteur valide : mot de passe haché et rôle CONDUCTEUR attribué")
    void registerConducteur_valide_hacheMotDePasseEtAttribueRole() {
        InscriptionConducteurRequestDto dto = new InscriptionConducteurRequestDto(
                "Alami", "Youssef", "youssef@mail.com", "secret1234", "0612345678", "PERM-123"
        );

        when(utilisateurRepository.existsByEmail("youssef@mail.com")).thenReturn(false);
        when(conducteurRepository.existsByEmailIgnoreCase("youssef@mail.com")).thenReturn(false);
        when(conducteurRepository.existsByNumeroPermisIgnoreCase("PERM-123")).thenReturn(false);
        when(passwordEncoder.encode("secret1234")).thenReturn("$2a$10$hashedPassword");

        Conducteur savedConducteur = Conducteur.builder()
                .id(10L).nom("Alami").prenom("Youssef").email("youssef@mail.com")
                .telephone("0612345678").numeroPermis("PERM-123").build();
        when(conducteurRepository.save(any(Conducteur.class))).thenReturn(savedConducteur);

        Utilisateur savedUtilisateur = Utilisateur.builder()
                .id(1L).email("youssef@mail.com").motDePasse("$2a$10$hashedPassword")
                .role(Role.CONDUCTEUR).conducteur(savedConducteur).build();
        when(utilisateurRepository.save(any(Utilisateur.class))).thenReturn(savedUtilisateur);

        InscriptionResponseDto response = authService.registerConducteur(dto);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.email()).isEqualTo("youssef@mail.com");
        assertThat(response.role()).isEqualTo(Role.CONDUCTEUR);
        assertThat(response.profilId()).isEqualTo(10L);

        verify(passwordEncoder).encode("secret1234");
        verify(utilisateurRepository).save(argThat(u ->
                "$2a$10$hashedPassword".equals(u.getMotDePasse()) && u.getRole() == Role.CONDUCTEUR
        ));
    }

    @Test
    @DisplayName("Inscription conducteur avec email déjà utilisé : lève BusinessRuleException (409)")
    void registerConducteur_emailDejaUtilise_leveException() {
        InscriptionConducteurRequestDto dto = new InscriptionConducteurRequestDto(
                "Alami", "Youssef", "youssef@mail.com", "secret1234", "0612345678", "PERM-123"
        );
        when(utilisateurRepository.existsByEmail("youssef@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerConducteur(dto))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("email");

        verify(conducteurRepository, never()).save(any());
        verify(utilisateurRepository, never()).save(any());
    }

    @Test
    @DisplayName("Inscription passager valide : mot de passe haché et rôle PASSAGER attribué")
    void registerPassager_valide_hacheMotDePasseEtAttribueRole() {
        InscriptionPassagerRequestDto dto = new InscriptionPassagerRequestDto(
                "Bennani", "Salma", "salma@mail.com", "pass12345", "0698765432"
        );

        when(utilisateurRepository.existsByEmail("salma@mail.com")).thenReturn(false);
        when(passagerRepository.existsByEmailIgnoreCase("salma@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("pass12345")).thenReturn("$2a$10$hashedPassager");

        Passager savedPassager = Passager.builder()
                .id(20L).nom("Bennani").prenom("Salma").email("salma@mail.com")
                .telephone("0698765432").build();
        when(passagerRepository.save(any(Passager.class))).thenReturn(savedPassager);

        Utilisateur savedUtilisateur = Utilisateur.builder()
                .id(2L).email("salma@mail.com").motDePasse("$2a$10$hashedPassager")
                .role(Role.PASSAGER).passager(savedPassager).build();
        when(utilisateurRepository.save(any(Utilisateur.class))).thenReturn(savedUtilisateur);

        InscriptionResponseDto response = authService.registerPassager(dto);

        assertThat(response.id()).isEqualTo(2L);
        assertThat(response.email()).isEqualTo("salma@mail.com");
        assertThat(response.role()).isEqualTo(Role.PASSAGER);
        assertThat(response.profilId()).isEqualTo(20L);

        verify(passwordEncoder).encode("pass12345");
        verify(utilisateurRepository).save(argThat(u ->
                "$2a$10$hashedPassager".equals(u.getMotDePasse()) && u.getRole() == Role.PASSAGER
        ));
    }

    @Test
    @DisplayName("Inscription passager avec email déjà utilisé : lève BusinessRuleException (409)")
    void registerPassager_emailDejaUtilise_leveException() {
        InscriptionPassagerRequestDto dto = new InscriptionPassagerRequestDto(
                "Bennani", "Salma", "salma@mail.com", "pass12345", "0698765432"
        );
        when(utilisateurRepository.existsByEmail("salma@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registerPassager(dto))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("email");

        verify(passagerRepository, never()).save(any());
        verify(utilisateurRepository, never()).save(any());
    }
}
