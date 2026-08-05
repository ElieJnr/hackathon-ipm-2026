# Présentation PowerPoint — plan et contenu des diapositives

**14 diapositives · 10 à 12 minutes de présentation + 8 minutes de démonstration.**

Chaque diapositive indique : le titre, ce qui doit figurer **à l'écran** (peu de texte,
gros caractères), et ce que vous **dites** par-dessus.

> Règle : jamais plus de six lignes par diapositive. La diapositive appuie le propos,
> elle ne le remplace pas.

---

## Diapositive 1 — Page de titre

**À l'écran**
```
        SYSTÈME INTELLIGENT DE TRANSPORT PUBLIC
              ET DE PAIEMENT NUMÉRIQUE

                  USER SERVICE
                    Groupe 1

     Gestion des utilisateurs, des cartes de transport
            et du portefeuille électronique

        Hackathon Académique IPM 2026
        [Noms des 4 membres du groupe]
```

---

## Diapositive 2 — Notre mission en une phrase

**À l'écran**
> **Le service qui sait qui vous êtes, ce que vous possédez, et combien il vous reste.**

- Utilisateurs et rôles
- Cartes de transport
- **Le solde** ⭐

**À dire** : « Notre microservice répond à trois questions : qui est le passager, quelle
carte possède-t-il, et combien d'argent reste-t-il dessus. Cette troisième question est
la plus importante de la plateforme, et j'y reviendrai. »

---

## Diapositive 3 — Place dans l'architecture

**À l'écran** — le schéma (reprendre celui de `documentation-technique.md`)

```
   Angular  ──►  API Gateway  ──►  ┌── USER SERVICE  ⭐ solde
                                   ├── Transport Service
                                   └── Payment Service

   Payment Service ──── crédit / débit ────► USER SERVICE
```

**À dire** : « Une caractéristique importante : le User Service **n'appelle aucun autre
microservice**. La dépendance est à sens unique, ce sont les autres qui nous appellent.
C'est ce qui nous a permis de développer et de démontrer sans attendre les autres
groupes. »

---

## Diapositive 4 — La décision structurante : qui détient le solde ?

**À l'écran**
```
  Cahier des charges :
     Groupe 1  →  « portefeuille électronique (solde) »
     Groupe 3  →  « recharge », « paiement automatique »

  ⚠️  Deux services, un même solde  =  divergence garantie

  NOTRE RÈGLE
     Le solde vit chez nous, et nulle part ailleurs.
     Le Payment Service l'appelle, il ne le duplique pas.
```

**À dire** : « C'est l'ambiguïté la plus dangereuse du sujet, et nous l'avons tranchée
avant d'écrire la première ligne de code. Une source de vérité unique, un seul service
autorisé à écrire le solde. »

> 💡 **C'est la diapositive la plus importante de votre présentation.** Elle montre que
> vous avez lu le sujet de façon critique.

---

## Diapositive 5 — Pile technique

**À l'écran** — un tableau court

| | |
|---|---|
| Java 21 · Spring Boot 3.5 · Maven | imposés par le sujet |
| Spring Security · JWT HS256 | authentification |
| Spring Data JPA · PostgreSQL 16 | persistance |
| Flyway | scripts SQL versionnés |
| springdoc-openapi | Swagger |
| Docker Compose | déploiement |

**À dire** : « Rien d'exotique. Nous nous sommes tenus à la pile imposée et aux
capacités natives de Spring Boot. »

---

## Diapositive 6 — Modèle de données

**À l'écran** — le schéma des trois tables (`users` → `cards` → `card_transactions`),
avec les contraintes mises en valeur :

```
  balance  >= 0        ← contrainte en base
  reference UNIQUE     ← garantit l'idempotence
```

**À dire** : « Trois tables. Notez que les garde-fous sont dans la base, pas seulement
dans le code : même un défaut applicatif ne peut pas rendre un solde négatif ni
appliquer deux fois le même paiement. »

---

## Diapositive 7 — Sécurité

**À l'écran**
```
  Mots de passe        BCrypt, jamais en clair
  Authentification     JWT HS256, secret partagé par les 3 services
  Sessions             aucune — service sans état
  Autorisation         par rôle (@PreAuthorize)
                       + par propriété de la donnée
```

**À dire** : « Le point clé : le secret est partagé. Chaque service vérifie les jetons
lui-même, sans nous appeler. L'authentification ne crée donc aucune dépendance à
l'exécution entre les microservices. »

---

## Diapositive 8 — Le scénario complet

**À l'écran** — les 9 étapes du sujet, avec les nôtres surlignées

