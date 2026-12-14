# Plateforme de covoiturage — Sécurité JWT, tests d'intégration & observabilité

API REST Spring Boot pour publier des trajets multi-étapes, rechercher un segment et réserver des places. Cette version sécurise l'API avec **JWT (Access Token + Refresh Token)**, applique les **rôles** (`CONDUCTEUR` / `PASSAGER`) et les règles d'**ownership**, ajoute des **tests d'intégration de sécurité** (MockMvc) et centralise les logs avec **Elasticsearch + Kibana**.

## Stack
- Java 17, Spring Boot 4.1.2 (Web MVC, Data JPA, Security, Validation, Actuator)
- PostgreSQL 16 + Liquibase
- JWT (`jjwt`) + BCrypt
- Swagger/OpenAPI (springdoc)
- Logstash Logback Encoder (JSON) → Logstash → Elasticsearch → Kibana

## Démarrage local

Prérequis : Java 17+, Docker Compose.

```bash
docker compose up -d          # PostgreSQL + Elasticsearch + Logstash + Kibana
./mvnw spring-boot:run        # API sur http://localhost:8080
```

Services Docker Compose :
- PostgreSQL : `localhost:5435` (`covoiturage_db` / `postgres` / `postgres`)
- Elasticsearch : `http://localhost:9200`
- Logstash (TCP JSON) : `localhost:5000`
- Kibana : `http://localhost:5601`

