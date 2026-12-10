# Architecture microservices — devoir individuel, domaine Cours

Ce dépôt contient le travail du devoir de microservices sous la forme d'un projet indépendant. Le devoir est individuel : le domaine **Cours** est le périmètre choisi pour cette réalisation, et non une répartition du travail entre coéquipiers.

Le professeur autorise à réutiliser et enrichir les applications Spring Boot du projet DevOps, mais cette réutilisation n'est pas obligatoire. Pour garder les deux travaux séparés, cette solution n'intègre pas et ne modifie pas le backend ni le frontend de l'ancien projet DevOps : ses applications, configurations, base et démarrage sont propres à ce dépôt indépendant. Elle ne contient pas de configuration Terraform, AWS ou de pipeline Jenkins.

Pour le démarrage pas à pas, les vérifications, les scénarios de démonstration et la soutenance, consulte [GUIDE_SOUTENANCE.md](./GUIDE_SOUTENANCE.md).

## Organisation du dépôt

- `front/` contient l’interface Angular.
- `microservices/` regroupe les six applications Spring Boot, leurs fichiers de configuration, les scripts, les fichiers MySQL, les outils d’observabilité et la collection Postman.
- La racine contient le POM Maven parent, Dockerfile, Docker Compose, la configuration SonarQube et les guides du projet.

## 1. Ce que l'énoncé et la grille demandent

L'énoncé demande : Config Server, Eureka, un API Gateway, des services autonomes, une communication REST, une base indépendante par service, Swagger/Postman, résilience Resilience4j, Micrometer/Prometheus/Grafana, Zipkin, équilibrage de charge, CQRS/Axon et des tests.

La grille fournie est un tableau non rempli. Elle attribue les points aux catégories suivantes, sans définir de sous-critères détaillés :

| Catégorie de la grille | Points | Preuve dans ce projet |
|---|---:|---|
| Travail effectué | 9 | Services exécutables, routes REST, CQRS, données séparées, résilience et supervision |
| Scénario | 1 | Le parcours de démonstration ci-dessous |
| Excellence (ex. FrontEnd, Sonar) | 3 | Interface Angular dédiée, analyse SonarQube, tests ciblés, métriques, traces Zipkin et tableau Grafana |
| Maîtrise du code et des concepts | 5 | Les sections pédagogiques expliquent le rôle de chaque composant et les choix |
| Git/JIRA | 2 | À démontrer par votre propre historique Git et vos tickets JIRA ; aucun ticket ni commit n'est créé automatiquement |

Une note complète ne peut pas être garantie : l'évaluation dépend aussi de la démonstration orale, des consignes du cours, de Git/JIRA et des sous-critères éventuellement communiqués sur Classroom.

## 2. Le vocabulaire, en termes simples

- **Monolithe** : plusieurs domaines métiers vivent dans la même application. Le backend historique reste dans l'ancien projet DevOps et n'est pas modifié.
- **Microservice** : une application séparée, avec une responsabilité et des données qui lui appartiennent.
- **Config Server** : distribue les réglages des applications depuis `microservices/config-repo/`; on évite de copier les mêmes paramètres dans chaque service.
- **Eureka** : annuaire. Les applications s'y enregistrent sous un nom ; les autres les trouvent sans coder leur adresse IP.
- **API Gateway** : point d'entrée HTTP de la démonstration. Elle choisit le service cible et vérifie l'en-tête `X-API-Key`.
- **Communication synchrone** : avant d'accepter un cours, `course-service` attend la réponse HTTP de `instructor-service` et de `piste-service`.
- **Load balancing** : Feign demande `instructor-service` ou `piste-service` à Eureka, puis Spring Cloud LoadBalancer choisit une instance disponible.
- **Résilience** : Retry retente un appel, Rate Limiter protège un service du trop grand nombre d'appels, Circuit Breaker cesse temporairement d'appeler une dépendance défaillante, et le fallback renvoie une erreur explicite plutôt qu'une fausse réponse positive.
- **CQRS** (*Command Query Responsibility Segregation*) : une commande change l'état ; une requête lit un modèle préparé pour la lecture. Les deux chemins sont séparés.
- **Aggregate** : objet de domaine qui valide les règles d'une commande et produit des événements.
- **Event** : fait métier immuable, par exemple `CourseCreatedEvent`. Axon Server conserve les événements ; on peut rejouer ceux-ci.
- **Projection / Query Handler** : le projecteur transforme les événements en lignes lisibles dans MySQL ; le gestionnaire de requêtes lit ces lignes.
- **Métrique** : valeur numérique mesurable (nombre de requêtes, durée). Prometheus la collecte, Grafana la présente.
- **Trace** : parcours d'une requête à travers plusieurs services ; Zipkin permet de suivre le chemin et sa durée.

