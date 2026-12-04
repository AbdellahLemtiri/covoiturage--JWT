package com.covoiturage.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session ->
                        session.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/v3/api-docs/**"
                        ).permitAll()
                        // Fonctionnalités réservées au CONDUCTEUR
                        .requestMatchers("/api/vehicules/**").hasRole("CONDUCTEUR")
                        .requestMatchers(HttpMethod.POST, "/api/trajets").hasRole("CONDUCTEUR")
                        .requestMatchers(HttpMethod.GET, "/api/trajets/*/reservations").hasRole("CONDUCTEUR")
                        .requestMatchers(HttpMethod.PATCH, "/api/trajets/*/terminer", "/api/trajets/*/annuler").hasRole("CONDUCTEUR")
                        .requestMatchers(HttpMethod.PUT, "/api/conducteurs/**").hasRole("CONDUCTEUR")
                        .requestMatchers(HttpMethod.DELETE, "/api/conducteurs/**").hasRole("CONDUCTEUR")
                        // Fonctionnalités réservées au PASSAGER
                        .requestMatchers("/api/reservations/**").hasRole("PASSAGER")
                        .requestMatchers(HttpMethod.PUT, "/api/passagers/**").hasRole("PASSAGER")
                        .requestMatchers(HttpMethod.DELETE, "/api/passagers/**").hasRole("PASSAGER")
                        // Consultation commune (CONDUCTEUR et PASSAGER authentifiés)
                        .anyRequest().authenticated()
                )
                .httpBasic(Customizer.withDefaults());
                                                
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
