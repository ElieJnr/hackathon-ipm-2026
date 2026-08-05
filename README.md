# Hackathon Académique IPM 2026 — User Service (Groupe 1)

Microservice de **gestion des utilisateurs, des cartes de transport et du portefeuille
électronique** de la plateforme de transport public intelligent.

> Projet réalisé dans le cadre du Hackathon Académique IPM 2026 — *Conception et
> Développement d'un Système Intelligent de Transport Public et de Paiement Numérique*.

---

## 1. Ce que fait ce service

| Fonctionnalité du cahier des charges | État | Où |
|---|---|---|
| Authentification (JWT) | ✅ | `POST /api/auth/login` |
| Gestion des utilisateurs | ✅ | `/api/users` |
| Gestion des rôles | ✅ | `ADMIN` / `PASSENGER`, portés par le jeton |
| Création des cartes de transport | ✅ | générée automatiquement à la création d'un passager |
| Gestion du portefeuille (solde) | ✅ | `/api/cards/{numero}/credit` et `/debit` |
| Consultation du profil | ✅ | `GET /api/auth/me` |
| Historique des cartes | ✅ | `GET /api/cards/{numero}/transactions` |
| *Bonus* — tableau de bord statistique | ✅ | `GET /api/stats` |
| *Bonus* — déploiement Docker | ✅ | `docker compose up` |

**Ce service détient le solde des cartes.** C'est la source de vérité unique de la
plateforme : le Payment Service le fait évoluer en appelant les API de crédit et de
débit, il ne le duplique jamais de son côté.

---

## 2. Démarrage rapide

### Prérequis