## 3. Architecture construite

### Combien de microservices ?

Le projet contient **3 microservices métier**, donc il respecte le minimum demandé :

| Microservice métier | Responsabilité | Sa base de données |
|---|---|---|
| `course-service` | Créer, modifier le prix, consulter et archiver les cours ; chaque cours référence un moniteur et une piste ; CQRS avec Axon | `course_db` |
| `instructor-service` | Créer, consulter et activer/désactiver les moniteurs | `instructor_db` |
| `piste-service` | Créer, modifier, consulter et supprimer les pistes de ski | `piste_db` |

**À ne pas confondre :** Config Server, Eureka et API Gateway sont trois applications Spring Cloud de support, et non trois services métier supplémentaires. Il y a donc **6 applications Spring Boot** en tout : ces 3 composants de support et les 3 microservices métier. MySQL, Axon Server, Prometheus, Grafana et Zipkin sont des outils complémentaires, pas des applications Spring Boot de notre projet.

### Comment le projet a été construit, de A à Z

1. **A — Délimiter le devoir.** J’ai lu l’énoncé et la grille, retenu les exigences microservices et CQRS/Axon, et gardé ce devoir séparé du backend et du frontend DevOps. Le projet est individuel. Cette séparation évite de casser l’application existante.
2. **B — Choisir trois responsabilités métier.** `course-service` gère les cours, `instructor-service` les moniteurs et `piste-service` les pistes. Chaque application possède son code et ses routes REST ; cela rend le minimum de trois services métier visible et vérifiable.
3. **C — Préparer un projet Maven multi-modules.** Le POM parent `pom.xml` fixe des versions compatibles de Java, Spring Boot et Spring Cloud. Chaque sous-dossier possède son POM : les dépendances communes sont alignées, tandis que chaque service est compilé et empaqueté séparément.
4. **D — Donner des données à chaque service propriétaire.** Cours écrit son modèle de lecture dans `course_db`, Moniteur garde ses moniteurs dans `instructor_db`, et Pistes enregistre ses pistes dans `piste_db`. Trois schémas distincts empêchent les services de lire ou modifier directement les tables métier de leurs voisins. Un même conteneur MySQL local héberge ces trois bases pour simplifier le démarrage.
5. **E — Implémenter les fonctionnalités REST.** Moniteur et Pistes fournissent des opérations CRUD contrôlées par leurs services et repositories Spring Data JPA. Une piste exige un nom unique, une difficulté connue, une longueur positive et une pente entre 0 et 90 ; son état `open` indique si elle est ouverte. Les erreurs sont retournées avec un code HTTP explicite.
6. **F — Ajouter CQRS/Axon au domaine Cours.** `CourseController` envoie des commandes à `CourseAggregate`. L’Aggregate contrôle les règles et publie des événements stockés par Axon Server. `CourseProjection` transforme ces événements en lignes de `course_db`; `CourseQueryHandler` lit ces lignes pour répondre aux requêtes. Le chemin de lecture est séparé du chemin qui modifie les cours.
7. **G — Faire communiquer les services.** Avant d’accepter un cours, `course-service` appelle `instructor-service` et `piste-service` en REST avec Feign. Le cours stocke uniquement `instructorId` et `pisteId`. Il ne copie pas les tables distantes et ne crée pas de clé étrangère SQL entre les bases : chaque service reste propriétaire de ses données.
8. **H — Découvrir les services et centraliser leur configuration.** Chaque application métier s’enregistre dans Eureka. La Gateway et Feign demandent un nom de service à Eureka plutôt que de coder une adresse IP. Config Server lit les fichiers de `microservices/config-repo/` et distribue les réglages par nom d’application.
9. **I — Exposer un point d’entrée commun.** La Gateway reçoit les routes `/api/courses/**`, `/api/instructors/**` et `/api/pistes/**`, puis transmet chaque requête à la bonne application. Pour les routes métier, le filtre exige la clé de démonstration `X-API-Key`.
10. **J — Prévoir les défaillances.** Les appels au moniteur et à la piste possèdent un délai d’attente, trois tentatives au total espacées de 500 ms, une limite de débit et un Circuit Breaker. Le fallback renvoie une erreur explicite si la vérification distante échoue. Une réponse distante incohérente renvoie `502`, une piste fermée `409` et une ressource absente `404` : aucun cours invalide n'est accepté.
11. **K — Voir ce qui se passe.** Actuator et Micrometer publient santé et métriques ; Prometheus collecte ces mesures et Grafana les affiche. Sleuth et Zipkin aident à suivre le parcours d’un appel qui traverse plusieurs services.
12. **L — Tester et empaqueter.** Les tests ciblent la Gateway, les règles de cours, la projection CQRS, le fallback et les règles de Pistes. Docker Compose démarre les six applications Spring Boot, les trois bases MySQL, Axon Server et les outils d’observation avec leurs dépendances.
13. **M — Démontrer le résultat.** On démarre Compose, vérifie les services dans Eureka, crée un moniteur et une piste ouverte, puis crée un cours lié aux deux. On consulte le cours après sa projection, puis on ferme la piste et vérifie que la création d'un autre cours est refusée.

