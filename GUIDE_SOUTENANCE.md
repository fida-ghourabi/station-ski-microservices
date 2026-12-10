# Guide complet de lancement, de vérification et de soutenance

Ce guide est destiné à t'aider à lancer et expliquer le projet même si tu débutes avec les microservices. Il couvre les commandes PowerShell, le parcours métier, les vérifications, les démonstrations de résilience et ce qu'il faut montrer à l'enseignant.

Il concerne uniquement le projet indépendant du dossier `station-ski-microservices\`. Il ne lance pas et ne modifie pas le backend historique, le frontend historique, Terraform, AWS ou Jenkins.

> **À savoir avant la soutenance :** les tests et scénarios ci-dessous prouvent le comportement du code, mais ne garantissent pas une note. Il faut aussi savoir expliquer les choix avec tes propres mots et présenter tes éléments Git/Jira personnels.

## 1. Comprendre ce que tu vas lancer

Le projet contient trois microservices métier :

| Service | Responsabilité | Schéma MySQL |
|---|---|---|
| `instructor-service` | Créer, consulter et activer/désactiver les moniteurs | `instructor_db` |
| `piste-service` | Créer, consulter, modifier et supprimer les pistes | `piste_db` |
| `course-service` | Créer, lire, modifier le prix et archiver les cours | `course_db` |

Il y a aussi trois applications Spring Cloud de support :

- **Config Server** distribue la configuration des applications.
- **Eureka** sert d'annuaire où les services s'enregistrent et se découvrent.
- **API Gateway** fournit un point d'entrée commun et protège les routes métier par une clé API.

Le projet comprend également MySQL, Axon Server, l'interface Angular, Prometheus, Grafana, Zipkin et, en option, SonarQube.

Les trois bases sont des schémas distincts dans le même conteneur MySQL local. Chaque microservice reste propriétaire de ses données; il ne lit pas directement les tables métier d'un autre service.

```text
Navigateur / Postman / Swagger
             |
             v
       API Gateway :8080
         /      |       \
        v       v        v
    Cours      Pistes   Moniteurs
      |           ^        ^
      |-- Feign --|--------|
      |
      +-- Commande -> Aggregate -> Axon Server -> événement
                                              -> Projection -> course_db
      +-- Requête --------------------------------> course_db

Config Server :8888     Eureka :8761
Prometheus :9090        Grafana :3000
Zipkin :9411            Axon Server :8024
Frontend Angular :4201
```

Le fichier `README.md` reste la documentation technique du projet; ce guide explique en détail la vérification et la présentation.

## 2. Préparer l'ordinateur

### Pour lancer l'application avec Docker

1. Installer et démarrer **Docker Desktop**.
2. Vérifier que Docker Desktop utilise les conteneurs Linux.
3. Ouvrir PowerShell à la racine du dépôt.
4. Vérifier que Docker répond :

```powershell
docker version
docker compose version
```

Le premier `docker compose up --build` télécharge des images et compile les applications; il peut prendre plusieurs minutes.

### Pour lancer les tests sur l'ordinateur

Les tests locaux nécessitent :

- Node.js 24 et npm 11 pour les tests et le build Angular;
- Java/JDK et Maven pour les tests Java; le projet compile avec le niveau Java 8 et les images Docker utilisent Java 17;
- les fichiers de dépendances disponibles (la première installation nécessite Internet).

Les tests Java nécessitent Maven installé et disponible dans le `PATH` (`mvn -version`). Ce projet indépendant ne contient pas de wrapper Maven.

### Ports utilisés

Avant le démarrage, vérifie qu'aucune autre application n'utilise les ports suivants :

| Port | Utilisation |
|---:|---|
| 8080 | API Gateway |
| 4201 | Frontend Angular servi par Docker |
| 8761 | Eureka |
| 8888 | Config Server |
| 8024 | Console Axon Server |
| 9090 | Prometheus |
| 3000 | Grafana |
| 9411 | Zipkin |
| 9001 | SonarQube, profil qualité optionnel |

Les ports des microservices métier sont principalement internes au réseau Docker Compose.

## 3. Préparer puis démarrer l'environnement

Depuis la racine du dépôt :

```powershell
Set-Location C:\Users\user\Documents\gestion-station-skii\station-ski-microservices
if (-not (Test-Path .env)) {
    Copy-Item .env.example .env
}
docker compose config -q
```

### Si les conteneurs existent déjà

Dans `station-ski-microservices\`, regarde d'abord leur état :

```powershell
docker compose ps -a
```

- Si les conteneurs existent mais sont arrêtés, `docker compose start` les démarre sans les reconstruire.
- Pour démarrer tout le projet et créer les conteneurs qui manquent, lance `docker compose up -d`.
- Pour démarrer et reconstruire les images après une modification du code ou du Dockerfile, lance `docker compose up --build -d`.
- Pour démarrer les conteneurs SonarQube déjà créés dans le profil optionnel, lance `docker compose --profile quality start sonarqube-db sonarqube`.

La configuration Compose utilise `restart: always` pour les services persistants, y compris les outils de supervision et les services du profil qualité. Cela demande à Docker de relancer un conteneur après un arrêt inattendu et de le redémarrer quand le daemon Docker redémarre, tant que le conteneur existe. Pour appliquer ce réglage à des conteneurs créés avant cette modification, exécute `docker compose up -d` une fois : Compose met à jour leur configuration sans supprimer les volumes.

Un service arrêté avec `docker compose stop` ne repart pas instantanément : cette commande est un arrêt manuel. Lance `docker compose start <nom-du-service>` pour le relancer tout de suite. La politique `always` le relancera aussi après le prochain démarrage du daemon Docker si le conteneur existe toujours.

`docker compose down` supprime les conteneurs; après cette commande, `docker compose up -d` les recrée. Les données restent dans les volumes nommés, sauf si tu ajoutes `-v` (`docker compose down -v`), qui les efface.

### Qu'est-ce que tu viens de faire ?

- `Set-Location` place PowerShell dans le projet indépendant.
- `.env.example` fournit des valeurs locales de démonstration. La copie n'écrase pas un `.env` déjà personnalisé.
- `docker compose config -q` vérifie la syntaxe et les variables de la configuration avant de lancer les conteneurs.

Les valeurs de démonstration ne sont pas des mots de passe de production. Ne publie pas ton `.env`, ta clé API ou ton jeton SonarQube.

Démarre ensuite les applications :

```powershell
docker compose up --build -d
docker compose ps
```

`--build` construit les images à partir du code local. `-d` laisse les services tourner en arrière-plan. Dans `docker compose ps`, attends que les composants munis d'un healthcheck deviennent `healthy`. Un service peut prendre un moment pour démarrer et s'enregistrer dans Eureka.

Vérifie le service qui te bloque avec :

```powershell
docker compose logs --tail 80 course-service
docker compose logs --tail 80 instructor-service
docker compose logs --tail 80 piste-service
```

### Vérification rapide de l'API

La commande suivante effectue le contrôle préalable sans arrêter de service ni lancer de scénario de panne :

```powershell
.\microservices\scripts\demo-resilience.ps1 -Preflight
```

Résultat attendu : `[OK] Gateway and Course service preflight : HTTP 200`.

Si tu veux ouvrir l'interface dans un navigateur, va sur <http://localhost:4201>. Les pages de supervision et d'administration sont listées dans la section 9.

### Démarrage en étapes : ne passe pas à l'étape suivante avant le contrôle

Si tu veux comprendre quel composant démarre et repérer une erreur, utilise cette séquence. Docker Compose gère les dépendances, mais on vérifie les couches dans l'ordre où elles sont nécessaires.

**Étape 1 — Vérifier les conteneurs et leurs états**

```powershell
docker compose ps -a
```

`Up` signifie que le processus du conteneur tourne. `healthy` signifie que le healthcheck configuré répond. Un service affiché `starting` n'est pas forcément en panne : attends un peu et relance `docker compose ps`.

**Étape 2 — Vérifier MySQL et les bases**

```powershell
docker compose exec -it mysql mysqladmin ping -h localhost -uroot -p
```

Quand MySQL demande le mot de passe, utilise celui de `MYSQL_ROOT_PASSWORD` dans ton `.env` local (valeur par défaut de démonstration : `local-root-only`). Il ne faut pas afficher ni partager ce mot de passe.

Pour voir les schémas sans changer les données :

```powershell
docker compose exec -it mysql mysql -uroot -p -e "SHOW DATABASES;"
```

Les schémas attendus sont `course_db`, `instructor_db` et `piste_db`. L'application peut créer `instructor_db` ou `piste_db` au démarrage grâce à `createDatabaseIfNotExist`; `course_db` est également définie par la configuration MySQL.

**Étape 3 — Vérifier Config Server**

```powershell
Invoke-WebRequest -UseBasicParsing http://localhost:8888/actuator/health
Invoke-WebRequest -UseBasicParsing http://localhost:8888/course-service/default
```

La première commande doit indiquer une santé `UP` (HTTP 200). La seconde doit retourner une configuration JSON/YAML pour `course-service`; elle permet de vérifier que Config Server trouve le dépôt local `config-repo`.

**Étape 4 — Vérifier Eureka**

```powershell
Invoke-WebRequest -UseBasicParsing http://localhost:8761/actuator/health
Invoke-RestMethod -Headers @{ Accept = 'application/json' } `
  http://localhost:8761/eureka/apps
```

