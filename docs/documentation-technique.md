# Documentation technique — User Service (Groupe 1)

Hackathon Académique IPM 2026 — plateforme de transport public intelligent.

> Ce document se lit en 30 à 40 minutes et suffit à comprendre l'intégralité du
> microservice pour le présenter.

---

## 1. Place du service dans la plateforme

```
                    ┌─────────────────────┐
                    │  Frontend Angular   │
                    └──────────┬──────────┘
                               │
                    ┌──────────▼──────────┐
                    │     API Gateway     │
                    └──────────┬──────────┘
             ┌─────────────────┼─────────────────┐
             │                 │                 │
   ┌─────────▼────────┐ ┌──────▼─────────┐ ┌─────▼──────────┐
   │  USER SERVICE    │ │   TRANSPORT    │ │    PAYMENT     │
   │   (Groupe 1)     │ │   (Groupe 2)   │ │   (Groupe 3)   │
   │                  │ │                │ │                │
   │  Utilisateurs    │ │  Bus, lignes   │ │  Recharges     │
   │  Rôles           │ │  Arrêts        │ │  Wave (simu.)  │
   │  Cartes          │ │  Trajets       │ │  Tarifs        │
   │  ⭐ SOLDE        │ │  Validation    │ │  Historique    │
   └────────▲─────────┘ └──────┬─────────┘ └─────┬──────────┘
            │                  │                 │
            │                  └────────────────►│
            │      crédit / débit                │
            └────────────────────────────────────┘
```

**Le User Service n'appelle aucun autre microservice.** La dépendance est à sens
unique : ce sont les autres qui l'appellent. C'est ce qui rend sa démonstration
possible même si les groupes 2 et 3 ne sont pas prêts.

### Le solde vit ici, et nulle part ailleurs

Le cahier des charges attribue « la gestion du portefeuille électronique (solde) » au
Groupe 1, et « la recharge » comme « le paiement automatique » au Groupe 3. C'est
l'ambiguïté la plus dangereuse du sujet : **si deux services stockent le solde, ils
divergent**.

La règle retenue :

| Service | Responsabilité sur l'argent |
|---|---|
| **User Service** | Détient le solde. Seul à pouvoir le modifier. |
| **Payment Service** | Orchestre les paiements, historise les transactions métier, appelle le User Service pour appliquer les mouvements. |

---

## 2. Pile technique

| Élément | Version | Pourquoi |
|---|---|---|
| Java | 21 | Imposé par le cahier des charges |
| Spring Boot | 3.5.16 | Version stable dont l'écosystème (springdoc, jjwt) est éprouvé |
| Spring Security | 6.x | Imposé par le cahier des charges |
| Spring Data JPA | — | Imposé par le cahier des charges |
| PostgreSQL | 16 | Base relationnelle, contraintes d'intégrité fortes |
| Flyway | — | Les scripts SQL livrés sont ceux qui s'exécutent réellement |
| jjwt | 0.12.7 | Émission et vérification des jetons |
| springdoc-openapi | 2.8.17 | Swagger UI (livrable exigé) |
| Lombok | — | Réduit le code répétitif des entités |
| Maven | wrapper `mvnw` | Imposé par le cahier des charges |

> **Pourquoi pas Spring Boot 4 ?** La version 4.1 était disponible, mais elle entraîne
> Spring Security 7 et springdoc 3, dont les API diffèrent. Sur un projet à échéance
> courte, la stabilité de l'écosystème prime sur la nouveauté ; Boot 3.5 est une version
> supportée et parfaitement adaptée au cahier des charges.

---

## 3. Modèle de données

Trois tables dans le schéma `user_service`.

