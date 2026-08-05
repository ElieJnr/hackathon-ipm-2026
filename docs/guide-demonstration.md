# Guide de démonstration devant le jury

**Durée visée : 8 minutes de démonstration.** Chaque étape indique ce que vous faites,
ce que vous dites, et ce qu'il faut montrer à l'écran.

---

## Avec quoi démontrer : Postman **et** Swagger

Les deux, mais pour des raisons différentes — et dans cet ordre :

| Outil | Rôle | Durée |
|---|---|---|
| **Swagger** | Montrer que la documentation des API existe : c'est un **livrable noté**. On l'ouvre, on fait défiler les 11 routes, on n'y exécute rien. | 30 secondes |
| **Postman** | Dérouler toute la démonstration. Les requêtes sont pré-remplies et le jeton est capturé automatiquement : **aucun copier-coller**, donc aucune faute de frappe possible devant le jury. | le reste |

### Importer la collection (une seule fois)

`user-service/IPM-User-Service.postman_collection.json`

Dans Postman : **Import** → glisser le fichier → **Import**. C'est tout, il n'y a pas
d'environnement à configurer, les variables sont dans la collection.

### Comment elle fonctionne

- Les 6 dossiers sont **dans l'ordre exact de la démonstration** : il suffit de
  descendre.
- « Se connecter en administrateur » enregistre le jeton dans `{{token}}` ; toutes les
  requêtes suivantes s'authentifient seules.
- « Créer un utilisateur » mémorise le numéro de carte dans `{{cardNumber}}` : vous
  n'avez **jamais** à recopier un numéro de carte.
- Chaque requête vérifie son code HTTP attendu. L'onglet **Test Results** affiche
  `PASS` en vert — y compris sur les erreurs volontaires (402, 404, 409). C'est très
  parlant devant un jury : même les cas d'échec sont testés.

> Si Postman ne démarre pas le jour J, le plan de secours reste `./tests-api.sh`, qui
> déroule le même scénario en 20 secondes dans un terminal.

---

## Avant d'entrer dans la salle — 10 minutes avant

```bash
cd ~/ipm/ipm-transport

# 1. Repartir d'une base propre : la démonstration doit être reproductible
docker compose down -v
docker compose up -d

# 2. Attendre que tout soit "healthy"
docker compose ps

# 3. Vérification à blanc — ne jamais entrer en salle sans l'avoir fait
curl http://localhost:8081/actuator/health
./user-service/tests-api.sh
```

### Checklist matérielle

- [ ] Les deux conteneurs affichent `healthy`
- [ ] Swagger s'ouvre sur <http://localhost:8081/swagger-ui.html>
- [ ] **Zoom du navigateur à 150 %** — le jury lit de loin
- [ ] Onglets ouverts **dans cet ordre** : Swagger · terminal · `docs/contrats-api.md`
- [ ] Notifications système coupées
- [ ] Terminal en police large, fond clair

> **Plan de secours** : si le réseau ou Docker pose problème, la démonstration se fait
> intégralement avec `./tests-api.sh`, qui déroule le même scénario en 20 secondes.

---

## Minute 0:00 — 0:45 · Le cadrage

> « J'ai développé le **User Service**, le microservice qui gère les
> utilisateurs, leurs cartes de transport et leur portefeuille électronique.
>
> Un point important pour comprendre l'architecture : **c'est mon service qui détient
> le solde des cartes**. Le cahier des charges attribue le portefeuille au Groupe 1 et
> les paiements au Groupe 3 — j'ai donc fixé une règle claire dès le départ : le
> solde vit à un seul endroit, dans mon service, et le Payment Service le fait évoluer en
> appelant mes API. Sans cette règle, deux services auraient stocké le même solde et
> ils auraient divergé. »

**À l'écran** : le schéma d'architecture de la présentation.

---

## Minute 0:45 — 1:30 · Le service tourne, et il est documenté

**Faire** : afficher `docker compose ps`, puis ouvrir Swagger.

