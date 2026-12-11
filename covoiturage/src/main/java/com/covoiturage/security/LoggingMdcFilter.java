package com.covoiturage.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Slf4j
public class LoggingMdcFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        MDC.put("endpoint", request.getMethod() + " " + request.getRequestURI());

        try {
            filterChain.doFilter(request, response);
        } finally {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth != null && auth.isAuthenticated() && !"anonymousUser".equals(auth.getPrincipal())) {
                MDC.put("utilisateur", auth.getName());
                String role = auth.getAuthorities().stream()
                        .map(GrantedAuthority::getAuthority)
                        .findFirst()
                        .orElse("NONE");
                MDC.put("role", role);
            } else {
                MDC.put("utilisateur", "anonymous");
                MDC.put("role", "NONE");
            }

            int status = response.getStatus();
            MDC.put("statutHttp", String.valueOf(status));

            if (status >= 500) {
                log.error("Requête HTTP terminée avec erreur serveur");
            } else if (status >= 400) {
                log.warn("Requête HTTP rejetée");
            } else {
                log.info("Requête HTTP traitée avec succès");
            }

            MDC.clear();
        }
    }
}
