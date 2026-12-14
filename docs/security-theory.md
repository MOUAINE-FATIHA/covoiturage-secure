# Fondamentaux de Spring Security

Cette note accompagne le mini POC Basic Auth de la plateforme de covoiturage. L’application utilise Spring Boot, Spring Security 6+, Spring Data JPA et PostgreSQL. Le POC authentifie les utilisateurs avec leur adresse e-mail et un mot de passe stocké sous forme BCrypt.

## A. Sécurité Web et concepts de base

### Authentification et autorisation

L’**authentification** répond à « qui appelle l’API ? ». Spring vérifie les identifiants transmis par le client et construit un objet `Authentication` authentifié. L’**autorisation** répond à « cette identité a-t-elle le droit d’effectuer cette action ? ». Elle compare les rôles ou autorités de cette identité à la règle associée à une route ou une méthode.

Dans ce POC, une inscription crée un compte `CONDUCTEUR` ou `PASSAGER`. Les routes métier exigent une identité authentifiée. Des règles plus fines, par exemple « seul le conducteur propriétaire peut modifier son trajet », nécessitent ensuite une autorisation métier fondée sur l’identité et la ressource.

### Attaques Web courantes

- **Brute force** : essais répétés de mots de passe. Une limitation de débit, une surveillance et des mots de passe robustes réduisent le risque. Le POC ne met pas en place de limitation de débit.
- **XSS** : injection de script dans une page consultée par une autre personne. Une API JSON réduit certaines expositions mais n’assainit pas automatiquement le contenu affiché par un client Web.
- **CSRF** : un site tiers pousse le navigateur d’une personne connectée à envoyer une requête à son insu. Le risque est surtout lié aux identifiants envoyés automatiquement par le navigateur, comme un cookie de session.
- **Session fixation** : un attaquant fait utiliser à une victime un identifiant de session qu’il connaît, puis tente de réutiliser cette session après connexion. Spring renouvelle l’identifiant lors de l’authentification par formulaire.
- **Vol de session** : un attaquant récupère un cookie de session et agit comme son propriétaire. HTTPS, cookies `HttpOnly`/`Secure`/`SameSite` et une durée de session limitée aident à réduire ce risque.

### HTTPS et principes de sécurité

Basic Auth encode `email:motDePasse` en Base64. Base64 est réversible et n’est pas du chiffrement. Sans HTTPS, une personne observant le trafic peut retrouver les identifiants. Basic Auth doit donc être utilisé uniquement sur un transport HTTPS en dehors d’un environnement local isolé.

La **Defense in Depth** combine plusieurs protections : HTTPS, règles Spring Security, validation des entrées, mots de passe hachés, droits minimaux, journalisation prudente, mises à jour et sauvegardes. Le **moindre privilège** consiste à n’accorder que les droits nécessaires. Une API REST doit être protégée côté serveur : masquer un bouton dans l’interface ne bloque pas un appel direct à l’API.

## B. Architecture moderne de Spring Security (Spring 6+)

Les filtres Servlet sont raccordés à l’application par `DelegatingFilterProxy`. Ce proxy délègue au bean Spring `FilterChainProxy`, qui sélectionne une chaîne de sécurité (`SecurityFilterChain`) applicable à la requête et exécute ses filtres.

`BasicAuthenticationFilter` lit l’en-tête Basic et construit une demande d’authentification. L’`AuthenticationManager` coordonne les vérifications, généralement via un `AuthenticationProvider`. Le provider consulte le `UserDetailsService`, qui charge un `UserDetails` contenant l’identifiant, le hash du mot de passe et les autorités. `PasswordEncoder.matches(motDePasseReçu, hashStocké)` vérifie le mot de passe. Un succès produit une identité authentifiée dans le `SecurityContext`, accessible via `SecurityContextHolder` pendant la requête.

| Composant | Rôle dans le POC |
|---|---|
| `SecurityFilterChain` | Déclare les routes publiques, Basic Auth, CSRF et la politique de session. |
| `DelegatingFilterProxy` | Pont du conteneur Servlet vers les filtres gérés par Spring. |
| `FilterChainProxy` | Choisit et exécute la chaîne Spring Security applicable. |
| `AuthenticationManager` | Coordonne l’authentification demandée par le filtre. |
| `AuthenticationProvider` | Vérifie l’identité et les identifiants à l’aide du service utilisateur et de l’encodeur. |
| `UserDetailsService` / `UserDetails` | Charge l’utilisateur depuis PostgreSQL et expose ses autorités. |
| `PasswordEncoder` | Encode le secret à l’inscription et vérifie le secret reçu à la connexion. |
| `SecurityContext` / `SecurityContextHolder` | Porte l’identité validée durant le traitement de la requête. |

Les **rôles** sont une convention pour regrouper des permissions. Spring ajoute le préfixe `ROLE_` à `roles("CONDUCTEUR")`, qui devient l’autorité `ROLE_CONDUCTEUR`. Une **authority** est le droit concret comparé par une règle telle que `hasAuthority(...)`. Les routes de ce POC exigent l’authentification, sans encore appliquer de règles distinctes selon le rôle.

