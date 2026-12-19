# TP – CI/CD de microservices avec Jenkins, SonarQube et Docker Compose

**Étudiante :** Fatima Zohra Ait Boutargante
**Filière :** 5e année, Développement Digital et Systèmes d'Information (DSI), EMSI Marrakech

---

## 1. Objectif et contexte

Ce TP met en place une chaîne CI/CD pour une application de quatre microservices Spring Boot : `car`, `client`, `gateway` et `server_eureka`. À chaque push sur GitHub, Jenkins clone le dépôt, compile les services avec Maven, fait analyser la qualité du code de `car` et `client` par SonarQube, puis redéploie l'ensemble des conteneurs avec Docker Compose.

![Architecture du pipeline](docs/architecture.svg)

L'intégration continue correspond à la compilation et à l'analyse de qualité (bugs, vulnérabilités, code smells). La livraison continue correspond au déploiement automatique des conteneurs. Le déclenchement automatique repose sur un webhook GitHub, rendu joignable par ngrok puisque Jenkins tourne en local.

## 2. Mise en place

### 2.1 Le projet

Le dépôt contient les dossiers `car`, `client`, `gateway`, `server_eureka` et `deploy` (le déploiement Docker Compose).

*Insérer `captures/01_clone_structure.png`.*

### 2.2 Jenkins

Jenkins est installé en local sur le port 8080. Maven est déclaré dans Manage Jenkins > Tools sous le nom `maven`, et le scanner SonarQube y est ajouté.

*Insérer `captures/02_jenkins_dashboard.png` et `captures/03_jenkins_tools.png`.*

### 2.3 SonarQube

SonarQube est déployé avec Docker Compose (SonarQube et PostgreSQL) et accessible sur `http://localhost:9999`. Un projet et un token ont été créés pour `car` et pour `client`, puis déclarés dans Jenkins sous les noms `SonarQube-Car` et `SonarQube-Client`.

*Insérer `captures/04_sonarqube_docker_ps.png`, `captures/05_sonarqube_projets.png` et `captures/06_jenkins_sonar_servers.png`.*

### 2.4 ngrok et webhook GitHub

ngrok expose le port 8080 de Jenkins sur une URL HTTPS publique. Un webhook sur l'événement push pointe vers `<url-ngrok>/github-webhook/`, et le job Jenkins active le déclenchement « GitHub hook trigger for GITScm polling ».

*Insérer `captures/07_ngrok_tunnel.png` (authtoken masqué), `captures/08_webhook_github.png` et `captures/09_job_pipeline.png`.*

### 2.5 Le pipeline

Le pipeline comporte trois grandes étapes. Le dépôt est d'abord cloné. Puis les quatre services sont compilés en parallèle avec Maven, et `car` et `client` sont en plus analysés par SonarQube, ce qui réduit le temps total du build. Enfin `docker compose up -d --build` reconstruit et démarre les conteneurs à partir du dossier `deploy/`.

## 3. Résultats

### 3.1 Exécution du pipeline

Le build manuel parcourt toutes les étapes avec succès. La console montre l'exécution de `sonar:sonar` pour `car` et `client`, puis du déploiement Docker Compose.

*Insérer `captures/10_build_stageview.png` et `captures/11_console_output.png`.*

### 3.2 Analyse de qualité

Les deux projets apparaissent dans SonarQube avec une analyse récente et leurs métriques.

*Insérer `captures/12_sonarqube_dashboards.png`.*

### 3.3 Déploiement

Les conteneurs de la base MySQL, de Consul, d'Eureka, de la gateway, des services client et voiture et de phpMyAdmin sont démarrés.

*Insérer `captures/13_docker_ps_deploiement.png`.*

### 3.4 Déclenchement automatique

Après un push, GitHub a livré le webhook avec le statut 200 et Jenkins a lancé un nouveau build sans intervention manuelle.

*Insérer `captures/14_recent_deliveries.png` et `captures/15_build_automatique.png`.*

## 4. Difficultés rencontrées

*À compléter avec vos observations : accès de Jenkins à Docker, durée du premier build, ports déjà occupés, changement d'URL ngrok, etc.*

## 5. Conclusion

Ce TP a permis de construire une chaîne CI/CD complète pour une architecture de microservices. La compilation et l'analyse SonarQube détectent tôt les problèmes de qualité, la parallélisation des étapes fait gagner du temps, et le déploiement par Docker Compose rend l'environnement reproductible. Grâce au webhook, le développeur n'a plus qu'à pousser son code : le build, l'analyse et le redéploiement s'enchaînent seuls.

Plusieurs limites restent visibles. Les tests sont désactivés dans le pipeline (`-DskipTests`), alors que des tests en CI sont l'un de ses principaux intérêts ; l'analyse ne couvre que deux services sur quatre ; et ngrok, dont l'URL change à chaque redémarrage, ne convient qu'à un contexte de démonstration. En production, on activerait les tests et un seuil de qualité (quality gate) bloquant dans SonarQube, on analyserait tous les services, et on utiliserait un serveur Jenkins accessible en permanence.