La santé doit être HTTP 200. La liste peut être vide au tout début; après le démarrage des applications, elle doit contenir `API-GATEWAY`, `COURSE-SERVICE`, `INSTRUCTOR-SERVICE` et `PISTE-SERVICE` avec l'état `UP`. Attends 10 à 30 secondes si les applications viennent de démarrer.

**Étape 5 — Vérifier les microservices métier**

```powershell
docker compose ps instructor-service piste-service course-service
docker compose logs --tail 60 instructor-service
docker compose logs --tail 60 piste-service
docker compose logs --tail 60 course-service
```

Chaque conteneur doit finir en `healthy`. Dans les logs, recherche une ligne de démarrage réussi et l'enregistrement Eureka. Une erreur `Connection refused` au premier démarrage peut être transitoire pendant que MySQL, Axon ou Eureka démarre; revérifie l'état après le démarrage complet avant de conclure à une panne.

Pour vérifier depuis l'intérieur du réseau Docker les health endpoints de chaque service :

```powershell
docker compose exec instructor-service wget -q -O - http://localhost:8082/actuator/health
docker compose exec piste-service wget -q -O - http://localhost:8083/actuator/health
docker compose exec course-service wget -q -O - http://localhost:8081/actuator/health
docker compose exec api-gateway wget -q -O - http://localhost:8080/actuator/health
```

Chaque commande doit afficher un JSON contenant `"status":"UP"`. Ces commandes testent l'état de Spring à l'intérieur du conteneur; elles ne remplacent pas les tests de routes métier.

**Étape 6 — Vérifier la Gateway et la clé**

Prépare les en-têtes pour les appels métier :

```powershell
$headers = @{ 'X-API-Key' = 'local-demo-key' }
```

La valeur doit correspondre à `GATEWAY_API_KEY` dans `.env` si tu l'as personnalisée. Vérifie ensuite l'accès protégé :

```powershell
Invoke-WebRequest -UseBasicParsing -Headers $headers `
  http://localhost:8080/actuator/health