Cette liste explique à la fois **ce que fait chaque étape** et **pourquoi elle est nécessaire**. Les commandes de démarrage et le scénario manuel sont détaillés dans les sections suivantes.

```text
Client / Postman / Swagger
          |
          v
API Gateway :8080 (clé X-API-Key + routage)
          |
          +---- lb://course-service -----> Axon Aggregate -> Axon Server
          |                                     |
          |                                     +-- événements -> Projection -> course_db
          |                                     |
          |                                     +-- Feign -> Eureka -> instructor-service -> instructor_db
          |                                     |
          |                                     +-- Feign -> Eureka -> piste-service -> piste_db
          |
          +---- lb://instructor-service
          |
          +---- lb://piste-service ------> piste_db

Config Server :8888 -> réglages de tous les services
Eureka :8761       -> registre des services
MySQL               -> course_db, instructor_db, piste_db
Prometheus :9090 -> Grafana :3000
Zipkin :9411      -> traces distribuées
```

Les trois services ne partagent pas leurs tables : Cours possède `course_db`, Moniteur possède `instructor_db`, et Pistes possède `piste_db`. Ils tournent sur le même serveur MySQL local pour faciliter l'exercice, mais dans des schémas distincts avec des données et des responsabilités distinctes. Le cours conserve `pisteId` comme référence métier et demande au propriétaire Pistes si cette piste existe et est ouverte ; il n'y a pas de relation SQL/JPA entre les bases. En production, les identifiants locaux et clés de démonstration doivent être remplacés par des secrets gérés hors du dépôt.

Le backend et l'interface Angular historiques restent dans l'ancien projet DevOps ; ils ne sont pas utilisés par ce déploiement et ne sont pas modifiés. Une nouvelle interface Angular autonome est fournie dans `front/` et communique uniquement avec la Gateway de ce dépôt. Elle comporte une vue d'ensemble, une recherche et une modification complète des cours, leur archivage via la commande CQRS, l'ajout/la fermeture/la suppression des pistes, ainsi qu'un annuaire consultable des moniteurs avec gestion de leur statut. Le formulaire de création de cours possède sa propre page. Le parcours s'exécute séparément avec ses propres services, schémas de base de données et configuration, afin de préserver intégralement le projet DevOps.

