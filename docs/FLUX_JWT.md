# Documentation du Flux JWT (Access Token & Refresh Token)

## 1. Structure d'un JWT (`Header.Payload.Signature`)

Un JSON Web Token est composé de trois parties encodées en Base64Url et séparées par des points (`.`):

1. **Header** : algorithme de signature (`HS256`) et type (`JWT`).
   ```json
   { "alg": "HS256", "typ": "JWT" }
   ```
2. **Payload (Claims)** : données métier transmises (jamais de mot de passe ou secret).
   ```json
   {
     "sub": "youssef@email.ma",
     "role": "CONDUCTEUR",
     "iat": 1796900000,
     "exp": 1796900900
   }
   ```
3. **Signature** : garantit l'intégrité du token grâce à `jwt.secret` :
   $$\text{HMAC-SHA256}(\text{Base64Url(Header)} + \text{"."} + \text{Base64Url(Payload)},\ \text{secret})$$

---

## 2. Rôle du filtre JWT dans la `SecurityFilterChain`

- **`JwtAuthenticationFilter`** (hérite de `OncePerRequestFilter`) est placé **avant `UsernamePasswordAuthenticationFilter`** dans `SecurityConfig`.
- À chaque requête HTTP :
  1. Lit le header `Authorization: Bearer <accessToken>`.
  2. Extrait l'email (`sub`) et vérifie la signature + date d'expiration via `JwtService`.
  3. Charge l'utilisateur depuis PostgreSQL (`CustomUserDetailsService`) et place l'`Authentication` dans `SecurityContextHolder`.
  4. En cas de token invalide ou expiré, vide le contexte → l'`AuthenticationEntryPoint` renvoie **`401 Unauthorized`** en JSON.

---

## 3. Différence entre Basic Auth et JWT

| Critère | HTTP Basic Auth | JWT (Access + Refresh Token) |
|---|---|---|
| **Identifiants envoyés** | `email:motDePasse` en Base64 à **chaque requête** | Identifiants envoyés **1 seule fois** au `/login`, puis `Bearer <token>` |
| **Expiration** | Aucune | Courte sur Access Token (15 min), longue sur Refresh Token (7 jours) |
| **Révocation / Logout** | Impossible côté serveur | Possible via révocation du Refresh Token en base de données |
| **Rôles embarqués** | Relus à chaque requête | Inclus dans le Payload + vérifiés par `@PreAuthorize` |

---

## 4. Schéma du flux complet (Login, Accès, Refresh, Logout)

```mermaid
sequenceDiagram
    participant Client
    participant Auth as AuthController / AuthService
    participant DB as PostgreSQL (refresh_tokens)
    participant Filter as JwtAuthenticationFilter
    participant API as Controller Protégé

    Note over Client,DB: 1. Login
    Client->>Auth: POST /api/auth/login (email, password)
    Auth->>DB: Stocke hash SHA-256 du Refresh Token
    Auth-->>Client: 200 OK { accessToken (15m), refreshToken (7j) }

    Note over Client,API: 2. Accès à un endpoint protégé
    Client->>Filter: GET /api/vehicules + Authorization: Bearer <accessToken>
    Filter->>Filter: Vérifie signature & expiration JWT
    Filter->>API: SecurityContextHolder rempli (ROLE_CONDUCTEUR)
    API-->>Client: 200 OK (ou 403 si rôle/ownership invalide)

    Note over Client,DB: 3. Renouvellement avec Rotation
    Client->>Auth: POST /api/auth/refresh { refreshToken }
    Auth->>DB: Vérifie hash + non révoqué + non expiré
    Auth->>DB: Révoque l'ancien Refresh Token + crée un nouveau
    Auth-->>Client: 200 OK { newAccessToken, newRefreshToken }

    Note over Client,DB: 4. Logout
    Client->>Auth: POST /api/auth/logout { refreshToken }
    Auth->>DB: Marque revoked = true
    Auth-->>Client: 204 No Content
```
