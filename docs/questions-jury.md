# Questions probables du jury — et vos réponses

Classées par thème. Les questions marquées 🔥 sont **les plus probables** ; celles
marquées ⚠️ sont **les plus piégeuses**.

> Règle générale : répondez en trois temps — *ce que j'ai fait*, *pourquoi*,
> *ce que j'aurais fait avec plus de temps*. Assumer une limite vaut mieux que
> l'improvisation.

---

## 1. Architecture microservices

### 🔥 « Pourquoi une seule base de données ? Ce n'est pas contraire aux microservices ? »

> « J'ai une base et **trois schémas séparés**, un par service. Chaque service ne
> lit et n'écrit que son schéma ; aucune requête ne traverse les schémas, les échanges
> passent uniquement par les API REST.
>
> Le principe *database per service* vise à empêcher le couplage par la donnée. Cette
> garantie-là, je l'ai : la propriété est exclusive. Ce que je n'ai pas, c'est
> l'isolation physique — une panne de la base affecte les trois services.
>
> Passer à trois bases se ferait en changeant une URL de connexion par service, sans
> toucher au code. Sur un projet de cette durée, la complexité d'exploitation
> supplémentaire n'apportait aucune garantie de plus. »

### ⚠️ « Où sont Eureka, la gateway, le circuit breaker ? Ce ne sont pas de vrais microservices. »

> « J'ai écarté ces briques volontairement, pas par méconnaissance.
>
> Un annuaire de services comme Eureka résout un problème d'adresses **dynamiques** :
> instances qui apparaissent et disparaissent, mise à l'échelle automatique. Ici, il y a
> trois services aux adresses fixes et connues. Un annuaire ajouterait un composant à
> déployer et à surveiller pour résoudre un problème qui n'existe pas.
>
> Un *circuit breaker* protège un service des pannes de ceux qu'il appelle. Or le User
> Service **n'appelle aucun autre microservice** — la dépendance est à sens unique. Il
> n'a aucune panne distante à absorber.
>
> Mon critère a été constant : n'ajouter un composant que s'il résout un problème que
> j'ai réellement. »

### « Pourquoi pas Kafka ou RabbitMQ entre les services ? »

> « Parce que le débit doit être **synchrone**. Quand un passager présente sa carte, le
> système doit répondre immédiatement : accepté ou refusé. Il ne peut pas monter dans le
> bus en attendant qu'un message soit consommé.
>
> Un broker serait pertinent pour ce qui peut attendre — l'envoi d'un reçu par e-mail,
> l'alimentation de statistiques. Pas pour la décision d'autoriser un trajet. »

### « Et si votre service tombe ? Toute la plateforme s'arrête ? »

> « Pour les paiements, oui : aucun débit n'est possible sans mon service,
> puisque c'est lui qui détient le solde. C'est le prix d'une source de vérité unique,
> et je l'assume —
> l'alternative, un solde dupliqué, provoquerait des incohérences bien plus graves.
>
> En revanche, l'**authentification continue de fonctionner** : les deux autres services
> valident les jetons localement avec le secret partagé, sans m'appeler. Un utilisateur
> déjà connecté peut donc continuer à consulter les lignes et les horaires.
>
> Le service étant sans session, on peut en démarrer plusieurs instances derrière un
> répartiteur de charge : c'est la réponse à la disponibilité. »

---

## 2. Sécurité et JWT

### 🔥 « Comment les trois services valident-ils le même jeton ? »

> « Ils partagent un **secret HMAC**, et l'algorithme est HS256. Chaque service vérifie
> la signature localement, avec ce secret. Aucun appel réseau, donc aucune dépendance à
> l'exécution pour l'authentification.
>
> J'ai figé le format du jeton dès le premier jour avec les deux autres groupes :
> `sub` porte l'identifiant, plus les claims `email` et `role`, un émetteur `ipm-2026` et
> une expiration à 24 heures. Ce contrat est écrit dans ma documentation d'API. »

### ⚠️ « Un secret partagé, c'est une faiblesse. Pourquoi pas RSA ? »