## 4. Démarrer sous Windows

Prérequis : Docker Desktop démarré, puis PowerShell ouvert à la racine du dépôt.

```powershell
Copy-Item .env.example .env
docker compose up --build -d
docker compose ps
```

Le premier démarrage construit les six applications Spring Boot, l'interface Angular et télécharge les images Docker : il peut prendre plusieurs minutes. L'interface est disponible à http://localhost:4201. La navigation comprend **Vue d'ensemble**, **Cours**, **Pistes** et **Moniteurs** ; le formulaire de création de cours possède sa propre page. `docker compose ps` doit afficher les services applicatifs et `frontend` en état `healthy` (Axon Server, Prometheus, Grafana et Zipkin peuvent apparaître `running`, sans healthcheck Compose). SonarQube est optionnel et se lance séparément avec le profil `quality`.

Le fichier `microservices/mysql/init/01-databases.sql` crée les trois schémas lors de la toute première initialisation du volume MySQL. Si tu avais déjà lancé une ancienne version de ce Compose, MySQL ne rejoue pas automatiquement ce fichier : avec les valeurs locales par défaut, ajoute seulement le nouveau schéma et ses droits avec :

```powershell
docker compose exec -T mysql mysql -uroot -plocal-root-only -e "CREATE DATABASE IF NOT EXISTS piste_db; GRANT ALL PRIVILEGES ON piste_db.* TO 'station'@'%'; FLUSH PRIVILEGES;"
```

Si tu as changé `MYSQL_ROOT_PASSWORD` dans `.env`, remplace `local-root-only` par ton mot de passe local. Ne supprime pas le volume avec `docker compose down -v` juste pour créer cette base : cette commande efface aussi les données locales déjà enregistrées.

Pages utiles :

- Gateway : `http://localhost:8080`
- Swagger du service Cours : `http://localhost:8080/swagger-ui.html`
- Swagger du service Pistes : `http://localhost:8080/piste-docs/swagger-ui.html`
- Registre Eureka : `http://localhost:8761`
- Configuration retournée pour le cours : `http://localhost:8888/course-service/default`
- Interface Axon Server : `http://localhost:8024`
- Prometheus : `http://localhost:9090`
- Grafana : `http://localhost:3000` (utilisateur `admin`, mot de passe du fichier `.env`)
- Zipkin : `http://localhost:9411`

Les mots de passe et la clé par défaut dans `.env.example` sont **uniquement des valeurs de démonstration locales**. Ne les réutilisez pas sur un serveur ou dans un vrai environnement.

Pour tester avec Postman, importe la collection [station-ski-microservices.postman_collection.json](./microservices/postman/station-ski-microservices.postman_collection.json). Elle contient des variables pour l'URL de Gateway et sa clé, ainsi que des vérifications pour les trois APIs. Exécute les requêtes dans l'ordre des dossiers pour que les identifiants générés soient enregistrés automatiquement. Pour la lecture CQRS après création, attends un court instant et relance la requête GET si la projection n'est pas encore prête.

## 5. Parcours de démonstration, étape par étape

### A. Créer un moniteur

```powershell
$headers = @{ 'X-API-Key' = 'local-demo-key' }
$instructor = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/instructors `
  -Headers $headers -ContentType 'application/json' `
  -Body '{"fullName":"Nadia Exemple"}'
$instructor
```

La réponse contient l'identifiant généré. Conservez-le dans `$instructor.id` : le service Cours vérifiera ce moniteur par REST avant d'accepter une nouvelle commande.

Pour simuler une réponse métier incorrecte (moniteur inactif), changez son état :

```powershell
Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/instructors/$($instructor.id)/status" `
  -Headers $headers -ContentType 'application/json' -Body '{"active":false}'
```

Une création de cours qui référence ce moniteur est refusée avec `409 Conflict`. Remettez `active` à `true` pour continuer le parcours.

### B. Créer une piste (troisième microservice métier)

Les pistes sont gérées par leur propre service et leur propre schéma, sans passer par le service Cours :

```powershell
$pisteBody = @{
  name = 'Verte Nord'
  difficulty = 'GREEN'
  lengthKm = 3.50
  slopePercent = 12
  open = $true
} | ConvertTo-Json