```
┌──────────────────────┐
│ users                │
├──────────────────────┤
│ id            PK     │
│ first_name           │
│ last_name            │
│ email        UNIQUE  │◄──── identifiant de connexion
│ phone                │
│ password             │◄──── empreinte BCrypt
│ role                 │◄──── ADMIN | PASSENGER
│ active               │◄──── suppression logique
│ created_at           │
└──────────┬───────────┘
           │ 1
           │
           │ N
┌──────────▼───────────┐
│ cards                │
├──────────────────────┤
│ id            PK     │
│ card_number  UNIQUE  │◄──── présenté en QR code / NFC
│ user_id       FK     │
│ balance              │◄──── ⭐ LE SOLDE — source de vérité
│ status               │◄──── ACTIVE | BLOCKED
│ created_at           │
└──────────┬───────────┘
           │ 1
           │
           │ N
┌──────────▼───────────┐
│ card_transactions    │
├──────────────────────┤
│ id            PK     │
│ card_id       FK     │
│ type                 │◄──── CREDIT | DEBIT
│ amount               │
│ balance_after        │◄──── rend l'historique auditable
│ reference    UNIQUE  │◄──── ⭐ garantit l'idempotence
│ label                │
│ created_at           │
└──────────────────────┘
```

### Contraintes portées par la base

Elles sont volontairement placées en base, et pas seulement dans le code : même un
défaut applicatif ne peut pas corrompre les données.

| Contrainte | Effet |
|---|---|
| `ck_cards_balance CHECK (balance >= 0)` | Un solde ne peut jamais devenir négatif |
| `uk_transactions_reference UNIQUE` | Un même paiement ne peut pas être appliqué deux fois |
| `ck_transactions_amount CHECK (amount > 0)` | Pas de mouvement nul ou négatif |
| `ck_users_role CHECK (role IN (...))` | Pas de rôle inconnu |
| `uk_users_email UNIQUE` | Pas de doublon d'identifiant de connexion |

### Pourquoi pas de table `roles` ?

La plateforme comporte deux rôles, connus à l'avance et non administrables par
l'utilisateur. Une table de référence et sa table de jointure ajouteraient deux
tables, deux jointures et zéro souplesse réelle. Une colonne contrainte est le choix
proportionné.

---

## 4. Sécurité

### 4.1 Mots de passe

Hachés avec **BCrypt** (force par défaut, 10 tours). La valeur en clair n'est jamais
stockée ni journalisée. Le DTO `UserResponse` n'expose jamais le champ `password` :
c'est la raison d'être des DTO, qui évitent de sérialiser directement les entités JPA.

### 4.2 Authentification par JWT

```
1. POST /api/auth/login  ──►  vérification BCrypt  ──►  jeton signé HS256
2. Requête suivante      ──►  Authorization: Bearer <jeton>
3. JwtAuthenticationFilter vérifie signature + émetteur + expiration
4. L'utilisateur est placé dans le SecurityContext, sans accès à la base
```

Le service est **sans session** (`SessionCreationPolicy.STATELESS`) : aucun état
d'authentification n'est conservé entre deux requêtes. On peut donc démarrer plusieurs
instances du service sans partage de session.

Le secret HS256 est **partagé par les trois microservices**. Chacun valide les jetons
seul, sans appel réseau au User Service : l'authentification ne crée aucune dépendance
à l'exécution entre les services.

### 4.3 Autorisation

Deux niveaux complémentaires :

1. **Par route** (`SecurityConfig`) — seuls `/api/auth/login`, Swagger et
   `/actuator/health` sont ouverts ; tout le reste exige un jeton valide.
2. **Par méthode** (`@PreAuthorize("hasRole('ADMIN')")`) — administration des
   utilisateurs, opérations de crédit et de débit, tableau de bord.

S'y ajoute un **contrôle de propriété** : un passager ne peut consulter que ses propres
cartes. La vérification est faite dans `CardService.verifierAcces()`, car elle dépend
de la donnée elle-même et non du seul rôle.

### 4.4 Choix de sécurité assumés

| Décision | Justification |
|---|---|
| Message d'erreur identique pour « compte inconnu » et « mot de passe faux » | Sinon l'API permettrait d'énumérer les adresses enregistrées |
| Pas de *refresh token* | Une validité de 24 h suffit à la démonstration ; un mécanisme de renouvellement ajouterait du code sans valeur pour le jury |
| Pas de liste de révocation | Même raison : la révocation immédiate d'un jeton exigerait un état partagé entre services, ce qui contredirait le choix « sans session » |
| Numéro de carte tiré avec `SecureRandom` | Un numéro prévisible permettrait de fabriquer le QR code d'un autre passager |
| CORS ouvert | Le frontend Angular et l'API Gateway sont sur d'autres origines ; en production, la liste serait restreinte |

---

## 5. Le débit : l'opération la plus sensible