Invoke-RestMethod -Headers $headers http://localhost:8080/api/courses
```

La Gateway doit répondre HTTP 200. La liste des cours peut être vide; une liste vide avec HTTP 200 signifie que la route fonctionne. Pour vérifier le contrôle d'accès, refais le GET sans `$headers` : il doit répondre HTTP 401.

**Étape 7 — Vérifier l'interface Angular**

```powershell
Invoke-WebRequest -UseBasicParsing http://localhost:4201/healthz
```

Attendu : HTTP 200 et le texte `ok`. Ouvre ensuite <http://localhost:4201>; attends le chargement de la page, puis vérifie que les listes apparaissent ou que l'interface affiche honnêtement un message d'erreur, plutôt que des données fictives.

**Étape 8 — Vérifier les outils complémentaires**

```powershell
Invoke-WebRequest -UseBasicParsing http://localhost:9090/-/healthy
Invoke-WebRequest -UseBasicParsing http://localhost:3000/api/health
Invoke-WebRequest -UseBasicParsing http://localhost:9411/health
```

Prometheus doit être sain, Grafana doit retourner un JSON avec `"database":"ok"`, et Zipkin doit répondre avec une page ou une réponse de santé HTTP réussie. SonarQube est optionnel; sa vérification est dans la section 12.

**Étape 9 — Utiliser le précontrôle global**

Quand les contrôles ci-dessus sont corrects :

```powershell
.\microservices\scripts\demo-resilience.ps1 -Preflight
```

Ce précontrôle vérifie les healthchecks Docker requis et un GET protégé sur Course. Il ne teste pas toutes les méthodes HTTP; le test de chaque méthode suit dans la section 5.

## 4. Préparer la clé API et les outils d'appel

Les requêtes métier passent par la Gateway et doivent porter l'en-tête `X-API-Key`. Avec la configuration locale par défaut :

```powershell
$headers = @{ 'X-API-Key' = 'local-demo-key' }
```

Si tu as changé `GATEWAY_API_KEY` dans `.env`, utilise cette valeur localement dans `$headers`; ne la mets pas dans un rapport public, un commit ou une capture d'écran.

Une bonne démonstration peut se faire de deux façons :

1. **Interface Angular** : plus visuelle pour créer et consulter les données.
2. **Postman ou PowerShell** : plus précis pour afficher les méthodes HTTP et les codes `201`, `202`, `401`, `409` ou `503`.

La collection Postman du projet se trouve dans `microservices\postman\station-ski-microservices.postman_collection.json`. Swagger est également disponible via la Gateway :

- Cours : <http://localhost:8080/swagger-ui.html>
- Pistes : <http://localhost:8080/piste-docs/swagger-ui.html>

Dans Swagger, utilise **Authorize** pour ajouter la clé API lorsque l'opération appelle une route métier.

## 5. Démontrer le parcours métier de bout en bout

Cette démonstration montre les trois services métier et la règle importante : un cours ne peut être créé que pour un moniteur actif et une piste ouverte.

Les étapes qui suivent vérifient **chaque route métier une par une**. Utilise-les comme un cahier de tests manuel : lance une commande, compare le résultat attendu, puis passe à la suivante. Elles passent par la Gateway, comme l'interface et Postman.

### Avant les appels : préparer une session PowerShell

Reste dans `station-ski-microservices\`. Initialise les variables une seule fois :

```powershell
$ErrorActionPreference = 'Stop'
$baseUrl = 'http://localhost:8080'
$headers = @{ 'X-API-Key' = 'local-demo-key' }
$suffix = Get-Date -Format 'yyyyMMdd-HHmmss'
```

Si tu as personnalisé `GATEWAY_API_KEY`, remplace `local-demo-key` par la valeur de ton fichier `.env`. Le suffixe rend uniques les noms créés pendant les tests.

Un résultat commençant par `Invoke-RestMethod` et contenant des champs JSON est une réponse réussie. En règle générale, les codes attendus sont indiqués à côté de la commande. Si une commande s'arrête sur une erreur, **ne continue pas le bloc** : lis le message, vérifie les services dans la section 3, puis reprends au dernier test réussi.

### A. Tester toutes les routes du service Moniteurs

Le contrôleur expose la création, la consultation par ID, la modification de statut et l'endpoint de diagnostic de l'instance. Il n'expose pas de route de liste ni de suppression.

**A1 — Créer un moniteur**, attendu `201 Created` :

```powershell
$instructor = Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/api/instructors" `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ fullName = "Moniteur $suffix" } | ConvertTo-Json)
$instructor
$instructorId = $instructor.id
```

Vérifie qu'un identifiant numérique est affiché et conservé dans `$instructorId`.

**A2 — Consulter ce moniteur**, attendu `200 OK` :

```powershell
Invoke-RestMethod -Method Get `
  -Uri "$baseUrl/api/instructors/$instructorId" -Headers $headers
```

Le `id` doit correspondre à `$instructorId` et `active` doit être `true`.

**A3 — Désactiver le moniteur**, attendu `200 OK` :

```powershell
$inactive = Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/api/instructors/$instructorId/status" `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ active = $false } | ConvertTo-Json)
$inactive
```

La réponse doit afficher `"active": false`.

**A4 — Réactiver le moniteur**, attendu `200 OK` :

```powershell
$instructor = Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/api/instructors/$instructorId/status" `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ active = $true } | ConvertTo-Json)
$instructor
```

La réponse doit afficher `"active": true`. Le remettre actif est nécessaire avant la création du cours.

**A5 — Identifier l'instance Moniteurs qui répond**, attendu `200 OK` :

```powershell
Invoke-RestMethod -Method Get `
  -Uri "$baseUrl/api/instructors/instance" -Headers $headers
```

La réponse contient une propriété `instance`. Plus loin, le test Load Balancer répétera cette requête avec deux répliques.

### B. Tester toutes les routes du service Pistes

Le service Pistes expose création, liste, consultation par ID, modification et suppression.

**B1 — Créer une piste**, attendu `201 Created` :

```powershell
$piste = Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/api/pistes" `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{
      name = "Piste $suffix"
      difficulty = 'GREEN'
      lengthKm = 3.5
      slopePercent = 12
      open = $true
  } | ConvertTo-Json)
$piste
$pisteId = $piste.id
```

Note l'identifiant numérique dans `$pisteId`.

**B2 — Lister les pistes**, attendu `200 OK` :

```powershell
$pistes = Invoke-RestMethod -Method Get `
  -Uri "$baseUrl/api/pistes" -Headers $headers
$pistes
```

La réponse est une liste JSON; elle doit inclure la piste dont l'ID est `$pisteId`.

**B3 — Consulter une piste précise**, attendu `200 OK` :

```powershell
Invoke-RestMethod -Method Get `
  -Uri "$baseUrl/api/pistes/$pisteId" -Headers $headers
```

**B4 — Modifier la piste**, attendu `200 OK` :

```powershell
$pisteBody = @{
    name = "Piste $suffix modifiee"
    difficulty = 'BLUE'
    lengthKm = 4.25
    slopePercent = 14
    open = $true
}
$piste = Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/api/pistes/$pisteId" `
  -Headers $headers -ContentType 'application/json' `
  -Body ($pisteBody | ConvertTo-Json)
$piste
```

Vérifie que la difficulté est devenue `BLUE` et que `open` reste `true`.

**B5 — Tester le refus d'une piste fermée** :

```powershell
$closedBody = @{
    name = $piste.name
    difficulty = $piste.difficulty
    lengthKm = $piste.lengthKm
    slopePercent = $piste.slopePercent
    open = $false
}
$piste = Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/api/pistes/$pisteId" `
  -Headers $headers -ContentType 'application/json' `
  -Body ($closedBody | ConvertTo-Json)
$piste
```

La modification doit répondre `200 OK` avec `"open": false`. Garde la piste fermée pour le test négatif de création de cours, puis rouvre-la avant de créer le cours valide.

### C. Tester toutes les routes du service Cours

Le contrôleur expose la création, la liste, la lecture par ID, la modification du prix et l'archivage logique. La création vérifie d'abord Moniteurs et Pistes par REST.

**C1 — Prouver qu'une piste fermée interdit la commande** :

```powershell
$courseBody = @{
    name = "Cours refuse $suffix"
    level = 1
    type = 'INDIVIDUAL'
    support = 'SKI'
    price = 45.00
    instructorId = $instructorId
    pisteId = $pisteId
} | ConvertTo-Json

$status = 0
try {
    Invoke-RestMethod -Method Post -Uri "$baseUrl/api/courses" `
      -Headers $headers -ContentType 'application/json' -Body $courseBody
}
catch {
    if ($_.Exception.Response) {
        $status = [int]$_.Exception.Response.StatusCode
    }
    else {
        throw
    }
}
if ($status -ne 409) {
    throw "Attendu HTTP 409 pour la piste fermée, reçu HTTP $status."
}
Write-Host 'OK : piste fermée refusée avec HTTP 409.'
```

Ce test doit afficher `HTTP 409`. Si tu obtiens `503`, regarde si Course a trouvé Instructor et Pistes; `503` indique une dépendance indisponible, pas le refus métier normal de la piste fermée.

**C2 — Rouvrir la piste**, attendu `200 OK` :

```powershell
$openBody = @{
    name = $piste.name
    difficulty = $piste.difficulty
    lengthKm = $piste.lengthKm
    slopePercent = $piste.slopePercent
    open = $true
}
$piste = Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/api/pistes/$pisteId" `
  -Headers $headers -ContentType 'application/json' `
  -Body ($openBody | ConvertTo-Json)
```

