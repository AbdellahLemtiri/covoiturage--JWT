# Dossier Théorique — Spring Security & Basic Auth

> Contexte : Plateforme de covoiturage multi-étapes (Spring Boot, Spring Data JPA, PostgreSQL).

---

## A — Sécurité Web et concepts de base

### 1. Authentification vs Autorisation
- **Authentification** *(Qui es-tu ?)* : vérifier l'identité de l'utilisateur (ex : vérifier l'email et le mot de passe d'un conducteur `youssef@email.ma` lors d'un appel Basic Auth). Échec → **`401 Unauthorized`**.
- **Autorisation** *(As-tu le droit ?)* : vérifier les permissions d'un utilisateur déjà authentifié (ex : interdire à un `PASSAGER` d'appeler `POST /api/trajets` réservé au `CONDUCTEUR`). Échec → **`403 Forbidden`**.

### 2. Attaques Web courantes
| Attaque | Définition simple | Protection |
|---|---|---|
| **Brute Force** | Tester des milliers de mots de passe automatiquement jusqu'à trouver le bon. | Mots de passe forts (8+ caractères), hachage lent (`BCrypt`), limitation de tentatives (rate limiting). |
| **XSS (Cross-Site Scripting)** | Injecter du code JavaScript malveillant dans une page pour voler des données ou tokens. | Échapper les sorties HTML, en-têtes `HttpOnly` sur les cookies, validation des entrées. |
| **CSRF (Cross-Site Request Forgery)** | Piéger un utilisateur connecté pour qu'il exécute une action à son insu via son cookie de session. | Token CSRF en mode stateful ; non applicable en API REST stateless (pas de cookie de session). |
| **Session Fixation** | Un attaquant impose un `JSESSIONID` connu à la victime avant sa connexion, puis réutilise cette session. | Régénérer l'ID de session après login (`changeSessionId()`). |
| **Vol de session** | Intercepter le `JSESSIONID` (réseau non chiffré ou XSS) pour usurper l'identité de la victime. | Utiliser **HTTPS**, cookies `Secure` + `HttpOnly` + `SameSite`. |

### 3. Importance de HTTPS
- **HTTP** envoie les données (y compris `Authorization: Basic ...`) **en clair** sur le réseau : n'importe qui sur le même Wi-Fi peut les lire.
- **HTTPS (HTTP + TLS)** chiffre tout le tunnel de communication entre le client et le serveur, garantissant la **confidentialité**, l'**intégrité** et l'**authenticité** du serveur.

### 4. Principes de sécurité moderne
- **Defense in Depth (Défense en profondeur)** : empiler plusieurs couches de sécurité (HTTPS + validation DTO `@Valid` + authentification + autorisation par rôle + hachage BCrypt en BD) pour qu'une faille seule ne compromette pas tout le système.
- **Moindre privilège (Least Privilege)** : ne donner à chaque utilisateur que les droits strictement nécessaires à son rôle (un `PASSAGER` ne peut pas créer de véhicule ou terminer un trajet).

### 5. Nécessité d'une sécurité Backend dans les APIs REST
- Un frontend (React/Angular/Postman) peut toujours être contourné avec un simple `curl`.
- Seul le **Backend** est une zone de confiance : il doit systématiquement authentifier, autoriser et valider chaque requête (y compris attribuer le rôle `CONDUCTEUR` / `PASSAGER` côté serveur, jamais depuis le JSON client).

---

## B — Architecture moderne de Spring Security (Spring 6+)

### Composants principaux
- **`DelegatingFilterProxy`** : filtre Servlet standard (Tomcat) qui fait le pont vers le contexte Spring en déléguant les requêtes à `FilterChainProxy`.
- **`FilterChainProxy`** : bean central de Spring Security qui choisit la `SecurityFilterChain` adaptée à l'URL demandée.
- **`SecurityFilterChain`** : chaîne ordonnée de filtres de sécurité configurée par `@Bean` (ex : `BasicAuthenticationFilter`, `AuthorizationFilter`).
- **`AuthenticationManager`** (`ProviderManager`) : coordonne l'authentification en déléguant à un `AuthenticationProvider`.
- **`AuthenticationProvider`** (`DaoAuthenticationProvider`) : vérifie les identifiants en appelant `UserDetailsService` et `PasswordEncoder`.
- **`UserDetailsService`** : interface (`loadUserByUsername`) qui charge l'utilisateur depuis PostgreSQL (`CustomUserDetailsService`).
- **`UserDetails`** : objet standard représentant l'utilisateur pour Spring Security (email, mot de passe haché, rôles/authorities).
- **`PasswordEncoder`** : interface de hachage et vérification des mots de passe (`BCryptPasswordEncoder`).
- **`SecurityContext` & `SecurityContextHolder`** : stocke l'objet `Authentication` de l'utilisateur connecté pour la requête courante.