C'est le cœur du service, et la question la plus probable du jury.

```java
@Transactional
public WalletOperationResponse debiter(String numeroCarte, WalletOperationRequest demande) {

    // 1. L'opération a-t-elle déjà été appliquée ? (rejeu réseau)
    CardTransaction dejaTraite = rechercherOperationDejaTraitee(numeroCarte, demande);
    if (dejaTraite != null) {
        return WalletOperationResponse.depuis(dejaTraite, true);
    }

    // 2. Verrou d'écriture sur la ligne : SELECT ... FOR UPDATE
    Card carte = chercherPourMiseAJour(numeroCarte);

    // 3. La carte est-elle utilisable ?
    if (!carte.estActive()) throw ApiException.conflit(...);        // 409

    // 4. Le solde suffit-il ?
    if (!carte.soldeSuffisantPour(demande.amount()))
        throw ApiException.soldeInsuffisant(...);                   // 402

    // 5. Application du mouvement et écriture de l'historique
    carte.setBalance(carte.getBalance().subtract(demande.amount()));
    return WalletOperationResponse.depuis(enregistrer(...), false);
}
```

### Trois protections superposées

| Risque | Protection |
|---|---|
| **Accès concurrent** — deux bus valident la même carte en même temps | Verrou pessimiste `SELECT ... FOR UPDATE` : la seconde transaction attend la première. Sans lui, les deux liraient le même solde de départ et un débit serait perdu. |
| **Rejeu** — le Payment Service répète son appel après un timeout | Contrainte d'unicité sur `reference` : le second appel retourne le résultat du premier avec `alreadyProcessed: true`. |
| **Solde négatif** — défaut applicatif | Contrainte `CHECK (balance >= 0)` en base : la transaction est rejetée. |

### Montants en `BigDecimal`

Jamais `double` ni `float` : en virgule flottante, `0.1 + 0.2 != 0.3`. Sur des montants
financiers, l'erreur s'accumule. La colonne est un `NUMERIC(12,2)`.

---

## 6. Gestion des erreurs

Toutes les erreurs sortent au format **RFC 7807 (`ProblemDetail`)**, pris en charge
nativement par Spring Boot 3. Un seul `@RestControllerAdvice` centralise la traduction ;
aucune hiérarchie d'exceptions n'a été créée, une classe `ApiException` avec des
fabriques statiques suffit.

```json
{
  "type": "about:blank",
  "title": "Solde insuffisant",
  "status": 402,
  "detail": "Solde insuffisant : la carte IPM202600000001 dispose de 150.00 FCFA, le trajet coute 200 FCFA.",
  "instance": "/api/cards/IPM202600000001/debit",
  "timestamp": "2026-08-05T19:48:32.858"
}
```

Cas particulier traité explicitement : les erreurs levées par Spring Security dans la
chaîne de filtres se produisent **avant** d'atteindre les contrôleurs. La classe
`EcrivainErreurJson` garantit que les réponses 401 et 403 conservent malgré tout le
même format que toutes les autres.

| Code | Quand |
|---|---|
| `400` | Validation Bean Validation ; le détail liste les champs fautifs |
| `401` | Jeton absent, invalide ou expiré ; identifiants refusés |
| `402` | Solde insuffisant |
| `403` | Rôle insuffisant, ou carte appartenant à un autre passager |
| `404` | Utilisateur ou carte inexistant |
| `409` | Adresse déjà utilisée, carte bloquée, référence déjà employée |
| `500` | Erreur imprévue ; la trace part dans les journaux, jamais dans la réponse |

---

## 7. Base de données : une base, trois schémas

### Le choix

```
Base ipm_transport
├── schéma user_service        ← Groupe 1
├── schéma transport_service   ← Groupe 2
└── schéma payment_service     ← Groupe 3
```

Chaque service possède son schéma et **n'accède jamais aux tables des autres**. Les
échanges passent uniquement par les API REST.

### Le compromis, à savoir défendre

| Avantages | Inconvénients assumés |
|---|---|
| Une seule instance à démarrer, à sauvegarder, à dockeriser | Isolation logique, non physique : rien n'empêcherait *techniquement* une requête inter-schémas |
| Isolation logique réelle et suffisante pour la démonstration | Une panne de la base affecte les trois services |
| Configuration d'intégration divisée par trois | Un service ne peut pas changer de moteur de base indépendamment |

