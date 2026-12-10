# Interface Angular des microservices

Cette application est distincte du frontend historique dans `../..\\frontend`. Elle utilise uniquement les routes REST de l'API Gateway des microservices.

## Lancer en développement

Prérequis : Node.js 24 et npm 11.

```powershell
cd microservices\frontend
npm ci
npm start
```

Ouvrir http://localhost:4300. Le proxy Angular transmet `/api/**` vers `http://localhost:8080` et ajoute la clé de démonstration locale. Les services Cours, Pistes, Moniteurs et la Gateway doivent être démarrés avec Docker Compose.

## Utiliser l'interface

La navigation est divisée en pages :

- **Vue d'ensemble** (`/dashboard`) : résumé des cours et des pistes ; chaque service charge ses données indépendamment, donc une panne ne masque pas les autres données.
- **Cours** (`/courses`) : lecture du modèle CQRS, avec un lien séparé vers le formulaire.
- **Créer un cours** (`/courses/new`) : choix d'une piste ouverte et saisie de l'identifiant d'un moniteur actif. Le backend reste l'autorité et vérifie ces deux conditions avant d'accepter.
- **Pistes** (`/pistes`) : consulter, ouvrir ou fermer une piste.
- **Moniteurs** (`/instructors`) : créer un moniteur, rechercher un identifiant et activer/désactiver son statut. Le microservice ne fournit pas de route de liste générale, donc l'interface n'invente pas de liste.

La réponse `202 Accepted` signifie que la commande est acceptée ; le modèle de lecture CQRS peut apparaître avec un léger délai. Actualiser la page des cours pour la relire. En cas d'erreur, l'interface affiche le code ou le message reçu et propose de réessayer ; elle ne remplace pas une réponse manquante par des données d'exemple.

L'interface affiche les erreurs API au lieu de substituer des données fictives.

## Tests et build

```powershell
npm run test:ci
npm run build
```

Les tests Vitest/Angular vérifient les routes et les commandes HTTP ainsi que le rendu des données reçues.

Depuis `microservices`, le script `scripts\verify.ps1` exécute les tests/couverture Angular, le build Angular et `mvn verify` pour tous les services Java.

## Exécuter avec Docker Compose

Depuis `microservices` :

```powershell
docker compose up -d --build
```

Puis ouvrir http://localhost:4201. Nginx sert les fichiers Angular et transmet `/api/**` à la Gateway sur le réseau Compose. Il ajoute côté serveur la valeur `GATEWAY_API_KEY` (par défaut `local-demo-key` pour l'environnement local). Ne réutilisez pas cette valeur de démonstration dans un environnement public.

## Analyse SonarQube

Le profil `quality` ajoute PostgreSQL, SonarQube Community et le scanner. Après le premier démarrage, ouvrir http://localhost:9001, terminer la configuration du compte administrateur puis créer un token dans **My Account > Security**. Ne mettez jamais ce token dans Git.

Dans PowerShell, depuis `microservices` :

```powershell
$env:SONAR_TOKEN = "votre-token-sonarqube"
docker compose --profile quality up -d sonarqube
docker compose --profile quality run --rm sonar-scanner
```

L'analyse combine le code Java, le frontend TypeScript et les rapports JaCoCo/LCOV produits par `scripts\\verify.ps1`. Le profil SonarQube n'est pas activé par défaut car son serveur est gourmand en mémoire. Sur Docker Desktop avec WSL 2, SonarQube peut nécessiter `vm.max_map_count=524288` dans l'environnement Linux.

La configuration de l'analyse est dans `../sonar-project.properties`. Le mot de passe PostgreSQL par défaut est réservé à la démonstration locale ; définissez `SONAR_DB_PASSWORD` dans un fichier `.env` local avant d'exposer ce service.