$piste = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/pistes `
  -Headers $headers -ContentType 'application/json' -Body $pisteBody
$piste

Invoke-RestMethod -Uri http://localhost:8080/api/pistes -Headers $headers
Invoke-RestMethod -Uri "http://localhost:8080/api/pistes/$($piste.id)" -Headers $headers
```

Le serveur répond `201 Created` à la création. `GREEN`, `BLUE`, `RED` et `BLACK` représentent les difficultés autorisées. Le nom doit être unique, la longueur positive et la pente comprise entre 0 et 90 %.

Pour modifier une piste, puis la supprimer :

```powershell
$pisteBody = @{
  name = 'Verte Nord - prolongée'
  difficulty = 'GREEN'
  lengthKm = 4.25
  slopePercent = 14
  open = $true
} | ConvertTo-Json

Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/pistes/$($piste.id)" `
  -Headers $headers -ContentType 'application/json' -Body $pisteBody

```

### C. Créer un cours (commande CQRS)

```powershell
$body = @{
  name = 'Ski débutant'
  level = 1
  type = 'INDIVIDUAL'
  support = 'SKI'
  price = 45.00
  instructorId = $instructor.id
  pisteId = $piste.id
} | ConvertTo-Json

$created = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/courses `
  -Headers $headers -ContentType 'application/json' -Body $body
$created
```

`202 Accepted` signifie que la commande a été acceptée. Elle contient un identifiant UUID ; ce n'est pas encore la réponse de lecture. Axon enregistre l'événement, puis le projecteur crée la ligne MySQL. Cette séparation peut introduire un petit délai (cohérence éventuelle).

### D. Lire le modèle de requête

```powershell
Invoke-RestMethod -Uri "http://localhost:8080/api/courses/$($created.courseId)" -Headers $headers
```

La lecture ne reconstruit pas l'Aggregate : `CourseQueryHandler` lit le modèle MySQL déjà préparé par `CourseProjection`.

### E. Modifier le prix puis archiver

```powershell
Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)/price" `
  -Headers $headers -ContentType 'application/json' -Body '{"price":50.00}'

Invoke-RestMethod -Method Delete `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)" `
  -Headers $headers
```

La suppression est logique : elle produit `CourseArchivedEvent` et conserve l'historique. Une tentative de modification d'un cours archivé est rejetée par l'Aggregate.

### F. Vérifier la règle de piste ouverte

Une piste peut être fermée en la modifiant avec `open = $false`. Conservez ses autres champs obligatoires dans la requête `PUT` :

```powershell
$closedPiste = @{
  name = $piste.name
  difficulty = $piste.difficulty
  lengthKm = $piste.lengthKm
  slopePercent = $piste.slopePercent
  open = $false
} | ConvertTo-Json

Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/pistes/$($piste.id)" `
  -Headers $headers -ContentType 'application/json' -Body $closedPiste
```

Tentez ensuite de créer un autre cours avec le même `pisteId` : `course-service` interroge `piste-service` et la demande est refusée en `409 Conflict`. Pour continuer à utiliser cette piste, renvoyez le même `PUT` avec `open = $true`. Une piste inexistante produit `404`; si le service Pistes est indisponible, le fallback renvoie `503`.

```powershell
try {
  Invoke-RestMethod -Method Post `
    -Uri http://localhost:8080/api/courses `
    -Headers $headers -ContentType 'application/json' -Body $body
} catch {
  $_.Exception.Response.StatusCode
}

$openPiste = @{
  name = $piste.name
  difficulty = $piste.difficulty
  lengthKm = $piste.lengthKm
  slopePercent = $piste.slopePercent
  open = $true
} | ConvertTo-Json

Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/pistes/$($piste.id)" `
  -Headers $headers -ContentType 'application/json' -Body $openPiste

Invoke-RestMethod -Method Delete `
  -Uri "http://localhost:8080/api/pistes/$($piste.id)" `
  -Headers $headers