### Différence Roles vs Authorities
- Une **`Authority`** est une permission brute (ex : `ROLE_CONDUCTEUR`).
- Un **`Role`** est une `Authority` à laquelle Spring Security ajoute automatiquement le préfixe `ROLE_` (`.roles("CONDUCTEUR")` → `ROLE_CONDUCTEUR`, vérifié par `.hasRole("CONDUCTEUR")`).

### Disparition de `WebSecurityConfigurerAdapter`
- Déprécié puis supprimé depuis **Spring Security 6** (Spring Boot 3/4).
- Remplacé par une configuration déclarative par **`@Bean`** : on déclare directement un `@Bean SecurityFilterChain` et un `@Bean PasswordEncoder`.

### Schéma du flux d'une requête sécurisée

```mermaid
flowchart LR
    C[Client HTTP] --> DFP[DelegatingFilterProxy]
    DFP --> FCP[FilterChainProxy]
    FCP --> BAF[BasicAuthenticationFilter]
    BAF --> AM[AuthenticationManager]
    AM --> DAP[DaoAuthenticationProvider]
    DAP --> UDS[CustomUserDetailsService\nPostgreSQL]
    DAP --> PE[PasswordEncoder\nBCrypt matches]
    DAP -->|OK| SCH[SecurityContextHolder]
    SCH --> AF[AuthorizationFilter\nhasRole / authenticated]
    AF -->|Autorisé| CTRL[Controller REST]
    DAP -->|Échec| E401[401 Unauthorized]
    AF -->|Refusé| E403[403 Forbidden]
```

---

## C — Configuration moderne et gestion des utilisateurs

### 1. Bean `SecurityFilterChain` et `HttpSecurity`
Dans `SecurityConfig` :
- **`authorizeHttpRequests`** : définit les routes publiques (`/api/auth/**`, Swagger) et les routes protégées par rôle (`CONDUCTEUR`, `PASSAGER`, ou `authenticated()`).
- **`csrf(disable)`** : désactivé car l'API est stateless (pas de cookies de session).
- **`cors`** : à configurer si un frontend sur un autre domaine/port appelle l'API.
- **`sessionManagement(STATELESS)`** : interdit la création de `HttpSession` (`JSESSIONID`).

### 2. Choix du `PasswordEncoder` : BCrypt
- **Hachage (sens unique)** : impossible de retrouver le mot de passe original à partir du hash (`$2a$10$...`).
- **Salage (Salt) automatique** : un sel aléatoire est généré pour chaque mot de passe (deux utilisateurs avec le même mot de passe ont deux hash différents).
- **`matches(rawPassword, encodedPassword)`** : extrait le sel du hash stocké en BD, hache le mot de passe saisi et compare les deux empreintes.

### 3. Gestion des utilisateurs
- **`InMemoryUserDetailsManager`** : stocke des utilisateurs en mémoire vive (utile uniquement pour des tests rapides ; perdu au redémarrage, non scalable).
- **`UserDetailsService` personnalisé (`CustomUserDetailsService`)** : charge dynamiquement les comptes depuis **PostgreSQL** via `UtilisateurRepository.findByEmail(email)`.

### 4. Bonnes pratiques
- Ne jamais stocker ni retourner de mot de passe en clair (`InscriptionResponseDto` ne contient pas `motDePasse`).
- Ne jamais logger les mots de passe ou headers `Authorization`.

### Schéma du pipeline de vérification des identifiants

```mermaid
flowchart TD
    REQ["Requête : email + motDePasse en clair"] --> LOAD["CustomUserDetailsService.loadUserByUsername(email)"]
    LOAD -->|Email absent| ERR1["UsernameNotFoundException -> 401"]
    LOAD -->|Email trouvé| DB["Utilisateur en BD\n(mot_de_passe = $2a$10$...)"]
    DB --> MATCH["BCryptPasswordEncoder.matches(enClair, hashBD)"]
    MATCH -->|Faux| ERR2["BadCredentialsException -> 401"]
    MATCH -->|Vrai| OK["Authentication validée\n(ROLE_CONDUCTEUR / ROLE_PASSAGER)"]
```

---

## D — Basic Auth : fonctionnement et sécurisation d'une API

### 1. Définition et format du header
HTTP Basic Auth transmet les identifiants (`email:motDePasse`) dans le header HTTP `Authorization` encodés en Base64 :
```text
Authorization: Basic eW91c3NlZi5jb25kdWN0ZXVyQGVtYWlsLm1hOnNlY3JldDEyMzQ=
```

### 2. Encodage Base64 vs Chiffrement
- **Encodage (Base64)** : simple transformation réversible sans clé secrète (`base64_decode` retrouve immédiatement `email:motDePasse`). **Ce n'est pas de la sécurité.**
- **Chiffrement (TLS/HTTPS, AES)** : rend les données illisibles sans la clé secrète.
- **Conclusion** : Basic Auth **doit impérativement être utilisé uniquement via HTTPS** en production.