**Réponse au jury** : « Le principe *database per service* vise à empêcher le couplage
par la donnée. Ce que nous garantissons ici, c'est la propriété exclusive : chaque
service ne lit et n'écrit que son schéma, et aucune requête ne traverse les schémas. Le
passage à trois bases distinctes se ferait en changeant une URL de connexion par
service, sans toucher au code. Sur un hackathon, la complexité d'exploitation
supplémentaire n'apportait aucune garantie de plus. »

---

## 8. Organisation du code

```
sn.ipm.userservice
├── domain/       Entités JPA + énumérations (User, Card, CardTransaction)
├── repository/   Interfaces Spring Data
├── dto/          Records d'entrée et de sortie, avec Bean Validation
├── service/      Règles métier (AuthService, UserService, CardService, StatsService)
├── security/     JwtService, filtre, SecurityConfig
├── web/          Contrôleurs REST
├── exception/    ApiException + GlobalExceptionHandler
└── config/       Configuration OpenAPI
```

Architecture **en couches classique**, volontairement. Une architecture hexagonale
ajouterait des ports, des adaptateurs et des interfaces à implémentation unique pour un
service dont le métier tient en trois entités.

Principes suivis :

- **pas d'interface à implémentation unique** — `CardService` est une classe, pas une
  interface `CardService` + une classe `CardServiceImpl` ;
- **pas de mapper manuel** — les conversions sont des méthodes statiques `depuis()` sur
  les records ;
- **pas de validateur maison** — Bean Validation couvre tous les cas ;
- **pas d'abstraction spéculative** — rien n'est ajouté « au cas où ».

---

## 9. Ce qui a été volontairement écarté

| Écarté | Pourquoi |
|---|---|
| Service discovery (Eureka, Consul) | Trois services aux adresses connues et fixes. Un annuaire résout un problème d'échelle qui n'existe pas ici. |
| Config server centralisé | Trois fichiers `application.yml` suffisent. |
| Circuit breakers, *retry* | Le User Service n'appelle aucun autre service : il n'a aucune panne distante à absorber. |
| Broker de messages (Kafka, RabbitMQ) | Le débit doit être **synchrone** : le passager doit être accepté ou refusé immédiatement. Un message asynchrone serait le mauvais outil. |
| CQRS, event sourcing, saga | Complexité sans contrepartie sur trois entités. |
| Refresh token | Validité de 24 h suffisante pour la démonstration. |

---

## 10. Limites assumées

À énoncer soi-même devant le jury plutôt que de les laisser découvrir :

1. **Le paiement Wave est simulé** — le cahier des charges le prévoit explicitement.
   Aucune passerelle réelle n'est appelée.
2. **Une base partagée par schémas**, et non une base par service (voir § 7).
3. **Pas de révocation de jeton** : un jeton volé reste valable jusqu'à son expiration.
   Le correctif serait une liste de révocation partagée — c'est un compromis conscient
   entre sécurité et absence d'état partagé.
4. **Le compte de service du Payment Service a le rôle `ADMIN`.** Un rôle `SERVICE`
   dédié, limité aux seules opérations de crédit et de débit, serait plus fin.
5. **Pas de frontend Angular côté Groupe 1** : il n'est pas dans la liste des livrables
   du sujet, et Swagger UI joue le rôle de console d'administration pour la
   démonstration.
6. **Pas de chiffrement des données au repos** ni de journal d'audit détaillé : hors
   périmètre d'un hackathon.

---

## 11. Tests

| Type | Nombre | Commande |
|---|---|---|
| Tests automatisés (JUnit + MockMvc) | 20 | `./mvnw test` |
| Tests d'API de bout en bout (curl) | 31 | `./tests-api.sh` |

Les tests automatisés tournent sur une base séparée (`ipm_transport_test`) et sont
annotés `@Transactional` : chaque test est annulé à la fin, ils sont donc rejouables
indéfiniment sans réinitialisation.

`UserServiceApplicationTests` mérite une mention : en démarrant le contexte avec
`ddl-auto: validate`, il vérifie que **les entités Java et le schéma SQL sont
rigoureusement alignés**. Toute divergence fait échouer le test.