```

### G. Vérifier la clé de la Gateway

```powershell
try {
  Invoke-RestMethod -Uri http://localhost:8080/api/courses
} catch {
  $_.Exception.Response.StatusCode
}
```

Sans `X-API-Key`, la Gateway renvoie `401 Unauthorized`. Swagger/OpenAPI reste consultable pour faciliter l'exploration, mais les appels métier exécutés depuis Swagger doivent porter la clé via le bouton **Authorize**.

## 6. Scénarios de résilience et d'équilibrage

Les réglages sont dans `microservices/config-repo/course-service.yml` :

- Retry : jusqu'à 3 réessais après l'appel initial, avec 500 ms entre chaque réessai.
- Rate Limiter : maximum 5 appels sur la fenêtre d'une seconde.
- Circuit Breaker : fenêtre de 10 appels, seuil d'échec de 50 %, ouverture pendant 10 secondes après au moins 5 appels.
- Timeout HTTP des dépendances : connexion 1 seconde, réponse 5 secondes par tentative. Avec Retry, la durée totale avant le fallback peut dépasser 5 secondes.
- Fallback : le service Cours renvoie `503 Service Unavailable` si le moniteur ou la piste sont indisponibles, et `502 Bad Gateway` si la réponse distante est mal formée ou incohérente. Il ne crée jamais un cours en faisant semblant que la vérification a réussi.
- Une panne de la Gateway ou un délai dépassé est affiché par le frontend comme une erreur de connexion, `502`, `503` ou `504`, avec une action explicite pour réessayer.

### Types de panne et conséquences attendues

| Panne simulée | Conséquence contrôlée | Reprise |
|---|---|---|
| MySQL indisponible | Les endpoints métier concernés renvoient `503`; Actuator signale l'indisponibilité de la base; les formulaires Angular affichent l'erreur sans remplacer la réponse par des données fictives. | Le conteneur MySQL est configuré avec `restart: always` pour les arrêts inattendus. Après le retour de la base, HikariCP rétablit les connexions; contrôlez `/actuator/health` et réessayez l'opération. |
| Moniteurs ou Pistes indisponible pendant la création | Le service Cours n'accepte pas un cours non vérifié et renvoie `503`; Retry, timeout, Circuit Breaker et fallback limitent l'impact. | Redémarrez le service concerné; réessayez après son inscription dans Eureka. |
| Axon Server indisponible | Les erreurs d'envoi/lecture d'événements reconnues sont converties en `503`; une commande n'est pas présentée comme réussie lorsque son stockage n'est pas confirmé. | Le conteneur redémarre si son processus s'arrête; une fois Axon disponible, contrôlez la santé de Cours et relisez le modèle CQRS. |
| Service interrompu ou démarrage interrompu | Les healthchecks indiquent l'état; les dépendances attendent les services essentiels sains au démarrage. | Les services persistants utilisent `restart: always` après un arrêt inattendu. Un `unhealthy` seul ne déclenche pas de redémarrage; un arrêt manuel par `docker compose stop` doit être suivi de `docker compose start <service>`. |

Les requêtes Cours passent par Axon Server. Lorsqu'une panne MySQL survient dans le traitement distant, Axon peut transmettre l'exception sous forme de message plutôt que conserver sa classe Java; le gestionnaire reconnaît les signatures JDBC/MySQL observées et les traduit en `503`.

`restart: always` ne redémarre pas un conteneur uniquement parce qu'il est marqué `unhealthy`. Si un service reste dans cet état, lis ses journaux, corrige la cause, puis redémarre-le explicitement. La base MySQL est un conteneur local commun aux trois schémas : sa panne affecte temporairement les trois services métier, même si les schémas et leurs propriétaires restent indépendants.

Pour observer le fallback : créez un moniteur, puis arrêtez son service et tentez une création de cours :

```powershell
docker compose stop instructor-service
```

La Gateway peut encore recevoir les requêtes vers le service Cours, mais son appel Feign vers Eureka échoue et le fallback explique l'indisponibilité. Redémarrez ensuite :

```powershell
docker compose start instructor-service
```

Pour simuler une panne de base de données, arrêtez MySQL et observez le `503` d'une requête de lecture, ainsi que l'état de santé qui passe à `DOWN`, puis redémarrez la base :

```powershell
docker compose stop mysql
Invoke-RestMethod -Uri http://localhost:8080/api/courses -Headers $headers
docker compose start mysql
```

Le délai de connexion Hikari est limité à 2 secondes pour que l'indisponibilité soit détectée rapidement. Les probes Actuator et les métriques rendent aussi cette dégradation visible. Après `start`, attendez `docker compose ps mysql` pour confirmer `healthy`, puis réessayez la requête ; les volumes MySQL ne sont pas supprimés et conservent les données.

Pour simuler une panne d'Axon Server sans supprimer son stockage :

```powershell
docker compose stop axon-server
# Envoyer une commande ou une requête Cours; vérifier qu'elle échoue explicitement, sans succès fictif.
docker compose start axon-server
docker compose ps axon-server course-service
```

Le tableau de bord Angular traite chaque API indépendamment : si Cours est en panne, la page des pistes reste consultable et la carte des cours présente une alerte avec un bouton **Réessayer**. Il distingue les erreurs métier `400/404/409`, l'absence de connexion (`status 0`) et les pannes/délais `502/503/504`.

Pour montrer l'équilibrage entre instances :

```powershell
docker compose up -d --scale instructor-service=2
1..8 | ForEach-Object {
  Invoke-RestMethod -Uri http://localhost:8080/api/instructors/instance -Headers $headers
}
```

L'identifiant `instance` aide à voir quelle réplique répond. L'équilibrage utilise Eureka et Spring Cloud LoadBalancer ; le système n'exige pas de connaître les adresses IP des conteneurs.

Pour lancer les cinq démonstrations de résilience, démarre d'abord Compose puis exécute :

```powershell
.\microservices\scripts\demo-resilience.ps1 -PasAPas
```

Le mode interactif attend Entrée avant chaque incident et, pour les pannes de conteneur, avant leur remise en état. Il compare le code HTTP et la durée observés pendant la panne avec le résultat après récupération. Le scénario de réponse distante incorrecte exécute des tests ciblés qui simulent un payload mal formé ou incohérent; les autres scénarios injectent temporairement de vraies pannes locales. Le script tente de restaurer les services modifiés et ne supprime aucun volume. Sans pauses, retire `-PasAPas`.

Pour une démonstration rapide du parcours CQRS, du Load Balancer et des politiques Retry/Rate Limiter/Circuit Breaker, utilise le script séparé :

```powershell
.\microservices\scripts\demo-soutenance.ps1 -PasAPas
```

`-PasAPas` affiche l'action et la preuve de chaque étape et attend Entrée pour continuer; c'est le mode conseillé pour présenter le projet. Il vérifie deux réponses d'instances Moniteurs distinctes, affiche le code de chaque demande Rate Limiter (`202` ou `429`), lit dans les logs Course les tentatives Retry réelles et montre l'ouverture/récupération du Circuit Breaker. Le script ajoute des données de démonstration et des événements Axon, mais ne supprime aucun volume. Sans pauses, lance `.\microservices\scripts\demo-soutenance.ps1`.

Pour présenter individuellement les cinq scénarios de défaillance (arrêt, timeout, réponse distante invalide, coupure réseau et panne MySQL), utilise `.\microservices\scripts\demo-resilience.ps1 -PasAPas`. Le script attend Entrée avant chaque scénario, affiche les réponses observées pendant l'incident puis vérifie la récupération; il modifie temporairement des conteneurs et ne doit pas être exécuté en même temps que l'autre démonstration.

## 7. CQRS et Axon : le chemin des données

1. `POST /api/courses` valide la requête HTTP et vérifie le moniteur actif et la piste ouverte par leurs APIs REST.
2. `CourseController` crée `CreateCourseCommand` avec `instructorId` et `pisteId`, puis l'envoie avec `CommandGateway`.
3. `CourseAggregate` valide les données obligatoires et le prix.
4. L'Aggregate publie `CourseCreatedEvent`; Axon Server conserve cet événement.
5. `CourseProjection`, annoté `@EventHandler`, met à jour `course_db`.
6. `CourseQueryHandler`, annoté `@QueryHandler`, répond aux GET depuis la table de lecture, laquelle conserve aussi le `pisteId`.

Une commande n'est pas une requête : la première exprime une intention de modifier le système ; la seconde demande des données. Les tests Axon de `CourseAggregateTest` valident les règles métier sans lancer MySQL ni Axon Server. Les tests de `CourseProjectionTest` vérifient la transformation des événements en modèle lisible.

## 8. Supervision et traces

- Prometheus collecte `/actuator/prometheus` pour la Gateway et les trois services métier : Cours, Moniteur et Pistes.
- Grafana charge automatiquement la source Prometheus et un tableau simple avec débit et latence HTTP.
- Zipkin reçoit les traces produites par Sleuth dans les applications Spring ; comparez une requête Gateway avec les services traversés.
- Eureka montre les instances enregistrées ; les pages Actuator exposent les états de santé.

## 9. Lancer les tests et arrêter l'environnement

Depuis la racine du dépôt :

```powershell
Set-Location C:\Users\user\Documents\gestion-station-skii\station-ski-microservices
.\microservices\scripts\verify.ps1
```

Pour lancer uniquement les tests frontend :

```powershell
Set-Location .\front
npm ci
npm run test:ci
npm run build
```

Les tests unitaires Java sont isolés et n'ont pas besoin de MySQL ni d'Axon Server ; le build Angular valide les templates et le bundle de production.

### Analyse SonarQube (facultative)

Depuis la racine du dépôt, lancez PostgreSQL et SonarQube avec `docker compose --profile quality up -d sonarqube`. Terminez l'initialisation sur http://localhost:9001, créez un jeton SonarQube, puis fournissez-le uniquement dans la session PowerShell :

```powershell
$env:SONAR_TOKEN = "votre-token"
docker compose --profile quality run --rm sonar-scanner
```

Le rapport couvre Java et TypeScript et importe les rapports JaCoCo et LCOV générés par `scripts\verify.ps1`. Consultez `front\README.md` pour le détail des étapes, les commandes Angular et les limites de la configuration locale. Ne commitez aucun jeton ni secret.

Pour arrêter les conteneurs sans effacer les données :

```powershell
docker compose down
```

`docker compose down -v` supprime aussi les volumes MySQL et Axon : ne l'utilisez que si vous voulez détruire toutes les données locales de cette démonstration.

## 10. À préparer pour la présentation et Git/JIRA

Pour montrer votre maîtrise, nommez les trois microservices métier, dessinez le flux d'une création de cours, distinguez commande/événement/requête, expliquez pourquoi chaque microservice possède son schéma, et provoquez une panne puis le fallback. Décrivez aussi la différence entre Retry (retenter), Rate Limiter (limiter le débit) et Circuit Breaker (cesser temporairement un appel).

Pour les 2 points Git/JIRA, créez vos propres tickets, reliez chaque changement à un ticket, travaillez sur des branches, faites des commits courts et explicites, puis montrez l'historique. Ces actions ne sont pas automatisées par le projet et doivent respecter les règles données par votre enseignant.

### Limites pédagogiques à connaître

- La clé API et les identifiants `.env.example` sont faits pour une machine locale, pas pour protéger un vrai système.
- L'authentification est une clé partagée, pas un système complet de comptes/permissions OAuth2.
- MySQL partage un conteneur mais pas les schémas/propriétaires de données ; une production peut isoler davantage les serveurs et comptes.
- La projection CQRS est éventuellement cohérente : une lecture immédiatement après la commande peut être momentanément en retard.
- Le Circuit Breaker s'ouvre après plusieurs appels mesurés ; un premier appel en panne peut seulement activer Retry et fallback.
- Le backend historique et son frontend ne sont pas convertis, modifiés ni nécessaires pour lancer ce devoir. Les services de ce dossier forment un travail individuel et indépendant consacré au domaine Cours.
