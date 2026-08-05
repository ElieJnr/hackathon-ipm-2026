# Contrats d'API du User Service

> **Document à transmettre aux groupes 2 (Transport) et 3 (Payment).**
> Il décrit tout ce dont ils ont besoin pour s'intégrer au User Service, sans avoir à
> lire son code.

- **URL de base** : `http://localhost:8081`
- **Swagger** : <http://localhost:8081/swagger-ui.html>
- **Format d'échange** : JSON, UTF-8
- **Format des dates** : ISO-8601 (`2026-08-05T19:48:32.824`)
- **Montants** : nombres décimaux, en francs CFA, deux décimales maximum

---

## 1. Le point le plus important : le secret JWT

Les trois microservices partagent **le même secret HMAC**. Chacun vérifie la signature
des jetons **localement**, sans appeler le User Service. Il n'existe donc aucune
dépendance à l'exécution entre les services pour l'authentification.

```
Secret   : ipm-hackathon-2026-secret-partage-entre-les-trois-microservices
Algo     : HS256
Émetteur : ipm-2026
Validité : 24 heures
```

Le secret se surcharge par la variable d'environnement `IPM_JWT_SECRET`. **Les trois
services doivent utiliser exactement la même valeur**, sinon toutes les requêtes seront
rejetées en 401.

### Contenu du jeton

```json
{
  "sub":   "3",                    // identifiant de l'utilisateur
  "email": "moussa.diop@ipm.sn",
  "role":  "PASSENGER",            // ADMIN ou PASSENGER
  "iss":   "ipm-2026",
  "iat":   1785000000,
  "exp":   1785086400
}
```

### Obtenir un jeton

```http
POST /api/auth/login
Content-Type: application/json

{ "email": "admin@ipm.sn", "password": "Admin123!" }
```

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "type": "Bearer",
  "expiresIn": 86400,
  "user": { "id": 1, "email": "admin@ipm.sn", "role": "ADMIN", "...": "..." }
}
```

Le jeton se présente ensuite ainsi : `Authorization: Bearer <token>`.

### Compte de service du Payment Service

Un compte technique est prévu pour que le Payment Service s'authentifie sans réutiliser
le compte d'une personne :

```
payment-service@ipm.sn / Service123!   (rôle ADMIN)
```

---

## 2. Les deux opérations qui vous concernent

### 2.1 Créditer une carte — recharge

Appelée par le **Payment Service** après une recharge Wave (simulation).

```http
POST /api/cards/{cardNumber}/credit
Authorization: Bearer <jeton d'un compte ADMIN>
Content-Type: application/json

{
  "amount": 5000,
  "reference": "WAVE-2026-000123",
  "label": "Recharge Wave (simulation)"
}
```

**Réponse `200 OK`**

```json
{
  "cardNumber": "IPM202600000001",
  "type": "CREDIT",
  "amount": 5000.00,
  "newBalance": 12000.00,
  "transactionId": 42,
  "reference": "WAVE-2026-000123",
  "alreadyProcessed": false,
  "executedAt": "2026-08-05T19:48:32.824"
}
```

### 2.2 Débiter une carte — paiement d'un trajet

Appelée par le **Payment Service** lorsque le **Transport Service** valide un passager
(étapes 6 à 8 du scénario).

```http
POST /api/cards/{cardNumber}/debit
Authorization: Bearer <jeton d'un compte ADMIN>
Content-Type: application/json

