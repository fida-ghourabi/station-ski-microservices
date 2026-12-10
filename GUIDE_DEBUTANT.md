# Guide complet pour construire et comprendre le projet de microservices

Ce guide est un document autonome, distinct du [README du projet](./README.md). Il explique le projet comme un cours pratique : les notions d'abord, puis les choix d'architecture, la construction des services, le démarrage, les tests et le dépannage.

Le projet se trouve dans ce dépôt indépendant `station-ski-microservices/`. Il est individuel et porte sur la gestion de cours de ski. Il reste séparé du backend et du frontend historiques. Terraform, AWS et le pipeline DevOps ne font pas partie de ce travail.

> **Important :** le but est de comprendre le code et de pouvoir l'expliquer. Ne vous contentez pas de copier les commandes : après chaque étape, vérifiez le résultat indiqué.

## Sommaire

1. [Le résultat que l'on construit](#1-le-résultat-que-lon-construit)
2. [Les mots importants, sans jargon](#2-les-mots-importants-sans-jargon)
3. [Préparer son ordinateur](#3-préparer-son-ordinateur)
4. [Comprendre l'architecture avant de coder](#4-comprendre-larchitecture-avant-de-coder)
5. [Étape 1 — Créer le projet Maven multi-modules](#5-étape-1--créer-le-projet-maven-multi-modules)
6. [Étape 2 — Ajouter la configuration centralisée](#6-étape-2--ajouter-la-configuration-centralisée)
7. [Étape 3 — Ajouter l'annuaire Eureka](#7-étape-3--ajouter-lannuaire-eureka)
8. [Étape 4 — Créer les bases et les services propriétaires](#8-étape-4--créer-les-bases-et-les-services-propriétaires)
9. [Étape 5 — Construire les APIs Moniteurs et Pistes](#9-étape-5--construire-les-apis-moniteurs-et-pistes)
10. [Étape 6 — Construire Cours avec CQRS et Axon](#10-étape-6--construire-cours-avec-cqrs-et-axon)
11. [Étape 7 — Faire communiquer Cours et Moniteurs](#11-étape-7--faire-communiquer-cours-et-moniteurs)
12. [Étape 8 — Ajouter la Gateway et sa clé API](#12-étape-8--ajouter-la-gateway-et-sa-clé-api)
13. [Étape 9 — Ajouter santé, métriques et traces](#13-étape-9--ajouter-santé-métriques-et-traces)
14. [Étape 10 — Construire les images et démarrer avec Docker](#14-étape-10--construire-les-images-et-démarrer-avec-docker)
15. [Étape 11 — Tester le système de bout en bout](#15-étape-11--tester-le-système-de-bout-en-bout)
16. [Comprendre le parcours d'une création de cours](#16-comprendre-le-parcours-dune-création-de-cours)
17. [Expériences pour comprendre la résilience](#17-expériences-pour-comprendre-la-résilience)
18. [Erreurs fréquentes et solutions](#18-erreurs-fréquentes-et-solutions)
19. [Arrêter le projet sans perdre les données](#19-arrêter-le-projet-sans-perdre-les-données)
20. [Présenter et expliquer le projet](#20-présenter-et-expliquer-le-projet)
21. [Carte des fichiers utiles](#21-carte-des-fichiers-utiles)

---

## 1. Le résultat que l'on construit

À la fin, le dépôt contient un système local composé de **trois microservices métier** :

| Service métier | Ce qu'il possède et fait | Schéma MySQL |
|---|---|---|
| Cours (`course-service`) | Crée, consulte, modifie le prix et archive un cours. Un cours référence un moniteur et une piste ; les modifications utilisent CQRS/Axon. | `course_db` |
| Moniteurs (`instructor-service`) | Crée et consulte les moniteurs et permet de les activer ou désactiver. | `instructor_db` |
| Pistes (`piste-service`) | Crée, consulte, modifie et supprime des pistes de ski. | `piste_db` |

Il y a également **trois applications Spring Cloud de soutien** :

| Application | Rôle |
|---|---|
| Config Server | Fournit les réglages centralisés des applications. |
| Eureka / Discovery Server | Tient l'annuaire des applications actuellement disponibles. |
| API Gateway | Point d'entrée HTTP commun ; protège les routes métier et les distribue. |

Cela représente **six applications Spring Boot**, dont trois microservices métier. MySQL, Axon Server, Prometheus, Grafana et Zipkin sont des composants complémentaires exécutés par Docker Compose ; ils ne sont pas des microservices métier.

### Ce que « séparé » signifie ici

Chaque microservice a son propre code, ses propres routes et son propre schéma de base. Les trois schémas sont hébergés dans un seul conteneur MySQL local pour rendre l'exercice plus simple à lancer. Cela ne signifie pas que les services partagent leurs tables : un service ne doit pas lire directement les tables métier d'un autre service.

---

## 2. Les mots importants, sans jargon

- **Application** : programme que l'on peut démarrer. Chaque microservice de ce projet est une application Spring Boot.
- **Monolithe** : application unique qui contient plusieurs responsabilités métier. Le backend historique reste intact et séparé.
- **Microservice** : petite application autonome qui possède une responsabilité métier précise. Ici, un service gère les cours, un autre les moniteurs, un autre les pistes.
- **API REST** : manière habituelle d'échanger des données par HTTP. `GET` lit, `POST` crée, `PUT` modifie et `DELETE` supprime ou archive.
- **JSON** : format de données lisible échangé par les APIs, par exemple `{"fullName":"Nadia Exemple"}`.
- **Base de données propriétaire** : le service responsable d'une donnée est le seul à écrire dans ses tables métier. Les autres lui demandent l'information par une API.
- **Relation entre services** : Cours conserve l'identifiant `pisteId` puis interroge le service Pistes pour vérifier que la piste existe et est ouverte. Ce n'est pas une clé étrangère SQL entre deux bases.
- **Config Server** : serveur qui distribue les réglages d'applications depuis des fichiers YAML.
- **Eureka** : annuaire de services. Un service annonce son nom et son adresse ; les autres peuvent le découvrir sans coder l'adresse IP.
- **API Gateway** : porte d'entrée HTTP. Le client l'appelle, puis elle dirige la requête vers le bon service.
- **Feign** : client HTTP déclaratif utilisé par Cours pour appeler Moniteurs.
- **Équilibrage de charge** : lorsqu'un service a plusieurs instances, Spring Cloud LoadBalancer en choisit une.
- **Commande** : demande de changement, telle que « créer ce cours ».
- **Événement** : fait qui s'est produit, tel que `CourseCreatedEvent`.
- **Requête** : demande de lecture, telle que « donne-moi le cours numéro X ».
- **CQRS** (*Command Query Responsibility Segregation*) : séparation du chemin qui modifie les données et du chemin qui les lit.
- **Aggregate** : objet du domaine qui vérifie les règles métier avant d'accepter une commande.
- **Projection** : composant qui transforme les événements en un modèle facile à lire.
- **Cohérence éventuelle** : après une commande acceptée, la projection peut avoir besoin d'un court instant avant de refléter le changement. Une lecture lancée immédiatement peut devoir être réessayée.
- **Retry** : retenter un appel qui a échoué.
- **Rate Limiter** : limiter le nombre d'appels permis sur une période.
- **Circuit Breaker** : interrompre temporairement les appels à une dépendance qui échoue trop souvent.
- **Fallback** : réponse de secours explicite lorsqu'une dépendance n'est pas disponible.
- **Métrique** : valeur numérique mesurée, comme le nombre de requêtes. Prometheus la collecte et Grafana la présente.
- **Trace distribuée** : suivi d'une même requête lorsqu'elle traverse plusieurs applications. Zipkin aide à visualiser ce parcours.
- **Conteneur** : environnement isolé qui exécute une application. Docker Compose démarre plusieurs conteneurs ensemble.

---

## 3. Préparer son ordinateur

### 3.1 Logiciels nécessaires

1. **Git**, pour obtenir le dépôt et enregistrer ses propres changements.
2. **Docker Desktop**, démarré avant d'utiliser Docker Compose.
3. **Java 17**, recommandé pour les tests locaux. Le code est compilé avec une cible Java 8 ; les images d'exécution utilisent Java 17.
4. **PowerShell** sous Windows.
5. **Postman**, facultatif, pour exécuter visuellement les requêtes HTTP.
6. **Maven 3.9 ou plus récent** pour exécuter les tests Java hors de Docker.
7. **VS Code**, facultatif, pour lire le code et les fichiers Markdown/YAML.

Le dépôt ne contient pas de Maven Wrapper : vérifiez que Maven et Java 17 sont installés avec `mvn -version` et `java -version`.

### 3.2 Ouvrir le bon dossier

Si le dépôt est déjà présent sur l'ordinateur, ouvrez PowerShell à sa racine. Tout le dépôt `station-ski-microservices/` est le projet isolé.

```powershell
Set-Location C:\chemin\vers\station-ski-microservices
Get-ChildItem
```

Le dernier résultat doit montrer entre autres `pom.xml`, `docker-compose.yml`, `course-service/`, `instructor-service/` et `piste-service/`.

Si vous clonez le dépôt sur un autre ordinateur, commencez par ouvrir le dossier cloné, puis utilisez les commandes relatives données dans ce guide.

---

## 4. Comprendre l'architecture avant de coder

Avant de créer des fichiers, il faut répondre à quatre questions.

### Question 1 : quelles sont les responsabilités métier ?

On sépare le domaine en trois responsabilités visibles :

1. Les cours et leurs règles : service Cours.
2. Les moniteurs et leur statut : service Moniteurs.
3. Les pistes et leurs caractéristiques : service Pistes.

Cette séparation aide à savoir **qui est propriétaire de quelle donnée** et évite de construire un service unique qui fait tout.

### Question 2 : comment un client atteint-il les services ?

Le client, Postman ou Swagger appelle la Gateway sur `http://localhost:8080`. La Gateway vérifie la clé API, puis consulte Eureka et transmet la requête au service nommé dans la route.

```text
Client / Postman
       |
       v
Gateway :8080 -- clé API + routage lb://nom-du-service
       |
       +--> course-service ----> Axon Server et course_db
       |           |
       |           +-- Feign --> Eureka --> instructor-service --> instructor_db
       |           |
       |           +-- Feign --> Eureka --> piste-service -------> piste_db
       |
       +--> instructor-service --> instructor_db
       |
       +--> piste-service -------> piste_db

Config Server :8888 --> réglages YAML
Eureka :8761       --> annuaire
Prometheus :9090   --> collecte des métriques
Grafana :3000      --> graphiques
Zipkin :9411       --> traces
```

### Question 3 : comment empêcher les services de dépendre d'adresses fixes ?

Un service s'enregistre sous un nom comme `instructor-service`. La Gateway utilise une route `lb://instructor-service`. Feign utilise le même nom. `lb://` demande à Spring Cloud de découvrir une instance et d'équilibrer les requêtes ; il ne s'agit pas d'une adresse IP écrite en dur.

### Question 4 : où sont les réglages ?

Les fichiers propres aux services sont dans `microservices/config-repo/`. Config Server les expose aux applications. Les valeurs d'environnement de Docker Compose, comme les mots de passe locaux, sont injectées au démarrage.

---

## 5. Étape 1 — Créer le projet Maven multi-modules

### Pourquoi un parent Maven ?

Il faut compiler et tester plusieurs applications ensemble, tout en produisant des JAR séparés. Le POM parent `pom.xml` :

- déclare les six modules ;
- centralise Java et les versions Spring Boot, Spring Cloud, Axon, Resilience4j et Springdoc ;
- évite que les modules choisissent accidentellement des versions incompatibles.

Chaque sous-dossier a son propre `pom.xml`. Il ne prend que les dépendances nécessaires à son rôle. Par exemple, le service Cours a des dépendances Axon, Feign et Resilience4j ; la Gateway utilise Spring Cloud Gateway.

### Structure simplifiée

```text
station-ski-microservices/
├── front/                         Interface Angular
├── microservices/                 Services et outils associés
│   ├── api-gateway/
│   ├── config-repo/
│   ├── config-server/
│   ├── course-service/
│   ├── discovery-server/
│   ├── instructor-service/
│   ├── piste-service/
│   ├── mysql/
│   ├── observability/
│   ├── postman/
│   └── scripts/
├── pom.xml
├── Dockerfile
├── docker-compose.yml
├── sonar-project.properties
├── README.md
├── GUIDE_DEBUTANT.md
└── GUIDE_SOUTENANCE.md
```

### Comment reconstruire cette étape

1. Créez un dépôt de projet séparé, nommé `station-ski-microservices`.
2. Créez un POM parent de type `pom` et déclarez les modules listés ci-dessus.
3. Donnez à chaque application un POM qui hérite du parent.
4. Ajoutez uniquement les dépendances utiles au module correspondant.
5. Compilez et testez avant d'ajouter Docker.

Dans le dépôt actuel, cette étape est déjà réalisée. Pour la vérifier depuis la racine :

```powershell
mvn -B verify
```

Le résultat attendu est `BUILD SUCCESS`. La commande part du POM parent à la racine et lance les tests de tous les modules.

---

## 6. Étape 2 — Ajouter la configuration centralisée

### Pourquoi ?

Sans serveur de configuration, chaque application doit porter ou dupliquer ses réglages : port, adresse Eureka, base, Zipkin, etc. Une erreur de duplication peut faire pointer une application vers la mauvaise base ou la mauvaise adresse.

### Comment cela fonctionne

1. `config-server/` est une application Spring Boot qui active le rôle Config Server.
2. Dans Compose, le dossier `microservices/config-repo/` est monté en lecture seule dans le conteneur.
3. Chaque application cliente inclut `spring-cloud-starter-config`.
4. Au démarrage, le client demande la configuration correspondant à son nom d'application.
5. Config Server choisit le fichier correspondant, comme `course-service.yml`.

`application.yml` fournit les valeurs communes, dont l'adresse Eureka, les endpoints Actuator et Zipkin. Les fichiers `course-service.yml`, `instructor-service.yml`, `piste-service.yml` et `api-gateway.yml` contiennent les réglages spécifiques.

Les valeurs entre `${...:...}` signifient : « prendre la variable d'environnement si elle est définie ; sinon utiliser la valeur de démonstration après les deux-points ».

Exemple : `${MYSQL_USER:station}` cherche `MYSQL_USER`, sinon utilise `station`.

### Comment vérifier

Après démarrage, Config Server doit être sain. Vous pouvez aussi demander la configuration du cours :

```powershell
Invoke-RestMethod http://localhost:8888/course-service/default
```

La réponse JSON doit contenir les propriétés de `course-service.yml`.

---

## 7. Étape 3 — Ajouter l'annuaire Eureka

### Pourquoi ?

Une application peut changer d'adresse ou avoir plusieurs instances. Coder son adresse IP dans chaque client rend le système fragile. Eureka fournit un annuaire central.

### Comment cela fonctionne

1. `discovery-server/` active le rôle Eureka Server.
2. Les applications clientes activent Eureka Client.
3. Chaque application annonce son nom et son adresse à Eureka.
4. Les clients demandent une instance par nom de service.
5. Spring Cloud LoadBalancer choisit une instance disponible.

### Comment vérifier

Ouvrez `http://localhost:8761` ou interrogez son API depuis PowerShell :

```powershell
Invoke-RestMethod `
  -Uri http://localhost:8761/eureka/apps `
  -Headers @{ Accept = 'application/json' }
```

Après que tous les conteneurs sont démarrés, la liste doit inclure `COURSE-SERVICE`, `INSTRUCTOR-SERVICE`, `PISTE-SERVICE` et `API-GATEWAY`.

---

## 8. Étape 4 — Créer les bases et les services propriétaires

### Pourquoi trois schémas ?

Si Cours et Moniteurs écrivent dans les mêmes tables, ils sont fortement attachés : une modification de table peut casser plusieurs applications. Ici :

- Cours écrit et lit son modèle de lecture dans `course_db`.
- Moniteurs gère les moniteurs dans `instructor_db`.
- Pistes gère les pistes dans `piste_db`.

Le script `microservices/mysql/init/01-databases.sql` crée ces schémas et donne les droits à l'utilisateur local. Un seul serveur MySQL contient donc trois espaces de données isolés logiquement.

### Comment une application accède à sa base

1. Le fichier YAML de l'application définit une URL JDBC et un nom d'utilisateur.
2. Docker Compose fournit les variables d'environnement correspondantes.
3. Spring Data JPA et Hibernate relient les classes Java aux tables.
4. `ddl-auto: update` met à jour le schéma pendant cette démonstration.

Un microservice ne doit pas se connecter à la base d'un autre service pour obtenir ses données. Il appelle l'API du service propriétaire.

### Important sur l'initialisation MySQL

Les scripts de `/docker-entrypoint-initdb.d` sont exécutés uniquement quand le volume MySQL est créé pour la première fois. Si un ancien volume existe, ajouter une nouvelle base dans le script ne fait pas rejouer le script. Le guide principal explique comment ajouter un schéma sans effacer les volumes existants.

---

## 9. Étape 5 — Construire les APIs Moniteurs et Pistes

Ces deux services utilisent une approche REST classique : contrôleur HTTP, validation, service/repository Spring Data JPA et base propriétaire.

### Service Moniteurs

Le contrôleur de Moniteurs se trouve dans `instructor-service/`. Il permet :

- `POST /api/instructors` : créer un moniteur ;
- `GET /api/instructors/{id}` : lire un moniteur ;
- `PUT /api/instructors/{id}/status` : changer son état actif ;
- `GET /api/instructors/instance` : afficher l'identifiant de l'instance qui répond, utile pour l'équilibrage.

Le service Cours ne lit pas `instructor_db`. Il appelle `GET /api/instructors/{id}` pour vérifier que le moniteur existe et est actif.

Exemple de création :

```powershell
$headers = @{ 'X-API-Key' = 'local-demo-key' }
$instructor = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/instructors `
  -Headers $headers -ContentType 'application/json' `
  -Body '{"fullName":"Nadia Exemple"}'
$instructor
```

Conservez `$instructor.id` : il sera utilisé lors de la création du cours.

### Service Pistes

Le contrôleur de Pistes se trouve dans `piste-service/`. Il fournit :

- `POST /api/pistes` : créer ;
- `GET /api/pistes` : lister ;
- `GET /api/pistes/{id}` : lire ;
- `PUT /api/pistes/{id}` : modifier ;
- `DELETE /api/pistes/{id}` : supprimer.

La validation métier exige un nom unique, une difficulté autorisée (`GREEN`, `BLUE`, `RED`, `BLACK`), une longueur positive et une pente entre 0 et 90 %. Chaque piste possède aussi l'état `open`. Une nouvelle piste est ouverte par défaut ; `open: false` permet de la fermer. Lors d'une mise à jour, omettre `open` conserve son état existant.

Exemple de création :

```powershell
$piste = @{
  name = 'Verte Nord'
  difficulty = 'GREEN'
  lengthKm = 3.50
  slopePercent = 12
  open = $true
} | ConvertTo-Json

$newPiste = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/pistes `
  -Headers $headers -ContentType 'application/json' -Body $piste
$newPiste
```

La réponse contient `id` et `open`. Gardez l'identifiant dans `$newPiste.id` : vous allez l'envoyer au service Cours. La piste est enregistrée dans `piste_db`; Cours ne lit jamais cette base directement.

---

## 10. Étape 6 — Construire Cours avec CQRS et Axon

Le service Cours a un flux plus riche parce qu'il illustre CQRS et l'Event Sourcing avec Axon.

### 10.1 Le chemin d'écriture

1. `CourseController` reçoit une requête HTTP et vérifie son format, y compris `pisteId`.
2. `InstructorVerificationService` valide le moniteur distant.
3. `PisteVerificationService` appelle `piste-service` par Feign et vérifie que la piste existe et est ouverte.
4. Le contrôleur crée une `CreateCourseCommand` avec un nouvel identifiant, `instructorId` et `pisteId`.
5. `CommandGateway` transmet la commande à Axon.
6. `CourseAggregate` vérifie les règles métier, notamment que les deux identifiants sont positifs.
7. Si la commande est valide, l'Aggregate publie un événement.
8. Axon Server stocke l'événement et permet de reconstruire l'état métier.

Les autres commandes sont `ChangeCoursePriceCommand` et `ArchiveCourseCommand`.

### 10.2 Le chemin de lecture

1. Axon remet les événements au `CourseProjection`.
2. La projection met à jour une table de lecture dans `course_db`.
3. `CourseQueryHandler` lit cette table quand l'API reçoit un `GET`.

Le côté écriture et le côté lecture ont donc des responsabilités différentes :

```text
POST / PUT / DELETE
       -> Commande -> Aggregate -> Event -> Axon Server
                                      |
                                      v
                                  Projection -> MySQL
                                                   |
GET -----------------------------------------------+
       -> QueryGateway -> QueryHandler -> résultat
```

### 10.3 Pourquoi la lecture peut être légèrement en retard

`POST /api/courses` répond `202 Accepted` : la commande a été acceptée. La projection traite l'événement et met à jour le modèle de lecture de façon asynchrone. Une lecture immédiate peut arriver avant cette mise à jour. Attendez un court instant et relancez le `GET`; le projet documente cette cohérence éventuelle.

### Exemple de création de cours

```powershell
$courseBody = @{
  name = 'Ski débutant'
  level = 1
  type = 'INDIVIDUAL'
  support = 'SKI'
  price = 45.00
  instructorId = $instructor.id
  pisteId = $newPiste.id
} | ConvertTo-Json

$created = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/courses `
  -Headers $headers -ContentType 'application/json' -Body $courseBody
$created
```

La réponse fournit `$created.courseId`. Après un court délai :

```powershell
Invoke-RestMethod `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)" `
  -Headers $headers
```

Pour modifier le prix puis archiver :

```powershell
Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)/price" `
  -Headers $headers -ContentType 'application/json' `
  -Body '{"price":50.00}'

Invoke-RestMethod -Method Delete `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)" `
  -Headers $headers
```

Ici, `DELETE` archive logiquement le cours : il conserve les événements et l'historique au lieu de supprimer l'événement historique.

---

## 11. Étape 7 — Faire communiquer Cours et Moniteurs

### Pourquoi faire des appels REST ?

Lorsqu'une personne demande un cours, il faut vérifier que le moniteur référencé existe et est actif, et que la piste existe et est ouverte. Cours demande ces informations à Moniteurs et Pistes, les propriétaires de ces données.

### Comment l'appel est réalisé

1. `InstructorClient` déclare un client Feign pour le nom `instructor-service`; `PisteClient` fait la même chose pour `piste-service`.
2. Eureka résout le nom vers une instance disponible.
3. Spring Cloud LoadBalancer sélectionne l'instance.
4. Feign effectue la requête HTTP et transmet la réponse au service Cours.

Le service Cours stocke uniquement les identifiants du moniteur et de la piste ; il ne copie pas leurs tables et ne crée pas de clé étrangère dans leurs bases.

### Quelles réponses attendre

- Moniteur actif : la commande de création continue.
- Moniteur inactif : la requête est refusée avec `409 Conflict`.
- Moniteur inexistant : la requête est refusée avec `404 Not Found`.
- Moniteurs indisponible : la requête retourne une erreur `503 Service Unavailable` explicite.
- Piste fermée : la requête est refusée avec `409 Conflict`.
- Piste inexistante : la requête est refusée avec `404 Not Found`.
- Service Pistes indisponible : la requête retourne une erreur `503 Service Unavailable` explicite.

---

## 12. Étape 8 — Ajouter la Gateway et sa clé API

### Pourquoi une Gateway ?

Sans Gateway, les utilisateurs doivent connaître le port et l'adresse de chaque service. Avec une Gateway, ils utilisent une seule adresse : `http://localhost:8080`.

### Les routes configurées

| Chemin demandé par le client | Service destinataire |
|---|---|
| `/api/courses/**` | `course-service` |
| `/api/instructors/**` | `instructor-service` |
| `/api/pistes/**` | `piste-service` |

La configuration utilise `lb://nom-du-service`. La Gateway consulte Eureka au lieu d'utiliser des adresses IP codées en dur.

### La clé API de démonstration

Le filtre `ApiKeyFilter` exige l'en-tête `X-API-Key` sur les routes métier. En environnement local, la valeur par défaut est `local-demo-key`.

```powershell
$headers = @{ 'X-API-Key' = 'local-demo-key' }
Invoke-RestMethod -Uri http://localhost:8080/api/pistes -Headers $headers
```

Sans cet en-tête, la Gateway répond `401 Unauthorized`. Les pages OpenAPI/Swagger sont laissées accessibles pour faciliter la documentation ; les appels métier lancés depuis Swagger doivent cependant être autorisés avec la clé.

> Cette clé est un mécanisme pédagogique local, pas un système complet d'authentification. Ne réutilisez pas la clé, les mots de passe ou les valeurs d'exemple dans un vrai service.

---

## 13. Étape 9 — Ajouter santé, métriques et traces

### Actuator et Micrometer

Spring Boot Actuator expose la santé de l'application. Micrometer publie les mesures au format Prometheus.

Les applications utilisent notamment :

- `/actuator/health` pour connaître l'état de santé ;
- `/actuator/prometheus` pour les métriques collectables.

### Prometheus et Grafana

1. Le fichier `microservices/observability/prometheus.yml` indique les services à surveiller.
2. Prometheus interroge périodiquement leurs endpoints de métriques.
3. Grafana utilise Prometheus comme source de données.
4. Le dashboard provisionné présente les mesures HTTP disponibles.

Pages locales :

- Prometheus : `http://localhost:9090`
- Grafana : `http://localhost:3000`
- Identifiant Grafana : `admin`
- Mot de passe local par défaut : valeur `GRAFANA_PASSWORD` ou démonstration dans `.env.example`

### Sleuth et Zipkin

Sleuth ajoute des identifiants de trace aux requêtes Spring. Zipkin rassemble les segments reçus et permet de voir le chemin et la durée d'une requête qui traverse Gateway, Cours et Moniteurs.

Zipkin est disponible sur `http://localhost:9411`.

### Eureka

Eureka montre les instances enregistrées sur `http://localhost:8761`. Si un service ne s'y enregistre pas, vérifiez ses journaux et la configuration reçue de Config Server.

---

## 14. Étape 10 — Construire les images et démarrer avec Docker

### Pourquoi Docker Compose ?

Le système comporte plusieurs applications et outils. Docker Compose les démarre ensemble, sur un réseau interne, dans le bon ordre et avec des noms DNS internes comme `mysql`, `config-server` ou `axon-server`.

`docker-compose.yml` décrit :

- les images et builds des applications ;
- les ports ouverts vers l'ordinateur ;
- les variables d'environnement ;
- les dépendances de démarrage et healthchecks ;
- les volumes qui conservent les données MySQL et Axon.

`Dockerfile` construit les modules Java avec Maven dans une étape de build, puis copie le JAR du module choisi dans une image Java d'exécution plus légère.

### Démarrage sous Windows

Depuis la racine du dépôt :

```powershell
Copy-Item .\.env.example .\.env
docker compose up --build -d
docker compose ps
```

Si `.env` existe déjà et contient vos valeurs locales, ne l'écrasez pas. Le premier build peut prendre plusieurs minutes parce que Maven et Docker téléchargent les dépendances et les images.

Attendez que les services Spring Boot affichent `healthy`. Certains outils peuvent uniquement apparaître `running`, car Compose n'a pas défini de healthcheck pour chacun d'eux.

### Afficher les journaux

```powershell
docker compose logs --tail 80 course-service
docker compose logs --tail 80 api-gateway
```

Pour suivre un service en direct :

```powershell
docker compose logs -f course-service
```

Appuyez sur `Ctrl+C` pour arrêter seulement l'affichage des journaux, pas les conteneurs.

### Vérifier Config Server et Gateway

```powershell
Invoke-RestMethod http://localhost:8888/actuator/health
Invoke-RestMethod http://localhost:8080/actuator/health
```

Une réponse `UP` confirme que ces applications sont joignables. Vérifiez aussi l'état des conteneurs avec `docker compose ps`.

---

## 15. Étape 11 — Tester le système de bout en bout

Faites les tests dans cet ordre : le cours dépend d'un moniteur existant.

### 15.1 Préparer les en-têtes HTTP

Dans PowerShell, conservez cette variable durant toute la démonstration :

```powershell
$headers = @{ 'X-API-Key' = 'local-demo-key' }
```

### 15.2 Créer puis lire un moniteur

```powershell
$instructor = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/instructors `
  -Headers $headers -ContentType 'application/json' `
  -Body '{"fullName":"Nadia Exemple"}'

$instructor
Invoke-RestMethod `
  -Uri "http://localhost:8080/api/instructors/$($instructor.id)" `
  -Headers $headers
```

La réponse contient un identifiant. Le garder dans `$instructor.id` permet de le passer au cours.

### 15.3 Créer, lire et modifier une piste

```powershell
$pisteBody = @{
  name = 'Verte Nord'
  difficulty = 'GREEN'
  lengthKm = 3.50
  slopePercent = 12
  open = $true
} | ConvertTo-Json

$newPiste = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/pistes `
  -Headers $headers -ContentType 'application/json' -Body $pisteBody

Invoke-RestMethod -Uri http://localhost:8080/api/pistes -Headers $headers
Invoke-RestMethod -Uri "http://localhost:8080/api/pistes/$($newPiste.id)" -Headers $headers
```

Pour vérifier la modification, envoyez tous les champs obligatoires. Comme `open` est omis, son état actuel est conservé :

```powershell
$updatedPiste = @{
  name = 'Verte Nord prolongée'
  difficulty = 'BLUE'
  lengthKm = 4.25
  slopePercent = 14
} | ConvertTo-Json

Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/pistes/$($newPiste.id)" `
  -Headers $headers -ContentType 'application/json' -Body $updatedPiste
```

### 15.4 Créer et consulter un cours

```powershell
$courseBody = @{
  name = 'Ski débutant'
  level = 1
  type = 'INDIVIDUAL'
  support = 'SKI'
  price = 45.00
  instructorId = $instructor.id
  pisteId = $newPiste.id
} | ConvertTo-Json

$created = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/courses `
  -Headers $headers -ContentType 'application/json' -Body $courseBody

$created
```

Attendez brièvement la projection avant de consulter le cours :

```powershell
Start-Sleep -Seconds 2
Invoke-RestMethod `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)" `
  -Headers $headers
```

Si la lecture arrive avant la projection et échoue, attendez encore un peu et relancez seulement le `GET`. La commande n'a pas nécessairement échoué : `202 Accepted` signifie que la commande est acceptée et que le modèle de lecture peut être en cours de mise à jour.

### 15.5 Modifier le prix et archiver le cours

```powershell
Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)/price" `
  -Headers $headers -ContentType 'application/json' `
  -Body '{"price":50.00}'

Start-Sleep -Seconds 2
Invoke-RestMethod `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)" `
  -Headers $headers

Invoke-RestMethod -Method Delete `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)" `
  -Headers $headers
```

Le prix doit être reflété dans le modèle de lecture, avec `pisteId`. L'archivage produit un événement ; le cours est conservé dans l'historique Axon.

### 15.6 Vérifier la règle « un cours exige une piste ouverte »

Après avoir terminé le parcours valide du cours, fermez la piste utilisée en envoyant une mise à jour complète :

```powershell
$closedPiste = @{
  name = 'Verte Nord prolongée'
  difficulty = 'BLUE'
  lengthKm = 4.25
  slopePercent = 14
  open = $false
} | ConvertTo-Json

Invoke-RestMethod -Method Put `
  -Uri "http://localhost:8080/api/pistes/$($newPiste.id)" `
  -Headers $headers -ContentType 'application/json' -Body $closedPiste
```

Tentez de créer un deuxième cours avec le même `$courseBody`, donc le même `pisteId`. Le résultat attendu est `409 Conflict`, car le service Pistes répond que la piste est fermée. Une piste inexistante produit `404 Not Found`; une panne du service Pistes produit `503 Service Unavailable`.

Pour supprimer la piste après cette démonstration :

```powershell
Invoke-RestMethod -Method Delete `
  -Uri "http://localhost:8080/api/pistes/$($newPiste.id)" `
  -Headers $headers
```

### 15.7 Vérifier la clé API

```powershell
try {
  Invoke-RestMethod -Uri http://localhost:8080/api/pistes
} catch {
  $_.Exception.Response.StatusCode
}
```

Le résultat attendu est `401 Unauthorized`, car cette requête volontaire ne transmet pas `X-API-Key`.

### 15.8 Tester avec Postman

1. Ouvrez Postman.
2. Importez `microservices/postman/station-ski-microservices.postman_collection.json`.
3. Choisissez `http://localhost:8080` comme Gateway et `local-demo-key` comme clé de démonstration.
4. Exécutez les requêtes dans l'ordre des dossiers. Créez la piste avant les cours et ne la supprimez qu'après leur démonstration.
5. Pour Cours, si la lecture a lieu avant la projection, attendez un peu puis relancez le `GET`.

Swagger est aussi disponible pour les APIs Cours et Pistes :

- Cours : `http://localhost:8080/swagger-ui.html`
- Pistes : `http://localhost:8080/piste-docs/swagger-ui.html`

---

## 16. Comprendre le parcours d'une création de cours

Voici exactement ce qui se passe lorsqu'on envoie le `POST /api/courses` avec `instructorId` et `pisteId` :

1. **Le client** envoie le JSON à `localhost:8080` avec `X-API-Key`.
2. **La Gateway** vérifie la clé. Sans clé valide, elle arrête la requête avec `401`.
3. **La Gateway** lit la route `/api/courses/**`, demande `course-service` à Eureka, puis transmet la requête.
4. **CourseController** vérifie le JSON et demande la vérification des deux références.
5. **Feign** demande le moniteur à `instructor-service`, découvert grâce à Eureka et équilibré par Spring Cloud LoadBalancer.
6. **Feign** demande la piste à `piste-service`, aussi découvert grâce à Eureka.
7. **InstructorVerificationService** et **PisteVerificationService** appliquent Retry, Rate Limiter et Circuit Breaker à leurs appels.
8. **PisteVerificationService** refuse une piste fermée (`409`) ou absente (`404`); une panne distante renvoie `503`.
9. **CourseController** construit une commande avec un nouvel identifiant de cours et appelle `CommandGateway`.
10. **CourseAggregate** valide les règles du cours : nom, niveau, type, support, prix et identifiants.
11. Si la commande est valide, l'Aggregate applique un événement `CourseCreatedEvent` qui contient notamment `pisteId`.
12. **Axon Server** conserve l'événement.
13. **CourseProjection** consomme l'événement et enregistre la représentation lisible, dont `pisteId`, dans `course_db`.
14. **CourseQueryHandler** répond aux `GET` à partir de cette projection.
15. **Actuator/Micrometer** expose les métriques ; Prometheus les collecte ; Sleuth envoie les traces à Zipkin.

Le point essentiel pour la démonstration orale : **une commande n'est pas une requête**. La commande exprime l'intention d'écrire. La requête lit le modèle préparé. Entre les deux, l'événement est stocké puis projeté.

---

## 17. Expériences pour comprendre la résilience

Faites ces expériences une à la fois et redémarrez le service arrêté à la fin.

### 17.1 Moniteur inactif

1. Créez un moniteur.
2. Envoyez `PUT /api/instructors/{id}/status` avec `{"active":false}`.
3. Essayez de créer un cours en utilisant son identifiant.
4. La requête doit être refusée : un cours ne doit pas référencer un moniteur inactif.
5. Remettez le statut à `true` pour continuer.

### 17.2 Service Moniteurs indisponible

```powershell
docker compose stop instructor-service
```

Tentez de créer un cours avec un moniteur. La vérification REST échoue et le fallback renvoie une erreur explicite plutôt que de prétendre que le cours est valide. Puis redémarrez :

```powershell
docker compose start instructor-service
```

### 17.3 Comprendre les trois mécanismes de résilience

Les valeurs de démonstration sont dans `microservices/config-repo/course-service.yml` :

- **Retry** : jusqu'à 3 tentatives au total, avec 500 ms entre les tentatives.
- **Rate Limiter** : au plus 5 appels sur une fenêtre d'une seconde.
- **Circuit Breaker** : observe une fenêtre de 10 appels ; après au moins 5 appels, il s'ouvre si au moins 50 % échouent, puis attend 10 secondes avant de retester.
- **Timeout Feign** : 1 seconde pour établir la connexion, 5 secondes pour lire la réponse.
- **Fallback** : si Moniteurs ne peut pas être vérifié, Cours répond `503 Service Unavailable`.

Une seule panne n'ouvre pas nécessairement le Circuit Breaker : le seuil et le nombre minimum d'appels doivent être atteints.

### 17.4 Simuler une panne de MySQL et vérifier la reprise

MySQL héberge les trois schémas métier dans un conteneur partagé. Sa panne affecte donc temporairement Cours, Moniteurs et Pistes. Pour observer le comportement sans supprimer les données :

```powershell
docker compose stop mysql
docker compose ps mysql
curl.exe -i -H "X-API-Key: local-demo-key" http://localhost:8080/api/pistes
docker compose start mysql
docker compose ps mysql
```

Pendant l'arrêt, l'API Pistes doit répondre `503 Service Unavailable` plutôt que de retourner de fausses données. Après `start`, attendez que l'état MySQL soit `healthy`, puis réessayez l'appel : l'application peut rétablir ses connexions à la base. Les données persistent dans le volume. **Ne faites pas** `docker compose down -v` pendant cette expérience.

Les services exposent également leur état sur `/actuator/health` ; il passe à `DOWN` quand leur dépendance MySQL est inaccessible. La politique `restart: unless-stopped` redémarre un conteneur si son processus s'arrête, mais Compose ne redémarre pas automatiquement un processus simplement parce que son healthcheck est `unhealthy`. Après une panne qui laisse le processus actif, consultez les journaux, rétablissez la dépendance et vérifiez les healthchecks.

### 17.5 Montrer l'équilibrage entre instances

```powershell
docker compose up -d --scale instructor-service=2

1..8 | ForEach-Object {
  Invoke-RestMethod `
    -Uri http://localhost:8080/api/instructors/instance `
    -Headers $headers
}
```

Les réponses peuvent afficher des identifiants d'instance différents. Cela illustre la découverte Eureka et l'équilibrage par nom de service.

---

## 18. Erreurs fréquentes et solutions

### `401 Unauthorized`

La requête ne contient probablement pas la clé attendue :

```powershell
$headers = @{ 'X-API-Key' = 'local-demo-key' }
```

Ajoutez `-Headers $headers` aux appels métier. `401` est normal lorsqu'on teste volontairement l'absence de clé.

### Un conteneur est `starting` ou `unhealthy`

Le premier démarrage est lent. Vérifiez les journaux et l'ordre des dépendances avant de conclure à une panne :

```powershell
docker compose ps
docker compose logs --tail 100 course-service
```

Les services attendent Config Server, Eureka et MySQL. Un démarrage simultané peut faire apparaître des erreurs temporaires de connexion ; vérifiez l'état final et les journaux les plus récents.

### Le service Cours échoue avec `NoSuchMethodError` et Guava

Axon et certaines versions de Guava doivent être compatibles. Le service Cours déclare Guava `32.1.3-jre` dans son POM pour éviter un ancien JAR Guava incompatible. Après toute modification de dépendances, reconstruisez l'image Cours :

```powershell
docker compose up --build -d course-service
```

Ne corrigez pas ce type d'erreur en supprimant arbitrairement une dépendance : comparez les versions Maven réellement résolues.

### La création de cours retourne `503`

Le service Moniteurs n'est pas joignable, Eureka n'a pas encore enregistré son instance, ou le moniteur distant est temporairement indisponible. Vérifiez :

```powershell
docker compose ps
docker compose logs --tail 80 instructor-service
Invoke-RestMethod -Uri http://localhost:8761/eureka/apps `
  -Headers @{ Accept = 'application/json' }
```

Le service ne doit pas contourner le fallback en acceptant un moniteur qu'il n'a pas pu vérifier.

### `GET /api/courses/{id}` échoue immédiatement après un `POST`

La commande de création et la projection CQRS ne sont pas synchrones. Attendez un court instant puis réessayez le `GET`. Vérifiez aussi que le `POST` a retourné `202` et un `courseId`.

### Une base manque après avoir modifié le script SQL

Les scripts MySQL ne sont joués qu'à la création initiale du volume. Pour une base manquante, suivez la commande sûre du [README](./README.md). Ne faites pas `docker compose down -v` juste pour rejouer un script : cela détruit les données du volume.

### Maven échoue

Utilisez le Maven Wrapper fourni et vérifiez le chemin du POM :

```powershell
mvn -B verify
```

Si la première exécution télécharge des dépendances, attendez qu'elle finisse. Si le message indique une version Java incompatible, vérifiez que Java 17 est installé et sélectionné dans PowerShell avec `java -version`. Vérifiez aussi que Maven est accessible avec `mvn -version`.

### Un port est déjà utilisé

Les ports locaux incluent `8080`, `8761`, `8888`, `3000`, `8024`, `9090` et `9411`. Fermez l'application qui occupe le port ou modifiez la publication de port dans Compose. Ne modifiez pas les ports internes d'un service sans mettre à jour les configurations qui le ciblent.

---

## 19. Arrêter le projet sans perdre les données

Pour arrêter les conteneurs tout en conservant les volumes MySQL et Axon :

```powershell
docker compose down
```

Pour redémarrer sans reconstruire :

```powershell
docker compose up -d
```

Pour voir l'état :

```powershell
docker compose ps
```

`docker compose down -v` supprime aussi les volumes et donc les données locales. N'utilisez cette commande que si vous voulez réellement effacer la base et les événements de la démonstration.

---

## 20. Présenter et expliquer le projet

### Proposition d'ordre pour une démonstration

1. Expliquez que le devoir est individuel et que le dépôt `station-ski-microservices/` est indépendant de l'ancien projet DevOps.
2. Nommez les trois microservices métier et leurs responsabilités.
3. Montrez que Config Server centralise les réglages et qu'Eureka recense les applications.
4. Montrez que la Gateway est le point d'entrée et qu'une requête sans clé reçoit `401`.
5. Créez un moniteur puis une piste ouverte.
6. Créez un cours lié aux deux identifiants et expliquez les appels Feign vers les services propriétaires.
7. Expliquez la commande, l'Aggregate, l'événement, Axon Server et la projection.
8. Relisez le cours après un court délai pour montrer la cohérence éventuelle CQRS.
9. Modifiez le prix puis archivez le cours.
10. Fermez la piste et montrez le refus `409` d'une nouvelle création.
11. Arrêtez Moniteurs ou Pistes et montrez le fallback `503`, puis redémarrez le service.
12. Montrez Eureka, les métriques Prometheus/Grafana et une trace Zipkin.
13. Présentez les tests et expliquez ce qu'ils vérifient.

### Questions de compréhension possibles

**Pourquoi trois services métier ?**  
Pour séparer trois responsabilités et les données qui leur appartiennent. Les services peuvent évoluer et être testés indépendamment.

**Pourquoi la Gateway ?**  
Pour donner un point d'entrée commun, router les requêtes et appliquer la clé API avant les services.

**Pourquoi Eureka ?**  
Pour découvrir les services par nom et prendre en charge plusieurs instances sans coder leurs adresses IP.

**Pourquoi Cours demande-t-il le moniteur et la piste par REST ?**  
Chaque service est propriétaire de ses données. Cours demande à Moniteurs si le moniteur est actif et à Pistes si la piste est ouverte ; il ne se connecte pas à leurs bases.

**Quelle différence entre commande, événement et requête ?**  
Une commande demande un changement ; un événement décrit un changement qui a eu lieu ; une requête lit l'état préparé.

**Pourquoi une lecture après création peut-elle attendre ?**  
Le modèle CQRS de lecture est mis à jour après le traitement de l'événement. Il existe un bref délai de cohérence éventuelle.

**Quelle différence entre Retry, Rate Limiter et Circuit Breaker ?**  
Retry réessaie ; Rate Limiter contrôle le débit ; Circuit Breaker suspend temporairement les appels à une dépendance trop souvent en échec.

### Git et JIRA

Les points Git/JIRA de la grille doivent être démontrés par votre propre travail : créez vos tickets, branches et commits en respectant les consignes du professeur. Le projet ne crée pas automatiquement des tickets ou un historique à votre place.

Une note complète ne peut pas être garantie par un guide : elle dépend de la grille complète de Classroom, de la démonstration et des critères du professeur.

---

## 21. Carte des fichiers utiles

| Fichier ou dossier | À quoi il sert |
|---|---|
| [`pom.xml`](./pom.xml) | Modules Maven et versions communes. |
| [`Dockerfile`](./Dockerfile) | Construction Maven puis image Java d'exécution pour un module. |
| [`docker-compose.yml`](./docker-compose.yml) | Services, ports, dépendances, healthchecks et volumes locaux. |
| [`microservices/config-repo/`](./microservices/config-repo/) | Configuration YAML reçue par les applications. |
| [`front/`](./front/) | Interface Angular. |
| [`microservices/config-server/`](./microservices/config-server/) | Application qui expose la configuration centralisée. |
| [`microservices/discovery-server/`](./microservices/discovery-server/) | Application Eureka. |
| [`microservices/api-gateway/`](./microservices/api-gateway/) | Routes et vérification de `X-API-Key`. |
| [`microservices/course-service/`](./microservices/course-service/) | API Cours, Aggregate, commandes, événements, projection, requêtes et tests. |
| [`microservices/instructor-service/`](./microservices/instructor-service/) | API et données des moniteurs. |
| [`microservices/piste-service/`](./microservices/piste-service/) | API et données des pistes. |
| [`microservices/mysql/init/`](./microservices/mysql/init/) | Création initiale des trois schémas. |
| [`microservices/observability/`](./microservices/observability/) | Configuration Prometheus et provisioning Grafana. |
| [`microservices/postman/`](./microservices/postman/) | Collection de requêtes de démonstration. |
| [README](./README.md) | Résumé de l'architecture, consignes rapides et démonstration. |

---

## Résumé en une phrase

Le client appelle la Gateway ; Eureka aide à trouver les services ; chaque service garde ses propres données ; Cours vérifie Moniteurs par REST, puis utilise commandes, événements et projections Axon ; Prometheus, Grafana et Zipkin rendent le système observable.