**C3 — Créer le cours valide**, attendu `202 Accepted` :

```powershell
$courseBody = @{
    name = "Cours valide $suffix"
    level = 1
    type = 'INDIVIDUAL'
    support = 'SKI'
    price = 45.00
    instructorId = $instructorId
    pisteId = $pisteId
}
Start-Sleep -Seconds 1
$created = Invoke-RestMethod -Method Post `
  -Uri "$baseUrl/api/courses" `
  -Headers $headers -ContentType 'application/json' `
  -Body ($courseBody | ConvertTo-Json)
$created
$courseId = $created.courseId
```

La réponse `202` contient un identifiant UUID dans `$courseId`. Le `Start-Sleep` évite de lancer le test en rafale : Rate Limiter autorise au plus cinq vérifications par seconde.

**C4 — Lister les cours**, attendu `200 OK` :

```powershell
$courses = Invoke-RestMethod -Method Get `
  -Uri "$baseUrl/api/courses" -Headers $headers
$courses
```

La réponse est la liste du modèle de lecture CQRS. Tu peux voir un délai de quelques instants avant qu'un nouveau cours apparaisse.

**C5 — Lire le cours créé**, attendu `200 OK` après projection :

```powershell
Start-Sleep -Seconds 2
$course = Invoke-RestMethod -Method Get `
  -Uri "$baseUrl/api/courses/$courseId" -Headers $headers
$course
```

Vérifie les champs `courseId`, `instructorId` et `pisteId`. Si l'API répond temporairement `404` juste après `202`, attends une seconde et refais uniquement ce GET : la projection consomme l'événement de manière asynchrone.

**C6 — Modifier le prix**, attendu `202 Accepted` :

```powershell
$priceChange = Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/api/courses/$courseId/price" `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ price = 50.00 } | ConvertTo-Json)
$priceChange
```

Attends brièvement puis relis `GET /api/courses/$courseId` pour constater la mise à jour projetée :

```powershell
Start-Sleep -Seconds 2
Invoke-RestMethod -Method Get `
  -Uri "$baseUrl/api/courses/$courseId" -Headers $headers
```

**C7 — Archiver le cours**, attendu `202 Accepted` :

```powershell
$archived = Invoke-RestMethod -Method Delete `
  -Uri "$baseUrl/api/courses/$courseId" -Headers $headers
$archived
```

Cette suppression est logique : elle publie un événement d'archivage et garde l'historique; elle n'efface pas immédiatement l'événement Axon.

### D. Nettoyer seulement les données d'essai

Une fois le cours archivé, tu peux supprimer la piste créée pour cet essai (`204 No Content`) :

```powershell
Invoke-RestMethod -Method Delete `
  -Uri "$baseUrl/api/pistes/$pisteId" -Headers $headers
```

Le contrôleur Moniteurs ne propose pas de suppression. Pour ne pas laisser un moniteur d'essai actif, désactive-le :

```powershell
Invoke-RestMethod -Method Put `
  -Uri "$baseUrl/api/instructors/$instructorId/status" `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ active = $false } | ConvertTo-Json)
```

Ces opérations ne suppriment pas les volumes ni les anciennes données. Ne lance jamais `docker compose down -v` comme méthode de nettoyage ordinaire.

### Parcours intégré condensé (récapitulatif des tests ci-dessus)

Si tu veux juste rejouer le flux principal après avoir testé les routes séparément, utilise le parcours condensé ci-dessous. Il reprend Moniteur → Piste ouverte → commande Cours → lecture projetée → refus piste fermée. Pour tester chaque méthode individuellement, suis les étapes A1 à D ci-dessus.

```powershell
$suffix = Get-Date -Format 'yyyyMMdd-HHmmss'
$instructor = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/instructors `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{ fullName = "Moniteur Demo $suffix" } | ConvertTo-Json)
$instructor
```

La réponse doit contenir l'identifiant du moniteur. Garde `$instructor.id` : le service Cours l'utilisera pour vérifier le moniteur auprès de `instructor-service`.

### Étape B — Créer une piste ouverte

```powershell
$piste = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/pistes `
  -Headers $headers -ContentType 'application/json' `
  -Body (@{
      name = "Piste Demo $suffix"
      difficulty = 'GREEN'
      lengthKm = 3.5
      slopePercent = 12
      open = $true
  } | ConvertTo-Json)
$piste
```

La réponse attendue est `201 Created`. La piste possède un identifiant généré dans son propre service et sa propre base.

### Étape C — Envoyer la commande de création du cours

```powershell
$courseBody = @{
    name = "Cours Demo $suffix"
    level = 1
    type = 'INDIVIDUAL'
    support = 'SKI'
    price = 45.00
    instructorId = $instructor.id
    pisteId = $piste.id
} | ConvertTo-Json

$created = Invoke-RestMethod -Method Post `
  -Uri http://localhost:8080/api/courses `
  -Headers $headers -ContentType 'application/json' -Body $courseBody
$created
```

Résultat attendu : `202 Accepted` avec un `courseId`. Le `202` signifie que la commande est acceptée; ce n'est pas encore la confirmation que la projection de lecture est déjà disponible.

### Étape D — Lire le cours projeté

Axon enregistre l'événement et la projection met à jour le modèle de lecture de façon asynchrone. Attends un instant puis lis le cours :

```powershell
Start-Sleep -Seconds 2
Invoke-RestMethod `
  -Uri "http://localhost:8080/api/courses/$($created.courseId)" `
  -Headers $headers