> « Toute la plateforme démarre avec une seule commande : `docker compose up`. La base
> PostgreSQL et le microservice montent ensemble, avec une sonde de santé sur chacun.
>
> Voici la documentation de mes API, générée automatiquement par OpenAPI. Onze routes,
> réparties en quatre groupes : authentification, utilisateurs, cartes et portefeuille,
> et le tableau de bord. »

**À montrer** : faire défiler lentement la liste des routes dans Swagger.

---

## Minute 1:30 — 2:30 · Étape 1 et 2 : l'administrateur crée un utilisateur

**Faire** : dans Swagger, `POST /api/auth/login` avec :

```json
{ "email": "admin@ipm.sn", "password": "Admin123!" }
```

Copier le `token`, cliquer sur **Authorize**, coller.

> « Je me connecte en administrateur. Le service me renvoie un jeton JWT valable
> 24 heures. Ce jeton est signé avec un secret **partagé par les trois microservices** :
> le Transport Service et le Payment Service peuvent le vérifier eux-mêmes, sans jamais
> m'appeler. C'est ce qui fait qu'il n'y a aucune dépendance à l'exécution entre les trois
> services pour l'authentification. »

**Faire** : `POST /api/users`

```json
{
  "firstName": "Fatou",
  "lastName": "Sarr",
  "email": "fatou.sarr@ipm.sn",
  "phone": "+221771234567",
  "password": "Passer123!"
}
```

> « L'administrateur crée un utilisateur — c'est l'étape 1 du scénario. Et vous voyez
> que la réponse contient déjà **une carte de transport** avec un solde de zéro : c'est
> l'étape 2. J'ai fusionné les deux dans un seul appel, dans une seule transaction.
> Un passager ne peut donc pas exister sans son moyen de paiement. »

**À montrer du doigt** : le champ `card.cardNumber` et `card.balance: 0`.

> « Ce numéro de carte, c'est exactement la valeur que le Groupe 2 encodera dans le QR
> code ou la carte NFC du passager. »

**⚠️ Noter le numéro de carte affiché — il servira pour toute la suite.**

---

## Minute 2:30 — 3:15 · Étape 3 : la recharge

**Faire** : `POST /api/cards/{cardNumber}/credit`

```json
{ "amount": 5000, "reference": "WAVE-000123", "label": "Recharge Wave (simulation)" }
```

> « Le passager recharge son portefeuille via Wave. Le paiement Wave est simulé — le
> cahier des charges le prévoit explicitement. C'est le Payment Service qui appelle
> cette route après avoir encaissé, et j'applique le mouvement sur le solde.
>
> Le solde passe à 5 000 francs, et la réponse le renvoie immédiatement pour que le
> Payment Service n'ait pas besoin d'un second appel. »

---

## Minute 3:15 — 4:15 · **Le moment fort : l'idempotence**

**Faire** : relancer **exactement le même appel**, sans rien changer.

> « Maintenant, je vais faire quelque chose d'inhabituel dans une démonstration : je
> rejoue exactement le même appel.
>
> Imaginez : le réseau du bus est instable, le Payment Service n'a pas reçu ma
> réponse, il réessaie. Que se passe-t-il ? »

**Laisser une seconde, puis montrer la réponse.**

> « Le solde est resté à 5 000 francs. Il n'a **pas** été crédité deux fois. Et le champ
> `alreadyProcessed` est passé à `true`.
>
> C'est garanti par une contrainte d'unicité en base sur la référence de l'opération.
> Concrètement, le Payment Service peut rejouer n'importe quel appel sans risque de
> double débit. Sur un système qui manipule de l'argent, ce n'était pas optionnel. »

---

## Minute 4:15 — 5:15 · Étapes 5 à 9 : la validation du passager

**Faire** : `POST /api/cards/{cardNumber}/debit`

```json
{ "amount": 2000, "reference": "TRIP-000042", "label": "Trajet ligne 1 - Dakar / Guediawaye" }
```