- **JDK 21** (avec `javac` — voir l'avertissement ci-dessous)
- **Docker** et **Docker Compose**

> ⚠️ **Piège classique sur les postes Ubuntu** : le paquet `openjdk-21-jre` fournit `java`
> mais **pas** `javac`. La commande `java -version` affiche alors 21 alors que la
> compilation échoue avec `release version 21 not supported`.
>
> Vérification :
> ```bash
> java -version   # doit afficher 21
> javac -version  # doit afficher 21 lui aussi
> ```
> Si `javac` affiche une autre version, installez un vrai JDK :
> ```bash
> sudo apt install openjdk-21-jdk
> # ou, sans droits administrateur :
> mkdir -p ~/.jdks && cd ~/.jdks
> curl -L -o jdk21.tar.gz "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
> tar xzf jdk21.tar.gz && rm jdk21.tar.gz
> export JAVA_HOME=~/.jdks/jdk-21.0.12+8   # à ajouter dans ~/.bashrc ou ~/.zshrc
> ```

### Option A — tout avec Docker (recommandé pour la démonstration)

```bash
docker compose up -d
```

Base de données **et** microservice démarrent ensemble. Swagger est alors disponible sur
<http://localhost:8081/swagger-ui.html>.

### Option B — base dans Docker, service en local (recommandé pour développer)

```bash
docker compose up -d postgres          # PostgreSQL sur le port 5433
cd user-service
./mvnw spring-boot:run
```

### Vérifier que tout fonctionne

```bash
curl http://localhost:8081/actuator/health      # {"status":"UP"}
./user-service/tests-api.sh                     # 31 tests de bout en bout
```

---

## 3. Comptes de démonstration

> ⚠️ **Ces identifiants sont fictifs et publics à dessein.** Ils n'existent que dans la
> base PostgreSQL locale du projet, recréée de zéro à chaque `docker compose down -v`.
> Aucun de ces comptes ne correspond à une personne ni à un système réel, et aucun
> n'est accessible depuis Internet. Ils figurent dans ce dépôt parce que le jury et les
> autres groupes doivent pouvoir se connecter pour tester les API.
>
> Les seuls paramètres qui seraient sensibles en production — le secret JWT et le mot de
> passe de la base — sont déjà externalisés en variables d'environnement
> (`IPM_JWT_SECRET`, `SPRING_DATASOURCE_PASSWORD`) : les valeurs présentes dans le code
> ne sont que des valeurs par défaut de développement.

Créés automatiquement par le script SQL `V2__jeu_de_donnees_demonstration.sql`.

| Adresse | Mot de passe | Rôle | Carte |
|---|---|---|---|
| `admin@ipm.sn` | `Admin123!` | ADMIN | — |
| `payment-service@ipm.sn` | `Service123!` | ADMIN | compte technique du Payment Service |
| `moussa.diop@ipm.sn` | `Passer123!` | PASSENGER | `IPM202600000001` — 5 000 FCFA |
| `awa.ndiaye@ipm.sn` | `Passer123!` | PASSENGER | `IPM202600000002` — 1 500 FCFA |
| `ibrahima.fall@ipm.sn` | `Passer123!` | PASSENGER | `IPM202600000003` — **bloquée** |

La carte bloquée existe volontairement : elle permet de démontrer le refus d'un trajet
devant le jury.

---

## 4. Structure du dépôt

```
ipm-transport/
├── docker-compose.yml              PostgreSQL + User Service
├── docker/postgres/init.sql        Création des 3 schémas (un par microservice)
├── docs/
│   ├── documentation-technique.md  Architecture, modèle de données, sécurité
│   ├── contrats-api.md             ⭐ À transmettre aux groupes 2 et 3
│   ├── guide-demonstration.md      Parcours minuté pour le jury
│   ├── questions-jury.md           Questions probables et réponses
│   └── presentation.md             Plan des diapositives
└── user-service/
    ├── Dockerfile
    ├── tests-api.sh                31 tests d'API en ligne de commande
    ├── IPM-User-Service.postman_collection.json   26 requêtes prêtes à l'emploi
    └── src/
        ├── main/java/sn/ipm/userservice/
        │   ├── domain/             Entités JPA
        │   ├── repository/         Accès aux données
        │   ├── dto/                Contrats d'entrée/sortie (records)
        │   ├── service/            Règles métier
        │   ├── security/           JWT, filtre, configuration Spring Security
        │   ├── web/                Contrôleurs REST
        │   ├── exception/          Gestion centralisée des erreurs
        │   └── config/             OpenAPI / Swagger
        ├── main/resources/db/migration/   Scripts SQL (Flyway)
        └── test/java/                     20 tests automatisés
```

---

## 5. Documentation des API

Swagger UI : <http://localhost:8081/swagger-ui.html>
Spécification OpenAPI : <http://localhost:8081/v3/api-docs>

Pour tester une route protégée dans Swagger :
1. `POST /api/auth/login` avec `admin@ipm.sn` / `Admin123!`
2. copier la valeur de `token`
3. cliquer sur **Authorize** en haut à droite et coller le jeton.

---

## 6. Tests

```bash
cd user-service

# 20 tests automatisés (JUnit + MockMvc), sur la base ipm_transport_test
./mvnw test

# 31 tests d'API contre le service démarré
./tests-api.sh
```

### Collection Postman

`user-service/IPM-User-Service.postman_collection.json` — 26 requêtes réparties en
6 dossiers, dans l'ordre du scénario du cahier des charges.

Dans Postman : **Import** → glisser le fichier. Aucun environnement à configurer.

Le jeton JWT est capturé automatiquement à la connexion et le numéro de carte créé est
mémorisé : il n'y a aucun copier-coller à faire. Chaque requête vérifie son code HTTP
attendu, y compris les cas d'erreur volontaires (402, 404, 409).

La collection est exécutable sans interface graphique :

```bash
npx newman run user-service/IPM-User-Service.postman_collection.json
```

---

## 7. Choix techniques

Les décisions d'architecture, leurs justifications et leurs limites assumées sont
détaillées dans [`docs/documentation-technique.md`](docs/documentation-technique.md).

| Choix | Raison |
|---|---|
| Java 21, Spring Boot 3.5, Maven | Imposés par le cahier des charges |
| PostgreSQL, une base et trois schémas | Isolation logique des services sans multiplier l'infrastructure |
| Flyway | Les scripts SQL livrés sont exactement ceux qui s'exécutent |
| JWT HS256 à secret partagé | Chaque service valide les jetons seul, sans appel réseau |
| `ProblemDetail` (RFC 7807) | Format d'erreur unique et standard, natif Spring Boot 3 |
| Pas de service discovery ni de broker | Trois services connus et stables : un appel REST direct suffit |