Configuration JWT (surchageable par variables d'environnement) :
- `JWT_SECRET` (min 32 caractères)
- `JWT_ACCESS_EXPIRATION_MS` (défaut `900000` = 15 min)
- `JWT_REFRESH_EXPIRATION_MS` (défaut `604800000` = 7 jours)

## Authentification JWT (stateless)

| Méthode | Route | Accès | Description |
|---|---|---|---|
| POST | `/api/auth/register/conducteur` | Public | Inscription conducteur (`201`) |
| POST | `/api/auth/register/passager` | Public | Inscription passager (`201`) |
| POST | `/api/auth/login` | Public | Login email/mot de passe → `accessToken` + `refreshToken` |
| POST | `/api/auth/refresh` | Public (avec refresh token valide) | Rotation : nouveau access + nouveau refresh, ancien refresh invalidé |
| POST | `/api/auth/logout` | Public (avec refresh token) | Révocation du refresh token |

### Exemple login
```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"user@example.test","motDePasse":"password123"}'
```
Réponse :
```json
{
  "accessToken": "<jwt>",
  "refreshToken": "<opaque>",
  "tokenType": "Bearer",
  "expiresInMs": 900000,
  "email": "user@example.test",
  "role": "CONDUCTEUR"
}
```

### Utiliser un endpoint protégé
```bash
curl http://localhost:8080/api/trajets \
  -H 'Authorization: Bearer <accessToken>'
```

### Refresh (rotation)
```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"<refreshToken>"}'
```
L'ancien refresh token est révoqué ; réutiliser un refresh révoqué/expiré renvoie `401`.

### Logout
```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"<refreshToken>"}'
```

## Rôles et ownership

| Module | CONDUCTEUR | PASSAGER |
|---|---|---|
| Profil | Consulter/modifier **son** profil | Consulter/modifier **son** profil |
| Listes/recherche profils | Lecture | Lecture |
| Véhicules | Gérer **ses** véhicules | Aucun accès |
| Trajets | Publier/consulter/terminer/annuler **ses** trajets | Rechercher/consulter |
| Réservations | Consulter celles de **ses** trajets | Réserver/consulter/annuler **ses** réservations |

Règles :
- API stateless : chaque requête protégée envoie `Authorization: Bearer <accessToken>`.
- `401` : non authentifié, token invalide/expiré, refresh invalide/révoqué, utilisateur désactivé.
- `403` : rôle non autorisé ou ressource appartenant à un autre utilisateur (ownership).
- Les IDs propriétaire envoyés par le client ne font pas foi : le propriétaire est dérivé du `SecurityContext`.

## Endpoints (résumé)

Routes publiques : `/api/auth/login`, `/api/auth/refresh`, `/api/auth/logout`, `/api/auth/register/**`, Swagger (`/swagger-ui/**`, `/v3/api-docs/**`), `/actuator/health`.

| Méthode | Route | Rôle | Notes |
|---|---|---|---|
| GET | `/api/conducteurs`, `/api/conducteurs/{id}`, `/api/conducteurs/search` | Authentifié | Lecture |
| PUT/DELETE | `/api/conducteurs/{id}` | CONDUCTEUR (owner) | Son profil uniquement |
| GET | `/api/passagers`, `/api/passagers/{id}`, `/api/passagers/search` | Authentifié | Lecture |
| PUT/DELETE | `/api/passagers/{id}` | PASSAGER (owner) | Son profil uniquement |
| POST/GET/PUT/DELETE | `/api/vehicules...` | CONDUCTEUR (owner) | Ses véhicules uniquement |
| POST | `/api/trajets` | CONDUCTEUR | Publie pour le conducteur connecté |
| GET | `/api/trajets`, `/api/trajets/{id}`, `/api/trajets/search` | Authentifié | Consultation/recherche |
| PATCH | `/api/trajets/{id}/cancel`, `/finish` | CONDUCTEUR (owner) | Ses trajets |
| GET | `/api/trajets/{id}/reservations` | CONDUCTEUR (owner) | Réservations de son trajet |
| POST | `/api/reservations` | PASSAGER | Réserve pour le passager connecté |
| GET | `/api/reservations/passager/{passagerId}` | PASSAGER (owner) | Son historique uniquement |
| PATCH | `/api/reservations/{id}/annuler` | PASSAGER (owner) | Sa réservation uniquement |

## Format d'erreur JSON

Toutes les erreurs API (y compris 401/403 sécurité) renvoient :
```json
{
  "timestamp": "2026-12-12T10:00:00",
  "code": 401,
  "type": "Unauthorized",
  "message": "Non authentifié, token invalide ou expiré",
  "chemin": "/api/trajets"
}
```

## Tests d'intégration sécurité (MockMvc)

Les scénarios couverts (`SecurityIntegrationTest`) :
1. Login identifiants valides → 200 + access/refresh
2. Login mauvais mot de passe → 401
3. Endpoint protégé + token valide → 200
4. Endpoint protégé sans token → 401
5. Endpoint protégé + token expiré → 401
6. Refresh valide → 200 + nouveaux tokens, ancien refresh invalidé
7. Refresh token révoqué → 401
8. Passager publie un trajet → 403
9. Conducteur réserve une place → 403
10. Passager consulte réservation d'un autre passager → 403
11. Conducteur modifie véhicule d'un autre conducteur → 403

Exécution (PostgreSQL doit être démarré) :
```bash
docker compose up -d postgres
./mvnw test
```

## Observabilité (Elasticsearch + Kibana)

`docker-compose.yaml` lance `elasticsearch`, `logstash`, `kibana`.
L'application envoie des logs JSON (Logstash encoder) vers Logstash TCP (`localhost:5000`), qui indexe dans Elasticsearch (`covoiturage-logs-*`).

Champs MDC inclus dans les logs : `environnement`, `utilisateur`, `role`, `endpoint`, `statutHttp`, `trajetId`, `reservationId` (quand applicable).  
Les logs de sécurité tracent login/refresh/logout et erreurs 401/403. Les logs métier tracent publication, réservation, annulation, fin de trajet.  
**Aucun mot de passe, token ou secret n'est loggé.**

### Kibana
1. Ouvrir `http://localhost:5601`
2. Créer une Data View `covoiturage-logs-*` (champ temps `@timestamp`)
3. Dans *Discover*, filtrer par `endpoint`, `statutHttp`, `utilisateur`, `role`, `trajetId`, `reservationId`

Exemples de requêtes KQL :
- Erreurs 401/403 : `statutHttp : (401 or 403)`
- Traçabilité réservation : `reservationId : "123"`
- Traçabilité trajet : `trajetId : "45"`

## Documentation
- Swagger UI : http://localhost:8080/swagger-ui/index.html
- OpenAPI : http://localhost:8080/v3/api-docs
- Flux JWT (login/accès/refresh/logout) : [docs/flux-jwt.md](docs/flux-jwt.md)
- Théorie sécurité : [docs/security-theory.md](docs/security-theory.md)
- Collection Postman : [postman/security-jwt.postman_collection.json](postman/security-jwt.postman_collection.json)
- Diagramme UML (incl. RefreshToken) : [docs/class-diagram-jwt.svg](docs/class-diagram-jwt.svg)

## Notes
- Les erreurs gardent le format JSON (`timestamp`, `code`, `type`, `message`, `chemin`).
- Les refresh tokens sont stockés hashés (SHA-256) en base, avec rotation et révocation.
- `./mvnw test` nécessite PostgreSQL démarré (le contexte Spring charge la datasource).