```

Résultat attendu : `200 OK`, avec les champs du cours et notamment `instructorId` et `pisteId`. Si la projection n'est pas encore arrivée, attends une seconde et refais le GET; ne recrée pas immédiatement le cours.

### Étape E — Prouver la règle de piste fermée

Ferme la piste en conservant ses autres champs obligatoires :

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

Essaie ensuite de créer un second cours avec le même `$courseBody`. Le service doit refuser la piste fermée avec `409 Conflict` :

```powershell
try {
    Invoke-RestMethod -Method Post `
      -Uri http://localhost:8080/api/courses `
      -Headers $headers -ContentType 'application/json' -Body $courseBody
    throw 'La piste fermée n''a pas été refusée comme prévu.'
}
catch {
    if ($_.Exception.Response) {
        Write-Host "Code HTTP reçu : $([int]$_.Exception.Response.StatusCode)"
    }
    else {
        throw
    }
}
```

Explique que l'API du service Cours demande directement au propriétaire Pistes si cette piste est ouverte. Elle ne lit pas la base de Pistes.

### Étape F — Prouver la sécurité de la Gateway

Sans en-tête API, la route métier doit répondre `401 Unauthorized` :

```powershell
try {
    Invoke-RestMethod -Uri http://localhost:8080/api/courses
}
catch {
    if ($_.Exception.Response) {
        Write-Host "Code HTTP reçu : $([int]$_.Exception.Response.StatusCode)"
    }
}
```

## 6. Expliquer et montrer CQRS/Axon dans le code

Présente les fichiers dans cet ordre, en suivant un seul parcours plutôt que de montrer tout le dépôt :

1. `course-service\src\main\java\com\example\station\course\api\CourseController.java` reçoit `POST /api/courses`, valide la requête et vérifie les identifiants distants.
2. `course-service\src\main\java\com\example\station\course\instructor\InstructorClient.java` et les clients Pistes montrent les appels REST Feign vers les services nommés dans Eureka.
3. `course-service\src\main\java\com\example\station\course\domain\CourseAggregate.java` traite la commande et applique les règles métier.
4. L'événement `CourseCreatedEvent` décrit un fait métier qui a eu lieu.
5. `course-service\src\main\java\com\example\station\course\query\CourseProjection.java` reçoit l'événement et met à jour le modèle de lecture dans MySQL.
6. `CourseQueryHandler` répond aux GET depuis ce modèle de lecture.
7. Axon Server conserve les événements; sa console est sur <http://localhost:8024>.

Explication simple à dire :

> « Une commande exprime une demande de changement. L'Aggregate valide cette demande et publie un événement. La projection transforme cet événement en données prêtes à lire. Le GET lit ce modèle séparé. C'est pour cela que le POST peut répondre `202` avant que le GET ne voie immédiatement le cours. »

Ne dis pas qu'Axon appelle les autres microservices : dans ce projet, les vérifications Moniteur/Piste sont des appels REST synchrones avant l'envoi de la commande CQRS.

## 7. Montrer Eureka et le Load Balancer

Ouvre <http://localhost:8761>. Eureka doit afficher les applications enregistrées, notamment `COURSE-SERVICE`, `INSTRUCTOR-SERVICE`, `PISTE-SERVICE` et `API-GATEWAY`.

### Démonstration rapide : `demo-soutenance.ps1`

Depuis `station-ski-microservices\`, lance :

```powershell
.\microservices\scripts\demo-soutenance.ps1 -PasAPas
```

Le mode `-PasAPas` est recommandé devant le professeur : le script affiche l'objectif, l'action et la preuve attendue, puis attend que tu appuies sur Entrée avant chaque étape. Lis la ligne `[PREUVE]` ou `[OK]` après chaque action et explique ce qu'elle démontre. `Ctrl+C` permet d'interrompre le script.

Pour exécuter le même parcours sans pauses :

```powershell
.\microservices\scripts\demo-soutenance.ps1
```

Ne lance pas ce script en parallèle d'un autre scénario de résilience. Il ajoute des données horodatées dans MySQL/Axon. Il augmente temporairement le nombre d'instances Instructor et isole temporairement son réseau, puis restaure le nombre initial et le réseau à la fin. Les données créées restent dans les volumes.

Présente le script comme un parcours de preuves, pas comme une boîte noire :

| Ordre affiché | Ce que le script fait | Preuve à lire/montrer | Comment l'expliquer |
|---|---|---|---|
| `ÉTAPE 0/4` | Vérifie la santé des services et lit `/api/courses`. | `[OK] ... HTTP 200` | « Je confirme que l'environnement marche avant de provoquer quoi que ce soit. » |
| `Préparation` | Crée un moniteur et une piste ouverte, puis deux instances Instructor enregistrées dans Eureka. | `[PREUVE] instructorId=..., pisteId=...`; les deux instances sont saines. | « Ces données servent de références valides au cours; les deux instances permettent de rendre l'équilibrage visible. » |
| `ÉTAPE 1/4` | Lit Moniteur et Piste par REST, envoie `POST /api/courses`, puis attend la projection CQRS et fait un GET. | Deux GET REST `200`, `POST=202`, `GET=200`, `courseId`, `instructorId`, `pisteId`. | « Course valide Moniteur et Piste par Feign/REST avant d'envoyer la commande. L'événement Axon alimente ensuite le modèle lu par le GET. » |
| `ÉTAPE 2/4` | Envoie plusieurs GET `/api/instructors/instance` via la Gateway alors que deux instances Moniteurs sont enregistrées dans Eureka. | Deux lignes `[RÉPONSE LOAD BALANCER]` avec des noms d'instances distincts. | « Les deux instances ont réellement répondu aux requêtes de la Gateway; Eureka les découvre et Spring Cloud LoadBalancer répartit les appels. » |
| `ÉTAPE 3/4` | Envoie 12 créations en parallèle, avec un quota configuré à 5 vérifications par seconde et par service distant. | Résultat HTTP de chacune des 12 demandes, puis compteurs `202` et `429`; le script s'arrête si aucun `429` n'est observé. | « `429 Too Many Requests` est le refus réel du Rate Limiter. Le quota porte sur les appels de vérification Moniteurs/Pistes, pas sur tout le trafic de la Gateway. » |
| `ÉTAPE 4/4` | Isole Moniteurs du réseau, lit ses événements Retry dans les logs Course, puis montre l'état Circuit Breaker et la récupération. | Logs `[TRACE RETRY]` pour les réessais 1, 2 et 3, pause effective `500 ms`, métrique `failed_with_retry`, état `OPEN`, compteur d'appels bloqués, puis trois sondes `202` et retour `CLOSED`. | « Pour chaque appel en échec, les traces prouvent l'appel initial suivi de trois réessais, chacun espacé de 500 ms : quatre tentatives au total. Circuit Breaker bloque ensuite les appels et teste la reprise. » |
| `REMISE EN ETAT` | Restaure le nombre initial d'instances, le réseau et la découverte Gateway. | `[OK] Environnement restauré.` | « La démonstration ne laisse pas volontairement le service isolé ni l'échelle modifiée. » |

Lis les lignes `[PREUVE]` ou `[OK]` à voix haute, puis explique leur signification. Ne présente pas seulement le code de sortie du script : les identifiants, codes HTTP, noms d'instances et métriques sont les éléments vérifiables.

Ce que tu peux dire pour résumer Eureka et le Load Balancer :

> « Le client Feign demande `instructor-service` par son nom logique. Eureka fournit les instances disponibles et Spring Cloud LoadBalancer choisit une instance; le code n'a pas besoin de connaître à l'avance l'adresse IP du conteneur. »

L'endpoint `/api/instructors/instance` renvoie le nom de l'instance qui a répondu. Il sert à rendre la répartition visible pendant la démonstration.

## 8. Montrer Retry, Rate Limiter et Circuit Breaker

La configuration à montrer se trouve dans `microservices\config-repo\course-service.yml`. Les paramètres actuellement utilisés sont :

| Mécanisme | Réglage | Explication |
|---|---|---|
| Retry | `maxAttempts: 4`, `waitDuration: 500ms` | Un appel initial, puis jusqu'à trois réessais avec une pause de 500 ms entre chaque réessai. |
| Timeout Feign | connexion 1 s, réponse 5 s par tentative | Une réponse lente peut prendre plus de 5 s au total, car plusieurs tentatives peuvent être effectuées. |
| Rate Limiter | 5 permissions par seconde, attente 0 | Au-delà du quota, le service refuse rapidement la vérification avec HTTP `429`. Il protège les appels de vérification Moniteurs/Pistes du service Cours, pas tout le trafic de la Gateway. Ces refus ne sont pas comptés comme des pannes par le Circuit Breaker. |
| Circuit Breaker | fenêtre 10 appels, minimum 5, seuil 50 % | Après assez d'échecs, il s'ouvre et bloque temporairement les appels; il attend 10 s puis permet 3 sondes en demi-ouverture. |
| Fallback | réponse explicite `503` en cas d'indisponibilité | Le système ne prétend pas qu'un moniteur ou une piste est valide si le service distant ne répond pas. |

Dans `demo-soutenance.ps1`, annonce l'expérience avant de lire son résultat :

1. **Rate Limiter (`ÉTAPE 3/4`)** — « J'envoie 12 créations en parallèle. » Montre chaque code HTTP puis les totaux `202`/`429`. Les `429` sont vérifiés sur les réponses de l'API en direct; un `503` n'est pas attribué au Rate Limiter.
2. **Retry (`ÉTAPE 4/4`)** — « Je coupe la communication avec Moniteurs. » Le service Cours journalise chaque événement Retry effectif. Montre les lignes `[TRACE RETRY]` des réessais 1, 2 et 3 et leur délai observé `500 ms`, ainsi que la hausse du compteur `failed_with_retry`. `maxAttempts: 4` signifie un appel initial et jusqu'à trois réessais.
3. **Circuit Breaker (`ÉTAPE 4/4`)** — Montre l'état `OPEN` et le compteur des appels bloqués, puis la reconnexion, les trois sondes réussies et le retour à `CLOSED`.

Ne confonds pas les mécanismes :

- **Retry** : « Je réessaie un appel qui a échoué. »
- **Rate Limiter** : « Je limite le nombre d'appels admis sur une durée. »
- **Circuit Breaker** : « J'arrête momentanément d'appeler une dépendance qui échoue trop souvent. »

Les événements de réessai sont écrits par `course-service\src\main\java\com\example\station\course\RetryAttemptLogger.java`, puis lus par le script dans les journaux du conteneur Course. Il s'agit des événements réellement émis par Resilience4j, avec le numéro de tentative et le délai configuré, pas d'un nombre calculé uniquement par le script.

## 9. Tester les cinq catégories de défaillance

Le script complet est distinct du parcours rapide. Pour présenter chaque panne une par une, lance le mode interactif :

```powershell
.\microservices\scripts\demo-resilience.ps1 -PasAPas
```

Appuie sur Entrée seulement après avoir expliqué l'action et la preuve attendue; chaque scénario affiche le résultat réellement observé pendant l'incident puis vérifie la récupération. `Ctrl+C` interrompt l'exécution. Sans pauses, utilise `.\microservices\scripts\demo-resilience.ps1`.

Lance-le depuis `station-ski-microservices\`, lorsque les services sont sains et seulement si l'enseignant demande les scénarios complets. Il arrête, met en pause ou isole temporairement des conteneurs; il est beaucoup plus long que la démonstration rapide. Ne lance pas les deux scripts en même temps.

| Étape | Action | Preuve observée | Ce qu'il faut expliquer |
|---|---|---|
| `ÉTAPE 0/5` | Vérifie la santé des services et lit les cours avant toute panne. | HTTP `200` avant incident. | « Le point de départ est fonctionnel. » |
| `SCÉNARIO 1/5` | Arrête Moniteurs, tente un POST de cours, puis le redémarre. | HTTP `503` pendant l'arrêt et HTTP `202` après récupération. | « Sans Moniteurs, Course refuse de valider la commande; après reprise, la création fonctionne. » |
| `SCÉNARIO 2/5` | Met Moniteurs en pause pendant un POST puis le reprend automatiquement. | HTTP `503` et durée mesurée supérieure à 5 s. | « Le timeout Feign est de 5 s par tentative; Retry peut rallonger la durée totale. » |
| `SCÉNARIO 3/5` | Envoie un POST HTTP à MockMvc et simule des réponses avec des identifiants incohérents : demandé `12`, reçu `13` pour Moniteurs; demandé `7`, reçu `8` pour Pistes. | `CourseControllerRemoteFailureTest` vérifie HTTP `502` et qu'aucune commande CQRS n'est envoyée; les tests de service vérifient le rejet des réponses incohérentes. | « La réponse externe ne correspond pas à l'identifiant demandé; Course renvoie `502 Bad Gateway` et ne crée pas de cours. Le test isole cette réponse simulée sans corrompre un service actif. » |
| `SCÉNARIO 4/5` | Coupe temporairement le réseau Docker de Moniteurs, envoie un POST, reconnecte le conteneur avec son alias Eureka, puis refait le POST. | HTTP `503` pendant la coupure et HTTP `202` après récupération. Aucune URL de configuration n'est modifiée. | « J'injecte une vraie coupure réseau, puis restaure le réseau et vérifie que la communication REST refonctionne. » |
| `SCÉNARIO 5/5` | Arrête MySQL, envoie GET `/api/courses`, redémarre la base, puis refait le GET. | HTTP `503` pendant l'arrêt et HTTP `200` après récupération. | « Sans base, la lecture est indisponible; elle refonctionne quand MySQL revient. » |
| `REMISE EN ÉTAT` | Reprend/reconnecte les services modifiés. | `[OK] Les services modifiés ont été restaurés.` | « Aucun volume de données n'a été supprimé. » |

Pour chaque panne, explique les deux états : **pendant la panne** et **après récupération**. Le scénario 1 attend volontairement 90 secondes après le redémarrage d'Instructor, pour laisser Eureka et le cache de découverte des clients se mettre à jour; le script affiche cette attente.

Le script crée des moniteurs, des pistes et des cours de démonstration horodatés. Les événements acceptés sont conservés dans Axon. Il ne supprime pas les volumes MySQL/Axon. Utilise-le sur l'environnement local de démonstration, pas pendant qu'une autre personne utilise ces données.

Si le terminal s'arrête de façon inattendue, commence par vérifier l'état et restaurer les services :

```powershell
docker compose ps
docker compose up -d
.\microservices\scripts\demo-resilience.ps1 -Preflight
```

Ne supprime pas les données pour résoudre une panne : **n'utilise pas `docker compose down -v`**. Cette commande efface les volumes de démonstration.

## 10. Vérifier Prometheus, Grafana, Zipkin et la santé

### Eureka et Config Server

- Eureka : <http://localhost:8761> — montre quelles instances sont enregistrées.
- Configuration centralisée Cours : <http://localhost:8888/course-service/default> — permet de vérifier que Config Server publie la configuration.

### Prometheus

Ouvre <http://localhost:9090/targets>. Les cibles des services `api-gateway`, `course-service`, `instructor-service` et `piste-service` doivent être `UP`.

Dans l'onglet de requête Prometheus, tu peux chercher :

```promql
up
```

Pour les mécanismes Resilience4j :

```promql
resilience4j_retry_calls_total{name="instructorService"}
resilience4j_ratelimiter_available_permissions{name="instructorService"}
resilience4j_circuitbreaker_state{name="instructorService",state="open"}
resilience4j_circuitbreaker_not_permitted_calls_total{name="instructorService"}
```

Une valeur `open` à `1` signifie que le Circuit Breaker est ouvert; après une récupération réussie, la valeur `closed` doit être à `1`.

### Grafana

Ouvre <http://localhost:3000>. Utilise l'identifiant `admin` et le mot de passe configuré dans ton `.env` local. Le datasource Prometheus et le tableau de bord sont provisionnés par le projet.

Montre une courbe ou une valeur, pas seulement la page d'accueil : explique que Prometheus collecte des mesures numériques et que Grafana les visualise.

### Zipkin

Ouvre <http://localhost:9411>, sélectionne un service et affiche une trace récente. Une trace aide à voir quels services ont été traversés par une requête et où le temps a été consommé.

### Autres preuves

- Axon Server : <http://localhost:8024> — montre le composant utilisé pour conserver les événements.
- Frontend : <http://localhost:4201> — montre les écrans et les erreurs API réelles.
- Actuator et `docker compose ps` — montrent les états de santé des conteneurs.

## 11. Exécuter les tests automatisés

Depuis `station-ski-microservices\`, la commande recommandée est :

```powershell
.\microservices\scripts\verify.ps1
```

Elle installe les dépendances frontend avec `npm ci`, exécute les tests Angular, construit le frontend puis lance `mvn verify` pour tous les modules Java.

Les commandes séparées sont :

```powershell
Set-Location .\front
npm ci
npm run test:ci
npm run build
Set-Location ..
mvn -B verify
```

Maven doit être installé et disponible dans le `PATH`; depuis la racine de ce projet, la commande équivalente est :

```powershell
mvn -B verify
```

Sur une machine avec peu de mémoire disponible pendant que Docker tourne, limite les workers Angular dans la même fenêtre PowerShell :

```powershell
$env:NG_BUILD_MAX_WORKERS = '1'
$env:NODE_OPTIONS = '--max-old-space-size=512'
.\microservices\scripts\verify.ps1
Remove-Item Env:NG_BUILD_MAX_WORKERS -ErrorAction SilentlyContinue
Remove-Item Env:NODE_OPTIONS -ErrorAction SilentlyContinue
```

Dans cette copie active, la vérification complète Java `mvn -B verify` a réussi (**41 tests, 0 échec ni erreur**). Les tests frontend `npm run test:ci` ont aussi réussi (**12 tests**) et `npm run build` a produit le build de production. Relance `.\microservices\scripts\verify.ps1` après toute modification avant la soutenance; les résultats d'une autre copie du projet ne prouvent pas que celle-ci a été testée.

## 12. Exécuter SonarQube et contrôler le Quality Gate

SonarQube est optionnel et gourmand en mémoire. Le profil de qualité démarre SonarQube et sa base PostgreSQL :

```powershell
docker compose --profile quality up -d sonarqube
docker compose ps
```

Attends que <http://localhost:9001> affiche SonarQube prêt. Au premier lancement, termine la configuration demandée, connecte-toi puis crée un token dans **My Account > Security**.

Dans PowerShell, depuis `station-ski-microservices\`, saisis le token de façon masquée pour cette seule session. Ne le mets pas dans `.env`, dans le code, dans un ticket ou dans Git :

```powershell
$secureToken = Read-Host 'Token SonarQube' -AsSecureString
$tokenPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureToken)
try {
    $env:SONAR_TOKEN = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($tokenPointer)
    docker compose --profile quality run --rm sonar-scanner
    if ($LASTEXITCODE -ne 0) {
        throw "Le scanner SonarQube a échoué avec le code $LASTEXITCODE."
    }
}
finally {
    Remove-Item Env:SONAR_TOKEN -ErrorAction SilentlyContinue
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($tokenPointer)
    $secureToken.Dispose()
}
```

L'analyse utilise `sonar-project.properties` et les rapports JaCoCo/LCOV générés par les tests. Après le scan :

1. ouvre <http://localhost:9001>;
2. ouvre le projet **Station Ski Microservices**;
3. vérifie que l'analyse la plus récente apparaît avec l'heure actuelle;
4. ouvre **Quality Gate** et note son état exact (`Passed`/`Failed`) ainsi que les conditions;
5. ne dis pas que le Quality Gate est réussi si tu n'as pas regardé le résultat du dernier scan.

Lors de la dernière tentative de vérification de ce guide, le serveur SonarQube répondait `UP`, mais l'API du Quality Gate retournait `401` faute d'authentification disponible dans cette session. Un résultat antérieur avait été `OK`; **le résultat du scan le plus récent doit donc être confirmé dans l'interface avec ton compte**.

## 13. Plan de soutenance, dans l'ordre

Prépare les pages et les fenêtres avant l'arrivée de l'enseignant. Le scénario rapide passe par `demo-soutenance.ps1`; `demo-resilience.ps1` est plus long, car il attend réellement certaines récupérations.

### 1. Présenter l'objectif (30 secondes)

> « C'est un projet individuel Spring Boot composé de trois microservices métier : Moniteurs, Pistes et Cours. Il ajoute une Gateway, Eureka, Config Server, des bases séparées, CQRS avec Axon et la supervision. Il est indépendant de mon ancien projet DevOps. »

### 2. Montrer l'architecture et les services (1 minute)

- Montre le dossier `station-ski-microservices\`.
- Distingue les trois microservices métier des trois applications de support.
- Montre les conteneurs sains avec `docker compose ps`.
- Ouvre Eureka et montre les quatre applications enregistrées.

### 3. Montrer un parcours fonctionnel (2 minutes)

- Crée un moniteur et une piste ouverte dans l'interface ou Postman.
- Crée un cours qui référence leurs identifiants.
- Montre le `202`, puis le GET du cours projeté en `200`.
- Ferme la piste et montre le refus `409` lors d'une nouvelle création.
- Explique que la Gateway exige `X-API-Key`.

### 4. Montrer les concepts dans le code (1 à 2 minutes)

- `CourseController` : entrée REST et vérifications.
- `InstructorClient`/client Pistes : appel Feign.
- `CourseAggregate` : règles métier.
- `CourseCreatedEvent` et Axon : événement.
- `CourseProjection` puis `CourseQueryHandler` : lecture CQRS.
- `microservices\config-repo\course-service.yml` : paramètres Resilience4j.

### 5. Lancer la démonstration rapide (3 à 5 minutes)

Depuis `station-ski-microservices\` :

```powershell
.\microservices\scripts\demo-soutenance.ps1
```

Suis le tableau de la section 7 : précontrôle, données de référence, CQRS/REST, Load Balancer, Rate Limiter, Retry/Circuit Breaker, puis remise en état. Lis les lignes `[PREUVE]`/`[OK]`, donne leur sens et laisse l'enseignant voir les codes HTTP et identifiants. Le script s'arrête avec une erreur explicite si le test n'observe aucun `429`; ne présente pas un autre code d'erreur comme une preuve du Rate Limiter.

### 6. Montrer les outils de supervision (1 minute)

- Prometheus : cibles UP et métriques Resilience4j.
- Grafana : tableau de bord.
- Zipkin : trace récente.
- Axon Server : événements.

Explique la différence : métrique = nombre/mesure dans le temps; trace = parcours détaillé d'une requête.

### 7. Si l'enseignant demande les cinq défaillances

Utilise le tableau de la section 9 pour présenter chaque action, le code HTTP attendu et le résultat après récupération. Le script est plus long que le script rapide et laisse des données de démonstration dans les volumes. Précise honnêtement que les réponses invalides sont vérifiées par des tests ciblés, sans envoyer de payload corrompu à un service actif.

### 8. Montrer SonarQube, puis conclure

Montre le dernier scan et son Quality Gate dans l'interface. Termine en résumant une décision technique que tu as comprise et une limite connue du projet.

## 14. Réponses courtes aux questions probables

**Pourquoi trois microservices ?**

Pour séparer les responsabilités métier Moniteurs, Pistes et Cours. Chaque service expose son API et reste propriétaire de son schéma.

**Comment les services communiquent-ils ?**

La Gateway route les demandes clientes. Pour valider une création de cours, Course appelle Moniteurs et Pistes en REST avec Feign et découvre les instances par Eureka.

**Où est le Load Balancer ?**

Spring Cloud LoadBalancer choisit une instance trouvée par Eureka. `demo-soutenance.ps1` démontre plusieurs instances et affiche leurs identifiants.

**Où est Micrometer ?**

Dans les dépendances/configurations Actuator des applications Spring. Il expose les métriques Prometheus, dont les mesures Resilience4j.

**Qu'est-ce que CQRS ici ?**

Le chemin commande (`POST`) et le chemin lecture (`GET`) sont séparés. Axon stocke les événements; une projection alimente le modèle MySQL lu par les requêtes.

**Que se passe-t-il si Instructor ou MySQL est indisponible ?**

Le service ne fabrique pas une réponse positive : il renvoie un `503`, puis les appels redeviennent possibles après le rétablissement. Les scénarios réels et leur résultat sont imprimés par `demo-resilience.ps1`.

**Pourquoi le GET peut-il arriver après le POST ?**

Parce que l'événement doit être traité par la projection. CQRS peut être éventuellement cohérent pendant un court délai.

**Tout est-il redémarré automatiquement ?**

Les services persistants ont `restart: always` : Docker les relance après un arrêt inattendu et au redémarrage du daemon Docker, tant que leurs conteneurs existent. Une commande manuelle `docker compose stop` ne les relance pas immédiatement; utilise `docker compose start`. Un simple état `unhealthy` ne déclenche pas automatiquement un redémarrage du processus.

**Que reste-t-il à ne pas surpromettre ?**

Le Quality Gate du scan le plus récent doit être consulté dans SonarQube; les réponses invalides sont testées par tests ciblés plutôt que par une corruption live; Git/Jira et la maîtrise orale dépendent de ton propre travail.

## 15. Git, Jira et grille d'évaluation

La grille du projet distingue le travail technique, le scénario, l'excellence, la maîtrise du code et Git/Jira. Le code peut fournir des preuves pour l'architecture, le scénario et certaines fonctionnalités d'excellence; l'enseignant évalue aussi la façon dont tu expliques le projet.

Pour Git/Jira, prépare et montre tes propres tickets, branches, commits et tableau Jira selon les consignes de ton professeur. Ce guide et les scripts ne créent pas de tickets, commits ou historique à ta place. Ne présente pas une activité que tu n'as pas réellement effectuée.

## 16. Arrêter proprement sans perdre les données

Quand tu as fini :

```powershell
docker compose down
```

Exécute-la dans le dossier `station-ski-microservices\` où tu as lancé Compose. Cette commande arrête et retire les conteneurs tout en conservant les volumes nommés. La prochaine fois, depuis le même dossier, `docker compose up -d` les redémarre avec leurs données locales.

**Attention :** `docker compose down -v` efface également les volumes MySQL, Axon et SonarQube. N'utilise pas cette variante pour un simple nettoyage de fin de journée.

## Checklist finale pour la soutenance

- [ ] Docker démarre et `docker compose ps` montre les services sains.
- [ ] L'interface Angular et les routes Gateway répondent.
- [ ] Eureka affiche les services attendus.
- [ ] Création d'un moniteur, d'une piste, puis d'un cours réussie.
- [ ] La lecture CQRS du cours fonctionne après le court délai de projection.
- [ ] Une piste fermée est refusée (`409`).
- [ ] `demo-soutenance.ps1` démontre CQRS, Load Balancer et Resilience4j.
- [ ] Prometheus collecte les cibles, Grafana affiche le tableau, Zipkin montre une trace.
- [ ] Si demandé, `demo-resilience.ps1` valide les cinq catégories et les reprises.
- [ ] Le dernier Quality Gate SonarQube a été ouvert et son état réel noté.
- [ ] Tu peux expliquer avec tes mots commande, événement, projection, Retry, Rate Limiter, Circuit Breaker et fallback.
- [ ] Tu as préparé tes éléments Git/Jira sans exposer de secrets.