> « Le passager monte dans le bus et présente sa carte. Le Transport Service le valide
> et demande le paiement au Payment Service, qui appelle cette route.
>
> Je vérifie dans l'ordre : la carte existe, elle est active, le solde suffit. Puis
> je débite et j'écris le mouvement dans l'historique. Solde : 3 000 francs. »

**Faire** : `GET /api/cards/{cardNumber}/transactions`

> « Et voici l'historique de la carte, demandé par le cahier des charges. Chaque ligne
> conserve le **solde après l'opération**, ce qui rend l'historique auditable : on peut
> rejouer toute la vie de la carte et vérifier les montants un par un. »

---

## Minute 5:15 — 6:15 · Les cas qui font échouer les démonstrations

> « Une démonstration où tout fonctionne ne prouve pas grand-chose. Voici ce qui se
> passe quand ça se passe mal. »

**Faire les trois appels, rapidement, en annonçant le code attendu avant chaque envoi :**

1. Débit de `999999` sur la carte → **402**
   > « Solde insuffisant. Le Groupe 2 refuse le passager. »

2. Débit sur `IPM000000000000` → **404**
   > « Carte inconnue. »

3. Débit sur `IPM202600000003` → **409**
   > « Cette carte est bloquée — perte, vol ou fraude. Je l'ai mise volontairement
   > dans le jeu de données pour pouvoir vous le montrer. »

> « Chaque code HTTP correspond à une décision précise côté Transport Service, et tous
> sont documentés dans le contrat que j'ai transmis aux deux autres groupes. »

---

## Minute 6:15 — 7:00 · La sécurité

**Faire** : se déconnecter de Swagger (**Authorize → Logout**), se reconnecter en
passager (`moussa.diop@ipm.sn` / `Passer123!`), puis :

1. `GET /api/cards/me` → **200**
   > « Le passager voit sa carte et son solde. »

2. `GET /api/users` → **403**
   > « Il ne peut pas administrer la plateforme. »

3. `GET /api/cards/IPM202600000002` (carte d'un autre) → **403**
   > « Et surtout : il ne peut pas consulter la carte d'un autre passager. Le contrôle
   > ne porte pas seulement sur le rôle, il porte sur la **propriété de la donnée**. »

---

## Minute 7:00 — 8:00 · Les tests, et la conclusion

**Faire** : lancer `./user-service/tests-api.sh` dans le terminal.

> « Pour finir : tout ce que je viens de vous montrer est automatisé. Ce script rejoue
> le scénario complet et vérifie 31 codes HTTP, cas d'erreur compris. J'ai en plus
> 20 tests JUnit qui tournent sur une base de test dédiée.
>
> C'est ce qui me permet de dire que le service est **stable** : je peux le vérifier en
> vingt secondes, à tout moment. »

**Laisser le résultat vert à l'écran pendant la conclusion.**

> « En résumé : sept fonctionnalités du cahier des charges livrées, deux bonus — le
> tableau de bord statistique et le déploiement Docker — et un contrat d'API documenté
> pour que les Groupes 2 et 3 se branchent sans me poser de question. »

---

## Aide-mémoire — à garder sous les yeux

| Élément | Valeur |
|---|---|
| Swagger | <http://localhost:8081/swagger-ui.html> |
| Administrateur | `admin@ipm.sn` / `Admin123!` |
| Passager | `moussa.diop@ipm.sn` / `Passer123!` |
| Carte active | `IPM202600000001` (5 000 FCFA) |
| Carte bloquée | `IPM202600000003` |
| Carte inconnue | `IPM000000000000` |
| Relancer à zéro | `docker compose down -v && docker compose up -d` |

### Si quelque chose casse en direct

| Problème | Réaction |
|---|---|
| Swagger ne répond plus | Basculer sur le terminal et lancer `./tests-api.sh` — même scénario, 20 secondes |
| Jeton expiré (401) | Se reconnecter ; expliquer que c'est la validité de 24 h qui a expiré |
| Conteneur arrêté | `docker compose up -d` ; pendant le redémarrage, commenter l'architecture |
| Erreur inattendue | Ne pas s'excuser en boucle. Dire : « je note, on regarde après », et continuer |