> « C'est exact, et c'est un compromis conscient. Avec HS256, les trois services peuvent
> **émettre** des jetons, pas seulement les vérifier : si l'un est compromis, il peut
> forger l'identité de n'importe qui.
>
> La réponse propre est RS256 : le User Service signe avec une clé privée, les deux
> autres vérifient avec la clé publique. Ils ne peuvent alors plus forger de jeton.
> C'est un changement d'une dizaine de lignes dans mon service, plus la publication d'un
> endpoint JWKS.
>
> Je ne l'ai pas fait parce que cela imposait aux deux autres groupes de modifier
> leur code de vérification en cours de projet. En production, ce serait RS256. »

### ⚠️ « Que se passe-t-il si un jeton est volé ? »

> « Il reste valable jusqu'à son expiration, au maximum 24 heures. Je n'ai pas de
> liste de révocation.
>
> C'est la contrepartie directe du choix « sans session » : révoquer immédiatement un
> jeton exigerait un état partagé — une liste noire en base ou en cache — que les trois
> services devraient consulter à chaque requête. On perdrait précisément l'avantage de
> la validation locale.
>
> Les correctifs habituels sont une durée de vie courte, dix à quinze minutes, avec un
> *refresh token*. Pour une démonstration, 24 heures évitaient de devoir se reconnecter
> pendant la présentation. »

### « Comment les mots de passe sont-ils stockés ? »

> « Avec **BCrypt**, l'implémentation de Spring Security. C'est un algorithme
> volontairement lent, avec un sel aléatoire par mot de passe, conçu pour résister à la
> force brute. Aucun mot de passe n'est stocké en clair ni écrit dans les journaux, et
> mon DTO de sortie n'expose jamais le champ. »

### « Pourquoi le même message d'erreur pour un compte inconnu et un mot de passe faux ? »

> « C'est délibéré. Si je répondais « ce compte n'existe pas », l'API permettrait de
> **découvrir quelles adresses sont enregistrées** sur la plateforme, en les essayant
> une par une. Je renvoie donc exactement le même message dans les deux cas. »

### ⚠️ « Vous avez des mots de passe en clair dans votre dépôt GitHub. »

C'est vrai, et il faut l'assumer sans hésiter — d'autant qu'un scanner automatique
(GitGuardian) l'a effectivement signalé dès la publication du dépôt.

> « Oui, et c'est volontaire. Ce sont les identifiants du jeu de données de
> démonstration : ils n'existent que dans une base PostgreSQL locale, recréée de zéro à
> chaque démarrage, et qui n'est accessible depuis aucun réseau. Aucun de ces comptes ne
> correspond à une personne réelle. S'ils n'étaient pas dans le dépôt, ni vous ni les
> autres groupes ne pourriez tester les API.
>
> La vraie question, c'est : est-ce que les paramètres qui seraient sensibles en
> production sont, eux, externalisés ? Et la réponse est oui. Le secret JWT et le mot de
> passe de la base se surchargent par les variables d'environnement `IPM_JWT_SECRET` et
> `SPRING_DATASOURCE_PASSWORD` ; ce qui figure dans le code n'est qu'une valeur par
> défaut de développement. En production, ces variables seraient injectées par
> l'orchestrateur, et jamais versionnées.
>
> J'ai d'ailleurs reçu l'alerte du scanner, je l'ai analysée, et je l'ai classée en faux
> positif après avoir vérifié qu'aucune clé ni aucun fichier d'identifiants réel n'avait
> été publié. »

> 💡 Cette réponse vous sert deux fois : elle règle la question, et elle montre que vous
> savez distinguer un secret réel d'une donnée de test — une distinction que beaucoup de
> développeurs confondent.

### « Un passager peut-il consulter la carte d'un autre ? »

> « Non, et je le teste. Le contrôle ne porte pas seulement sur le rôle mais sur la
> **propriété de la donnée** : `CardService.verifierAcces()` compare le propriétaire de
> la carte à l'identifiant porté par le jeton. Un administrateur accède à tout, un
> passager uniquement à ses propres cartes. C'est démontré en direct. »

---

## 3. Cohérence des données — les questions les plus techniques

### 🔥 « Qui détient le solde ? Le Groupe 3 ne le stocke-t-il pas aussi ? »

> « C'est la question que j'ai tranchée en premier, parce que c'est la principale
> ambiguïté du cahier des charges : le portefeuille est attribué au Groupe 1, les
> paiements au Groupe 3.
>
> La règle : **le solde vit dans mon service, et nulle part ailleurs.** Le Payment Service
> orchestre les paiements et conserve l'historique métier des transactions, mais il
> n'écrit jamais un solde — il appelle mes API de crédit et de débit.
>
> Si les deux services stockaient un solde, il faudrait les synchroniser, et ils
> divergeraient au premier incident réseau. »