Depuis Spring Security 6, on configure explicitement un bean `SecurityFilterChain`. `WebSecurityConfigurerAdapter` a été supprimé : la configuration se fait par beans et lambdas (`authorizeHttpRequests`, `httpBasic`, etc.).

## C. Configuration et gestion des utilisateurs

`SecurityConfig` déclare une chaîne moderne avec `authorizeHttpRequests`, `csrf`, `sessionManagement` et `httpBasic`. La politique `STATELESS` demande à Spring de ne pas créer de session HTTP pour conserver l’authentification entre requêtes. Le client renvoie ses identifiants à chaque appel.

Un `InMemoryUserDetailsManager` est utile pour une démonstration rapide, sans base de données. Le POC utilise plutôt un `UserDetailsService` personnalisé : il recherche l’e-mail dans `utilisateurs` et retourne l’e-mail, le hash BCrypt et le rôle. Les comptes sont enregistrés par les routes publiques d’inscription.

`BCryptPasswordEncoder` produit un hash avec un sel intégré et un coût de calcul configurable. Deux encodages du même mot de passe peuvent donc être différents. Pour vérifier, Spring utilise `matches(texteClair, hashStocké)` ; il ne faut jamais comparer directement les chaînes ni tenter de « dé-hacher » BCrypt.

Bonnes pratiques appliquées : le mot de passe est encodé avant l’écriture, le DTO de réponse ne contient aucun secret, et les logs ne doivent jamais contenir l’en-tête `Authorization`, le mot de passe, ni le hash. Les mots de passe ne doivent pas être conservés en clair dans la base, les réponses ou les journaux. Les identifiants de démonstration du guide ne sont pas des secrets de production.

## D. Basic Auth et sécurisation d’une API

Le client envoie `Authorization: Basic <valeur-base64>`. La valeur Base64 représente les octets de `email:motDePasse`; elle peut être décodée sans clé. C’est un encodage, pas du chiffrement. HTTPS protège le transport entre le client et le serveur.

`BasicAuthenticationFilter` traite cet en-tête à chaque requête. S’il est absent ou invalide sur une route protégée, Spring renvoie `401 Unauthorized`. S’il est valide, l’identité et ses autorités sont placées dans le contexte de sécurité et la requête poursuit son traitement.

Basic Auth est simple pour un POC, une API interne ou des outils de test. En contexte professionnel, il faut tenir compte de la répétition du mot de passe dans chaque requête, du cache de credentials des clients et de la rotation difficile. HTTPS, gestion des secrets, limitation des essais et règles d’autorisation sont nécessaires. Pour des systèmes plus larges, un mécanisme à jetons ou un fournisseur d’identité peut mieux convenir ; ils sont hors périmètre de cette phase.

## E. CSRF, CORS, sessions et Form Login (notions)

### CSRF et CORS

Un jeton CSRF est une valeur imprévisible que le serveur lie à l’utilisateur ou à sa session. Le client doit la renvoyer dans la requête d’écriture ; un site tiers ne peut normalement pas la lire depuis l’origine protégée. Une API stateless appelée par des clients qui ajoutent explicitement l’en-tête `Authorization` n’utilise pas de cookie d’authentification et désactive souvent CSRF. Ce POC le désactive pour ce scénario. Attention : les navigateurs peuvent mémoriser et renvoyer automatiquement les identifiants Basic ; si l’API est utilisée directement depuis un navigateur, Basic Auth peut réintroduire un risque CSRF. HTTPS reste requis et l’ajout d’une authentification par cookie impose de réévaluer CSRF.

La **Same-Origin Policy** du navigateur limite les échanges entre origines (schéma, hôte et port). **CORS** est un mécanisme par lequel le serveur autorise certaines origines, méthodes et en-têtes. Une requête `OPTIONS` dite preflight peut précéder l’appel réel pour demander ces autorisations. CORS ne remplace pas l’authentification et n’empêche pas un client non navigateur d’appeler l’API. Le POC ne définit pas de politique CORS dédiée.

### Sessions et Form Login

Une session côté serveur est généralement identifiée par un cookie `JSESSIONID`. La session peut contenir le `SecurityContext`, ce qui évite de renvoyer le mot de passe à chaque requête. Spring protège contre la fixation de session en changeant l’identifiant au moment de l’authentification. `remember-me` prolonge la reconnexion via un cookie ; il demande une protection et une expiration adaptées. `logout()` invalide la session et efface le contexte.

Avec `formLogin()`, `UsernamePasswordAuthenticationFilter` intercepte l’envoi du formulaire, délègue à `AuthenticationManager` et reçoit un succès ou un échec. Le navigateur est généralement redirigé vers la page d’accueil après `loginSuccess` ou vers la page de connexion après `loginFailure`. Le contexte est conservé en session. Form Login est donc généralement stateful ; Basic Auth dans ce POC est stateless et renvoie les identifiants à chaque requête.

## Références pratiques

- Configuration : `src/main/java/com/covoiturage/config/SecurityConfig.java`
- Chargement PostgreSQL : `src/main/java/com/covoiturage/security/CustomUserDetailsService.java`
- Flux et schémas : [flux-authentification.md](flux-authentification.md)
- Scénarios Postman : [collection Postman](../postman/security-basic-auth.postman_collection.json)
- Diagramme UML : [class-diagram-security.svg](class-diagram-security.svg)
