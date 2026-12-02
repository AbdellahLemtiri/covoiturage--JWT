package com.covoiturage.entity;

import com.covoiturage.enums.Role;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "utilisateurs")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(name = "mot_de_passe", nullable = false, length = 255)
    private String motDePasse;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private Role role;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conducteur_id", unique = true)
    private Conducteur conducteur;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "passager_id", unique = true)
    private Passager passager;
}
