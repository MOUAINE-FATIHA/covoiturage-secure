# Flux d’authentification Basic Auth

## Une requête protégée

Le conteneur Servlet remet la requête au `DelegatingFilterProxy`. Celui-ci appelle `FilterChainProxy`, qui choisit le `SecurityFilterChain` de l’application. `BasicAuthenticationFilter` lit l’en-tête Basic. Le `AuthenticationManager` passe la vérification au provider ; le `CustomUserDetailsService` charge le compte PostgreSQL et `BCryptPasswordEncoder.matches` compare le mot de passe présenté au hash stocké. En cas de succès, le contexte est associé à la requête, puis les règles d’autorisation sont évaluées et le contrôleur est appelé. En cas d’absence ou d’échec des identifiants, la réponse est `401`.

```mermaid
sequenceDiagram
    participant C as Client
    participant DP as DelegatingFilterProxy
    participant FP as FilterChainProxy
    participant B as BasicAuthenticationFilter
    participant AM as AuthenticationManager
    participant AP as AuthenticationProvider
    participant U as CustomUserDetailsService
    participant DB as PostgreSQL
    participant PE as BCryptPasswordEncoder
    participant SC as SecurityContextHolder
    participant API as Contrôleur REST
    C->>DP: Requête + Authorization: Basic ...
    DP->>FP: Délégation Servlet
    FP->>B: SecurityFilterChain correspondante
    B->>AM: Authentication(email, mot de passe)
    AM->>AP: Authentifier
    AP->>U: loadUserByUsername(email)
    U->>DB: SELECT utilisateur par e-mail
    DB-->>U: Hash BCrypt + rôle
    U-->>AP: UserDetails
    AP->>PE: matches(mot de passe reçu, hash)
    PE-->>AP: valide / invalide
    alt identifiants valides
        AP-->>AM: Authentication authentifiée
        AM-->>B: Succès
        B->>SC: Stocker le contexte pour la requête
        B->>API: Continuer après l’autorisation
        API-->>C: Réponse métier (ex. 200)
    else absents ou incorrects
        B-->>C: 401 Unauthorized
    end
```

## Vérification BCrypt à l’inscription

```mermaid
flowchart LR
    A[POST /api/auth/register/*] --> B[Validation Bean Validation]
    B --> C{Adresse e-mail disponible ?}
    C -- non --> D[409 Conflict]
    C -- oui --> E[PasswordEncoder.encode]
    E --> F[Enregistrer utilisateur et profil liés]
    F --> G[Réponse 201 sans mot de passe]
```

## En-tête Basic

Pour illustrer le format, l’exemple utilise `demo@example.com:DemoPass123`. La chaîne Base64 correspondante est `ZGVtb0BleGFtcGxlLmNvbTpEZW1vUGFzczEyMw==`.

```text
Authorization: Basic ZGVtb0BleGFtcGxlLmNvbTpEZW1vUGFzczEyMw==
                         │ Base64 (réversible)
                         └── demo@example.com:DemoPass123
```

Ce format n’est pas chiffré. Il faut transmettre cet en-tête uniquement sur HTTPS.

## Form Login avec session (comparaison documentaire)

```mermaid
sequenceDiagram
    participant B as Navigateur
    participant F as UsernamePasswordAuthenticationFilter
    participant AM as AuthenticationManager
    participant AP as AuthenticationProvider
    participant U as UserDetailsService
    participant S as Session / SecurityContext
    B->>F: POST formulaire login
    F->>AM: Identifiant + mot de passe
    AM->>AP: Vérifier
    AP->>U: Charger UserDetails
    U-->>AP: Hash + autorités
    AP-->>AM: Authentifié ou erreur
    alt succès
        AM-->>F: Authentication
        F->>S: Enregistrer le SecurityContext et renouveler JSESSIONID
        F-->>B: Redirection loginSuccess + cookie JSESSIONID
    else échec
        F-->>B: Redirection loginFailure
    end
```

Basic Auth ne crée pas cette session dans le POC (`SessionCreationPolicy.STATELESS`) ; chaque requête protégée apporte ses identifiants.