### 🔥 « Que se passe-t-il si deux bus valident la même carte en même temps ? »

> « Je pose un **verrou d'écriture sur la ligne** de la carte, un `SELECT … FOR
> UPDATE`, au début de l'opération. La seconde transaction attend la fin de la première ;
> elle lit donc le solde déjà mis à jour.
>
> Sans ce verrou, les deux transactions liraient le même solde de départ et écriraient
> chacune leur résultat : un des deux débits serait perdu. C'est l'anomalie classique de
> mise à jour perdue.
>
> Et en dernier recours, la base porte une contrainte `CHECK (balance >= 0)` : même en
> cas de défaut applicatif, un solde ne peut pas devenir négatif. »

### ⚠️ « Et si le réseau coupe entre le débit et l'enregistrement du trajet ? »

> « Deux cas de figure.
>
> Si la coupure survient **avant** que ma réponse n'arrive au Payment Service, il
> rejoue son appel. Grâce à l'idempotence — la référence de l'opération est unique en
> base — le second appel ne débite pas une seconde fois : il retourne le résultat du
> premier avec `alreadyProcessed: true`.
>
> Si la coupure survient **après** mon débit mais avant l'enregistrement du trajet côté
> Transport Service, le passager est débité sans trajet enregistré. C'est une limite que
> j'assume : le traitement propre serait une compensation — un remboursement
> automatique déclenché par le Payment Service, qui est d'ailleurs listé dans ses
> fonctionnalités bonus. »

### « Pourquoi ne pas avoir utilisé une transaction distribuée ou un saga ? »

> « Un saga résout la cohérence entre plusieurs services qui écrivent chacun leur base.
> Ici, **une seule écriture compte** : le débit du solde, dans mon service, dans une transaction
> locale ACID. Le Transport Service enregistre un trajet, mais cette écriture n'a pas
> besoin d'être atomique avec la nôtre.
>
> Introduire un saga, c'est ajouter un orchestrateur, des actions de compensation et une
> machine à états pour un problème que la contrainte d'unicité et l'idempotence règlent
> en deux lignes. »

### « Pourquoi `balance_after` dans l'historique ? C'est de la donnée dupliquée. »

> « C'est une duplication assumée, pour l'**auditabilité**. On peut relire toute la vie
> d'une carte et vérifier ligne par ligne que les montants s'enchaînent correctement. Si
> je ne stockais que le montant, il faudrait recalculer le solde depuis l'origine à
> chaque contrôle, et toute erreur passée deviendrait invisible. Sur des données
> financières, la traçabilité prime sur la normalisation stricte. »

### « Pourquoi `BigDecimal` et pas `double` ? »

> « Parce qu'en virgule flottante, `0,1 + 0,2` ne fait pas exactement `0,3`. Sur des
> montants financiers, ces erreurs s'accumulent. `BigDecimal` fait de l'arithmétique
> décimale exacte, et la colonne est un `NUMERIC(12,2)`. »

---

## 4. Conception et code

### « Pourquoi la carte est-elle créée en même temps que l'utilisateur ? »

> « Parce que les étapes 1 et 2 du scénario du cahier des charges sont indissociables :
> un passager sans moyen de paiement n'a aucune utilité. Les deux opérations partagent
> la même transaction — si la génération de la carte échoue, l'utilisateur n'est pas créé
> non plus. Cela évite un état incohérent, et cela simplifie la démonstration. »

### « Pourquoi une suppression logique et non une vraie suppression ? »

> « Parce que les cartes, l'historique du portefeuille et, côté Groupe 2, l'historique
> des trajets référencent l'utilisateur. Une suppression physique rendrait ces données
> orphelines et incohérentes entre services. Un compte désactivé ne peut plus
> s'authentifier — l'effet fonctionnel attendu est obtenu, sans casser l'historique. »

### « Pourquoi Flyway plutôt que `ddl-auto: update` ? »

> « Trois raisons. D'abord, les scripts SQL sont un livrable exigé : avec Flyway, les
> scripts livrés sont **exactement** ceux qui s'exécutent, il ne peut pas y avoir de
> décalage entre la documentation et la réalité. Ensuite, je maîtrise les contraintes
> et les index, ce qu'Hibernate ne génère pas correctement. Enfin, je tourne en
> `ddl-auto: validate` : si une entité Java diverge du schéma SQL, **le service refuse de
> démarrer**. C'est vérifié par un test automatisé. »

### « Pourquoi pas d'architecture hexagonale, pas d'interfaces de service ? »

> « Une interface à implémentation unique n'apporte rien : elle ajoute un fichier et une
> indirection sans découpler quoi que ce soit. J'en aurais créé une s'il y avait eu
> deux implémentations, ou un besoin réel de substitution en test — avec `@SpringBootTest`
> et MockMvc, je teste le service réel.
>
> Même logique pour l'architecture hexagonale : elle protège le domaine des changements
> d'infrastructure. Mon domaine tient en trois entités et ne changera pas
> d'infrastructure. »

### « Pourquoi Lombok ? »

> « Pour supprimer les accesseurs répétitifs des entités JPA. Les DTO, eux, sont des
> `record` Java, donc sans Lombok du tout. Le code métier reste explicite : Lombok
> n'intervient que sur le code sans valeur ajoutée. »

---

## 5. Fonctionnel et périmètre

### 🔥 « Le paiement Wave, c'est une vraie intégration ? »

> « Non, et c'est le cahier des charges lui-même qui parle d'une **simulation**. Aucune
> passerelle réelle n'est appelée. De mon côté, cela ne change rien : le Payment
> Service encaisse — réellement ou en simulation — puis m'appelle pour créditer la
> carte. Le jour où l'intégration serait réelle, mon code serait strictement
> identique. »

### ⚠️ « Vous n'avez pas de frontend Angular. Pourquoi ? »

> « Le cahier des charges liste sept livrables par groupe : le code, la documentation
> technique, la documentation des API, les scripts SQL, les tests, la présentation et la
> démonstration. Le frontend n'y figure pas — c'est un composant commun à la plateforme,
> pas un livrable de groupe.
>
> J'ai donc choisi d'investir mon temps sur ce qui est noté, et Swagger UI joue
> le rôle de console d'administration pour la démonstration. Mes API sont exposées avec
> CORS ouvert et un format de pagination stable, précisément pour qu'un frontend Angular
> puisse s'y brancher sans que j'aie à modifier quoi que ce soit. »

### « Comment le Groupe 2 obtient-il le numéro de carte du passager ? »

> « Je le génère à la création du passager, au format `IPM` + année + huit chiffres.
> C'est cette valeur que le Groupe 2 encode dans le QR code ou la carte NFC. Au moment de
> la validation, il la lit et la transmet au Payment Service, qui m'appelle avec.
>
> Le tirage se fait avec `SecureRandom`, pas avec un compteur : un numéro prévisible
> permettrait de fabriquer le QR code d'un autre passager. »

### « Pourquoi le Payment Service a-t-il un compte de rôle ADMIN ? »

> « Pour qu'il s'authentifie sans réutiliser le compte d'une personne : c'est un compte
> technique, `payment-service@ipm.sn`, tracé comme tel.
>
> C'est une limite que j'assume : ce compte a plus de droits que nécessaire,
> puisqu'il pourrait aussi administrer les utilisateurs. Le raffinement serait un rôle
> `SERVICE` limité aux seules opérations de crédit et de débit — une quinzaine de minutes
> de travail que j'ai arbitrées au profit des tests. »

### « Quels bonus avez-vous traités ? »

> « Deux. Le **tableau de bord statistique**, avec une route qui expose le nombre
> d'utilisateurs, de cartes, l'encours total du portefeuille et les montants rechargés et
> débités. Et le **déploiement Docker** : toute la plateforme démarre avec
> `docker compose up`, avec des sondes de santé et une image finale qui ne contient ni
> Maven ni les sources, et qui ne tourne pas en root.
>
> J'ai écarté les autres — géolocalisation, WebSocket, application Android — parce
> qu'ils relèvent surtout du Groupe 2 et qu'ils n'auraient pas tenu dans le temps
> imparti. »

---

## 6. Le travail en solo

### 🔥 « Vous avez fait tout cela seul ? »

Ne vous en excusez pas, et n'en faites pas non plus un argument pour être noté avec
indulgence. Énoncez-le simplement, comme un fait qui a déterminé vos choix :

> « Oui. Et c'est précisément ce qui explique la plupart de mes décisions techniques.
>
> Étant seul, je ne pouvais pas me permettre de complexité que je n'aurais pas eu le
> temps de maîtriser. Chaque brique que j'ajoutais, il fallait que je puisse la
> déboguer seul le jour de la démonstration. C'est pour cela que j'ai écarté le service
> discovery, le broker de messages et les patterns distribués : pas par facilité, mais
> parce qu'ils m'auraient coûté du temps sans rien apporter à ce cahier des charges.
>
> En contrepartie, j'ai investi ce temps là où il comptait vraiment : la cohérence du
> solde, les tests, et le contrat d'API pour que les deux autres groupes puissent se
> brancher sans moi. »

### ⚠️ « Comment avez-vous priorisé, alors ? »

> « J'ai classé les fonctionnalités en trois catégories : ce qui est indispensable pour
> que la plateforme fonctionne, ce qui est utile mais simplifiable, et ce qui est
> reportable.
>
> Les sept fonctionnalités du cahier des charges sont dans la première catégorie : elles
> sont toutes livrées. Le portefeuille a reçu le plus de temps, parce que c'est le point
> où une erreur aurait des conséquences sur les deux autres services. Le CRUD des
> utilisateurs, lui, est du Spring Boot standard : il a été rapide.
>
> J'ai aussi décidé très tôt de **ne pas faire de frontend Angular**, parce qu'il ne
> figure pas dans la liste des livrables notés. Ce temps est allé aux tests et à la
> documentation d'intégration. »

### « Qu'est-ce que vous auriez délégué si vous aviez été quatre ? »

> « Le frontend Angular, sans hésiter, et l'API Gateway — deux composants qui manquent
> aujourd'hui à la plateforme et qui ne dépendent pas du cœur métier. J'aurais aussi
> confié la rédaction du rapport et de la présentation, ce qui m'aurait laissé le temps
> de passer le JWT en RS256.
>
> En revanche, je n'aurais pas partagé le portefeuille : c'est la partie où la cohérence
> compte le plus, et la découper entre plusieurs personnes aurait créé plus de risques
> que de gains. »

---

## 7. Les questions difficiles auxquelles il faut être prêt

### ⚠️ « Qu'est-ce qui ne marche pas dans votre projet ? »

Ne dites jamais « tout marche ». Répondez :

> « Trois choses. D'abord, la révocation de jeton : un jeton volé reste valable jusqu'à
> son expiration. Ensuite, si le réseau coupe entre mon débit et l'enregistrement du
> trajet côté Groupe 2, le passager est débité sans trajet enregistré — il faudrait une
> compensation automatique. Enfin, le compte de service du Payment Service a plus de
> droits que nécessaire.
>
> Ce sont trois limites identifiées, pas trois découvertes : je savais en les prenant
> ce que j'acceptais. »

### ⚠️ « Si vous aviez une semaine de plus, que feriez-vous ? »

> « Dans l'ordre : passer le JWT en RS256 pour que mon service soit le seul à pouvoir
> émettre des jetons ; ajouter un rôle `SERVICE` restreint ; puis un mécanisme de
> remboursement automatique en cas d'échec côté Transport. Ce sont des améliorations de
> robustesse — pas de nouvelles fonctionnalités, parce que le cahier des charges est
> couvert. »

### « Combien de temps avez-vous passé, et sur quoi ? »

> « L'essentiel du temps est allé sur le portefeuille — le débit, la concurrence,
> l'idempotence — parce que c'est là que se joue la cohérence de toute la plateforme. Le
> CRUD des utilisateurs, lui, a été rapide : c'est du Spring Boot standard. J'ai
> délibérément gardé du temps pour les tests et la documentation d'intégration, parce
> qu'un service qui ne s'intègre pas ne vaut rien, même parfait. »

### « Qu'avez-vous appris ? »

> « Que sur une architecture microservices, le plus difficile n'est pas le code d'un
> service : c'est de décider **qui possède quelle donnée**. La question du solde m'a
> pris une demi-heure de réflexion au départ, et elle m'a évité des jours de
> désynchronisation avec les deux autres groupes. »