### 3. Rôle du `BasicAuthenticationFilter`
- Lit le header `Authorization: Basic ...`, décode le Base64, sépare `email` et `motDePasse`, crée un `UsernamePasswordAuthenticationToken` et le transmet à l'`AuthenticationManager`.

### 4. Limites de Basic Auth en contexte professionnel moderne
- Les identifiants sont renvoyés à **chaque requête**.
- Pas de mécanisme natif de **logout**, d'**expiration** ni de **refresh token**.
- Remplacé en production par **JWT** ou **OAuth2 / OpenID Connect**.

### Schéma du header `Authorization` encodé

```text
Identifiants :  youssef.conducteur@email.ma:secret1234
                        │
                 Encodage Base64
                        ▼
Header HTTP  :  Authorization: Basic eW91c3NlZi5jb25kdWN0ZXVyQGVtYWlsLm1hOnNlY3JldDEyMzQ=
```

### Schéma du flux complet d'authentification Basic Auth

```mermaid
sequenceDiagram
    participant Client
    participant Filter as BasicAuthenticationFilter
    participant AuthMgr as AuthenticationManager / DaoAuthenticationProvider
    participant UDS as CustomUserDetailsService (PostgreSQL)
    participant BCrypt as BCryptPasswordEncoder
    participant Ctrl as Controller

    Client->>Filter: GET /api/vehicules + Authorization: Basic <base64>
    Filter->>Filter: Décode Base64 -> email : motDePasse
    Filter->>AuthMgr: UsernamePasswordAuthenticationToken
    AuthMgr->>UDS: loadUserByUsername(email)
    UDS-->>AuthMgr: UserDetails (hash BCrypt + ROLE_CONDUCTEUR)
    AuthMgr->>BCrypt: matches(motDePasse, hash)
    alt Identifiants invalides
        BCrypt-->>Client: 401 Unauthorized
    else Identifiants valides
        BCrypt-->>Filter: Authentication validée -> SecurityContextHolder
        Filter->>Ctrl: Accès autorisé si rôle valide (sinon 403)
        Ctrl-->>Client: 200 OK
    end
```

---

## E — CSRF, CORS, sessions et Form Login *(documentation uniquement)*

### 1. CSRF (Cross-Site Request Forgery)
- Fonctionne grâce à un **token secret** généré par le serveur et vérifié à chaque requête modifiante (`POST`, `PUT`, `DELETE`).
- **Désactivé dans notre API REST stateless** car les navigateurs n'envoient pas automatiquement le header `Authorization: Basic ...` (contrairement aux cookies `JSESSIONID`).

### 2. CORS (Cross-Origin Resource Sharing)
- Par défaut, la **Same-Origin Policy** bloque les appels JS d'un domaine/port (ex : `http://localhost:4200`) vers un autre (`http://localhost:8080`).
- CORS permet d'autoriser explicitement certaines **origines**, **méthodes** (`GET`, `POST`, etc.) et **headers** (`Authorization`, `Content-Type`).
- Pour les requêtes complexes, le navigateur envoie d'abord une requête **preflight `OPTIONS`** pour demander la permission au serveur.

### 3. Sessions (`JSESSIONID`)
- En mode **stateful**, le serveur crée une `HttpSession` et renvoie un cookie `JSESSIONID`.
- **Protection session fixation** : Spring génère un nouvel ID de session au login.
- **Remember-me** : cookie persistant permettant de rester connecté après fermeture du navigateur.
- **Logout** : invalide la session et supprime le cookie `JSESSIONID`.

### 4. `formLogin()` vs Basic Auth
- **`formLogin()` (stateful)** : utilise `UsernamePasswordAuthenticationFilter` (formulaire HTML `POST /login`), stocke le `SecurityContext` en **session (`JSESSIONID`)** et effectue des **redirections** (`loginSuccess` / `loginFailure`).
- **Basic Auth (stateless)** : utilise `BasicAuthenticationFilter`, envoie le header `Authorization` à chaque appel, sans session ni redirection (adapté aux APIs REST).

### Schéma : Form Login, AuthenticationManager, AuthenticationProvider, Session (`JSESSIONID`)

```mermaid
sequenceDiagram
    participant Nav as Navigateur
    participant Filter as UsernamePasswordAuthenticationFilter
    participant AuthMgr as AuthenticationManager & Provider
    participant Session as HttpSession (SecurityContext)

    Nav->>Filter: POST /login (username + password)
    Filter->>AuthMgr: Authentification via UserDetailsService + PasswordEncoder
    alt Échec
        AuthMgr-->>Nav: Redirection /login?error (loginFailure)
    else Succès
        AuthMgr->>Session: Stocke SecurityContext en session
        Session-->>Nav: Set-Cookie: JSESSIONID=... + Redirection (loginSuccess)
        Nav->>Session: Requêtes suivantes avec Cookie: JSESSIONID=...
    end
```
