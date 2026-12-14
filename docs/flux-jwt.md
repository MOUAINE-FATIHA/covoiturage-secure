# Flux JWT (Access Token + Refresh Token)

## 1. Structure d'un JWT

Un JWT est composé de 3 parties Base64URL séparées par `.` :

`header.payload.signature`

- **Header** : algorithme et type (`{"alg":"HS256","typ":"JWT"}`).
- **Payload (claims)** : identité et métadonnées (`sub` = email, `uid`, `role`, `iat`, `exp`). Pas de secret/mot de passe.
- **Signature** : HMAC-SHA256(header + payload, secret) — garantit l'intégrité et l'authenticité ; toute modification invalide la signature.

## 2. Rôle du filtre JWT dans la Security Filter Chain

`JwtAuthenticationFilter` (extends `OncePerRequestFilter`) s'exécute avant `UsernamePasswordAuthenticationFilter` :

1. Lit l'en-tête `Authorization: Bearer <accessToken>`.
2. Valide le token (signature + expiration).
3. Charge l'utilisateur (`UserDetails`) et vérifie qu'il est actif.
4. Place l'`Authentication` dans le `SecurityContextHolder`.
5. Si absent/invalide : aucun contexte n'est posé → `RestAuthenticationEntryPoint` renvoie `401` JSON.

Les règles d'autorisation (`@PreAuthorize`, règles de propriété) s'appliquent ensuite ; un refus renvoie `403` (`RestAccessDeniedHandler` / handler).

## 3. Basic Auth vs JWT

| | Basic Auth | JWT |
|---|---|---|
| État | Identifiants envoyés à chaque requête | Token signé envoyé à chaque requête (stateless) |
| Stockage serveur | Aucun token (mais vérification à chaque appel) | Aucun session ; refresh token stocké en base pour révocation/rotation |
| Révocation | Changer le mot de passe | Révoquer le refresh token (logout) ; access token expire vite |
| Exposition | Mot de passe circulant souvent | Mot de passe envoyé uniquement au login |
| Contenu | email:password encodé Base64 | Claims signés (identité, rôle, exp) |

## 4. Schéma de flux

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API (AuthController)
    participant F as JwtFilter / Security
    participant DB as PostgreSQL

    C->>A: POST /api/auth/login {email, motDePasse}
    A->>DB: vérifie utilisateur + BCrypt
    A->>DB: crée RefreshToken (hash, expiry, revoked=false)
    A-->>C: 200 {accessToken(JWT), refreshToken, tokenType, expiresInMs}

    C->>F: GET /api/trajets Authorization: Bearer <accessToken>
    F->>F: valide signature + exp + utilisateur actif
    F-->>C: 200 (ressource protégée)

    C->>A: POST /api/auth/refresh {refreshToken}
    A->>DB: vérifie hash(refreshToken) non révoqué, non expiré
    A->>DB: révoque ancien refresh token (rotation)
    A->>DB: crée nouveau refresh token
    A-->>C: 200 {nouvel accessToken, nouveau refreshToken}

    C->>A: POST /api/auth/logout {refreshToken}
    A->>DB: révoque refresh token
    A-->>C: 204
```

## 5. Cas d'erreur

- Token absent/invalide/expiré ou utilisateur désactivé → `401`.
- Refresh token révoqué/expiré/inconnu → `401`.
- Rôle insuffisant ou ressource d'un autre utilisateur → `403`.
- Aucun mot de passe ni token n'est écrit dans les logs.