{
  "amount": 200,
  "reference": "TRIP-2026-000042",
  "label": "Trajet ligne 1 - Dakar / Guediawaye"
}
```

**Réponse `200 OK`** : même format que le crédit, avec `"type": "DEBIT"`.

---

## 3. Codes d'erreur — ce que vous devez en faire

Toutes les erreurs sortent au format **RFC 7807** :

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

| Code | Signification | Décision attendue de votre côté |
|---|---|---|
| `200` | Opération appliquée | Le trajet est autorisé, enregistrez-le |
| `400` | Montant ou référence invalide | Corrigez votre appel — le champ fautif est dans `errors` |
| `401` | Jeton absent, invalide ou expiré | Reconnectez le compte de service |
| `402` | **Solde insuffisant** | **Refusez le passager** — affichez « solde insuffisant » |
| `403` | Le jeton n'a pas le rôle `ADMIN` | Utilisez le compte de service |
| `404` | Numéro de carte inconnu | **Refusez le passager** — carte non reconnue |
| `409` | Carte bloquée, ou référence déjà utilisée sur une autre carte | **Refusez le passager** |
| `500` | Erreur interne | Réessayez ; le rejeu est sans danger (voir § 4) |

---

## 4. Idempotence — à lire avant d'implémenter les rejeux

Le champ `reference` est **unique en base**. Si vous envoyez deux fois la même
référence :

- le solde n'est modifié **qu'une seule fois** ;
- la réponse reste `200 OK` ;
- le champ `alreadyProcessed` passe à `true`.

Vous pouvez donc **rejouer un appel en toute sécurité** après un timeout réseau, sans
risque de double débit.

**En conséquence, utilisez une référence réellement unique et porteuse de sens :**

| Appelant | Référence recommandée |
|---|---|
| Payment Service — recharge | `WAVE-<id de la recharge>` |
| Payment Service — trajet | `TRIP-<id du trajet>` |

⚠️ N'utilisez **jamais** une référence aléatoire régénérée à chaque tentative : vous
perdriez la protection contre les doubles débits.

---

## 5. Consulter une carte

```http
GET /api/cards/{cardNumber}
Authorization: Bearer <jeton>
```

```json
{
  "id": 1,
  "cardNumber": "IPM202600000001",
  "balance": 5000.00,
  "status": "ACTIVE",
  "ownerId": 3,
  "ownerName": "Moussa Diop",
  "createdAt": "2026-08-05T19:44:30.530"
}
```

`status` vaut `ACTIVE` ou `BLOCKED`. Un administrateur voit toutes les cartes ; un
passager ne voit que les siennes (`403` sinon).

> **Vérifier le solde avant de débiter n'est pas nécessaire.** L'appel à `/debit` fait
> lui-même la vérification et renvoie `402` si le solde est insuffisant. Enchaîner
> « lire le solde puis débiter » introduirait au contraire un risque d'incohérence entre
> les deux appels.

---

## 6. Format du numéro de carte

```
IPM + année + 8 chiffres        exemple : IPM202600000001
```

15 caractères, généré par le User Service à la création du passager. C'est **cette
valeur** que le Transport Service doit encoder dans le QR code ou la carte NFC, et
transmettre au Payment Service lors de la validation.

---

## 7. Autres routes disponibles

| Méthode | Route | Rôle requis | Description |
|---|---|---|---|
| `POST` | `/api/auth/login` | — | Obtenir un jeton |
| `GET` | `/api/auth/me` | authentifié | Profil du porteur du jeton |
| `POST` | `/api/users` | ADMIN | Créer un utilisateur **et sa carte** |
| `GET` | `/api/users` | ADMIN | Liste paginée |
| `GET` | `/api/users/{id}` | ADMIN | Consulter un utilisateur |
| `PUT` | `/api/users/{id}` | ADMIN | Modifier un utilisateur ou son rôle |
| `DELETE` | `/api/users/{id}` | ADMIN | Désactiver (suppression logique) |
| `GET` | `/api/cards/me` | authentifié | Ses propres cartes |
| `GET` | `/api/cards/{numero}` | propriétaire ou ADMIN | Carte et solde |
| `GET` | `/api/cards/{numero}/transactions` | propriétaire ou ADMIN | Historique paginé |
| `POST` | `/api/cards/{numero}/credit` | ADMIN | **Recharge** |
| `POST` | `/api/cards/{numero}/debit` | ADMIN | **Débit d'un trajet** |
| `PATCH` | `/api/cards/{numero}/status` | ADMIN | Bloquer / débloquer |
| `GET` | `/api/stats` | ADMIN | Indicateurs du tableau de bord |
| `GET` | `/actuator/health` | — | Sonde de disponibilité |

Pagination : paramètres `page` (à partir de 0), `size`, `sort`. Réponse :

```json
{ "content": [ ... ], "page": 0, "size": 20, "totalElements": 42, "totalPages": 3 }
```

---

## 8. Exemple complet en curl

```bash
# 1. Le Payment Service s'authentifie
TOKEN=$(curl -s -X POST http://localhost:8081/api/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"payment-service@ipm.sn","password":"Service123!"}' \
  | python3 -c "import json,sys;print(json.load(sys.stdin)['token'])")

# 2. Recharge de la carte après un paiement Wave
curl -X POST http://localhost:8081/api/cards/IPM202600000001/credit \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"amount":5000,"reference":"WAVE-000123","label":"Recharge Wave"}'

# 3. Débit lors de la validation d'un passager
curl -X POST http://localhost:8081/api/cards/IPM202600000001/debit \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -d '{"amount":200,"reference":"TRIP-000042","label":"Trajet ligne 1"}'
```

---

## 9. Ce que le User Service **ne fait pas**

Pour éviter les malentendus d'intégration :

- il **ne calcule pas** les tarifs — le montant est fourni par l'appelant ;
- il **ne connaît pas** les lignes, les bus ni les arrêts ;
- il **n'enregistre pas** les trajets — il n'enregistre que les mouvements du portefeuille ;
- il **n'appelle aucun autre microservice** : la dépendance est à sens unique.