```
  1. L'administrateur crée un utilisateur        ← NOUS
  2. Le système génère une carte virtuelle       ← NOUS
  3. Recharge via Wave (simulation)              ← NOUS (crédit)
  4. Le passager monte dans le bus
  5. Validation du passager (QR / NFC)              Groupe 2
  6. Transport  ──►  Payment                        Groupes 2-3
  7. Vérification du solde                       ← NOUS
  8. Débit du montant                            ← NOUS
  9. Enregistrement du trajet                       Groupe 2
```

**À dire** : « Sur les neuf étapes du scénario, cinq passent par notre service. »

---

## Diapositive 9 — Le débit : trois protections

**À l'écran**
```
  Accès concurrent   →  verrou d'écriture (SELECT … FOR UPDATE)
  Rejeu réseau       →  référence unique  →  idempotence
  Solde négatif      →  contrainte CHECK en base
```

**À dire** : « C'est l'opération la plus sensible du projet. Deux bus peuvent valider la
même carte en même temps : le verrou fait passer les opérations l'une après l'autre.
Le réseau du bus peut couper et le Payment Service rejouer son appel : l'idempotence
empêche le double débit. Et en dernier recours, la base refuse un solde négatif. »

---

## Diapositive 10 — Gestion des erreurs

**À l'écran**
```
  Format unique : RFC 7807 (ProblemDetail)

  402  solde insuffisant   →  le trajet est refusé
  404  carte inconnue      →  le trajet est refusé
  409  carte bloquée       →  le trajet est refusé
```

**À dire** : « Chaque code HTTP correspond à une décision précise du côté du Groupe 2.
C'est écrit dans le contrat d'API que nous leur avons transmis. »

---

## Diapositive 11 — Ce que nous avons volontairement écarté

**À l'écran**
```
  ✗  Eureka / Consul      3 services, adresses fixes
  ✗  Circuit breaker      nous n'appelons personne
  ✗  Kafka / RabbitMQ     le débit doit être synchrone
  ✗  Saga / CQRS          une seule écriture compte
  ✗  Refresh token        24 h suffisent à la démonstration
```

**À dire** : « Le mot "microservices" pousse à empiler des briques. Notre critère a été
constant : n'ajouter un composant que s'il résout un problème que nous avons réellement.
Un *circuit breaker* protège des pannes des services qu'on appelle — nous n'appelons
personne. »

> 💡 Cette diapositive **désamorce** la question « où est votre service discovery ? ».

---

## Diapositive 12 — Qualité : tests et documentation

**À l'écran**
```
  20  tests automatisés (JUnit + MockMvc)
  31  tests d'API de bout en bout (script)
  11  routes documentées dans Swagger

  ddl-auto: validate  →  le service refuse de démarrer
                         si le code et le SQL divergent
```

**À dire** : « Tout ce que nous montrons est rejouable en vingt secondes. »

---

## Diapositive 13 — Bonus livrés

**À l'écran**
```
  ✓  Tableau de bord statistique     GET /api/stats
  ✓  Déploiement Docker              docker compose up

     image sans Maven ni sources · ne tourne pas en root
     sondes de santé sur les deux conteneurs
```

---

## Diapositive 14 — Limites assumées et suites

**À l'écran**
```
  LIMITES
    Paiement Wave simulé (prévu par le sujet)
    Une base, trois schémas — isolation logique, non physique
    Pas de révocation de jeton
    Compte de service trop privilégié

  AVEC PLUS DE TEMPS
    JWT en RS256  ·  rôle SERVICE restreint  ·  remboursement automatique
```

**À dire** : « Nous préférons énoncer nos limites nous-mêmes. Ce sont des choix
conscients, pas des oublis. »

> 💡 Terminer sur cette diapositive **inspire confiance**. Un groupe qui connaît ses
> limites maîtrise son projet.

---

## Après la présentation → démonstration

Enchaîner directement sur [`guide-demonstration.md`](guide-demonstration.md).

---

## Conseils de forme

| | |
|---|---|
| **Répartition** | 4 membres × 3 à 4 diapositives chacun. Répétez les transitions, c'est là qu'on perd le jury. |
| **Ne lisez pas** vos diapositives | Le jury lit plus vite que vous. Vous ajoutez le commentaire. |
| **Chiffres à connaître par cœur** | 3 tables · 11 routes · 51 tests · 2 bonus · 7 fonctionnalités |
| **Si une question vous échappe** | « Je n'ai pas la réponse précise, mais voici comment je la chercherais… » — bien mieux qu'une improvisation |
| **Ne dites jamais** | « tout fonctionne parfaitement » — le jury cherchera la faille, et il la trouvera |
