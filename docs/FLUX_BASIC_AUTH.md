# Flux Complet d'Authentification Basic Auth (Security Filter Chain)

Ce document décrit le parcours exact d'une requête HTTP protégée dans la plateforme de covoiturage (ex : `GET /api/vehicules` ou `POST /api/trajets`).

---

## 1. Vue d'ensemble de la chaîne de filtres

```mermaid
flowchart TD
    A["1. Client envoie requête HTTP\nAuthorization: Basic base64(email:motDePasse)"]
     --> B["2. DelegatingFilterProxy (Tomcat Servlet Filter)"]
    B --> C["3. FilterChainProxy (Moteur Spring Security)"]
    C --> D["4. SecurityFilterChain (Configurée dans SecurityConfig)"]
    D --> E["5. BasicAuthenticationFilter"]
    E -->|Pas de header Basic| F["Requête anonyme"]
    E -->|Header Basic présent| G["Décode Base64 -> email : motDePasse"]
    G --> H["6. AuthenticationManager (ProviderManager)"]
    H --> I["7. DaoAuthenticationProvider"]
    I --> J["8. CustomUserDetailsService.loadUserByUsername(email)"]
    J -->|Absent en BD| K["401 Unauthorized"]
    J -->|Trouvé en BD| L["9. BCryptPasswordEncoder.matches(raw, hash)"]
    L -->|Faux| K
    L -->|Vrai| M["10. SecurityContextHolder.setAuthentication(auth)"]
    F --> N["11. AuthorizationFilter"]
    M --> N
    N -->|Route publique permitAll| O["Controller"]
    N -->|Route protégée + Anonyme| K
    N -->|Route protégée + Mauvais rôle| P["403 Forbidden"]
    N -->|Route protégée + Rôle valide| O["Controller -> 200 / 201"]
```

---

## 2. Détail étape par étape

1. **Client HTTP (Postman / cURL)** : encode `youssef.conducteur@email.ma:secret1234` en Base64 et envoie :
   ```http
   GET /api/vehicules HTTP/1.1
   Host: localhost:8080
   Authorization: Basic eW91c3NlZi5jb25kdWN0ZXVyQGVtYWlsLm1hOnNlY3JldDEyMzQ=
   ```
2. **`DelegatingFilterProxy`** : pont entre le conteneur Servlet (Tomcat) et le contexte Spring.
3. **`FilterChainProxy`** : sélectionne la `SecurityFilterChain` définie dans `SecurityConfig`.
4. **`BasicAuthenticationFilter`** : lit le header `Authorization`, décode le Base64, extrait `email` et `motDePasse`, puis construit un `UsernamePasswordAuthenticationToken`.
5. **`AuthenticationManager` → `DaoAuthenticationProvider`** :
   - Appelle `CustomUserDetailsService.loadUserByUsername(email)` pour charger l'`Utilisateur` depuis PostgreSQL (`email`, `motDePasse` BCrypt, `role`).
   - Appelle `BCryptPasswordEncoder.matches(motDePasseEnClair, hashEnBD)`.
   - En cas d'échec → **`401 Unauthorized`**.
6. **`SecurityContextHolder`** : stocke l'objet `Authentication` (avec `ROLE_CONDUCTEUR` ou `ROLE_PASSAGER`) uniquement pour la durée de la requête (`SessionCreationPolicy.STATELESS`).
7. **`AuthorizationFilter`** : vérifie les règles de `authorizeHttpRequests` :
   - `/api/auth/**` et Swagger → `permitAll()`.
   - `/api/vehicules/**`, `POST /api/trajets`, etc. → `hasRole("CONDUCTEUR")`.
   - `/api/reservations/**` → `hasRole("PASSAGER")`.
   - Si le rôle ne correspond pas → **`403 Forbidden`**.
8. **Controller** : la requête atteint le contrôleur métier (`VehiculeController`, `TrajetController`, etc.) qui retourne **`200 OK`** ou **`201 Created`**.
