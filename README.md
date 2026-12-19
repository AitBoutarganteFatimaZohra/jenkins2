# Pipeline CI/CD pour une application de microservices

Ce projet met en place une chaîne d'intégration et de déploiement continus autour d'une application composée de quatre microservices Spring Boot. À chaque push sur GitHub, **Jenkins** récupère le code, compile les services avec **Maven**, fait analyser leur qualité par **SonarQube**, puis redéploie l'ensemble dans des conteneurs avec **Docker Compose**.

Il a été réalisé dans le cadre d'un TP DevOps à l'EMSI Marrakech (Fatima Zohra Ait Boutargante, 5e année, filière Développement Digital et Systèmes d'Information).

![Architecture du pipeline](docs/architecture.svg)

## Objectifs

Le projet montre comment passer d'un `git push` à une application déployée sans intervention manuelle. Il couvre l'installation et la configuration de Jenkins (JDK, Maven, SonarScanner), le déploiement de SonarQube avec Docker Compose et la création d'un projet et d'un token par service, l'exposition de Jenkins à Internet avec ngrok pour recevoir les webhooks GitHub, et l'écriture d'un pipeline à plusieurs étapes dont certaines s'exécutent en parallèle.

## Technologies

- **Java 17** et **Spring Boot 3.2.0**, avec **Spring Cloud 2023.0.0** (Eureka, Gateway)
- **Maven** pour la compilation
- **MySQL** pour les données des services, **phpMyAdmin** pour les consulter, **Consul** pour la découverte de services
- **Jenkins** pour l'orchestration du pipeline
- **SonarQube** (avec PostgreSQL) pour l'analyse de la qualité du code
- **Docker** et **Docker Compose** pour la conteneurisation et le déploiement
- **ngrok** et les **webhooks GitHub** pour le déclenchement automatique

## Structure du dépôt

```
.
├── car/                    service des voitures (Spring Boot, MySQL)
├── client/                 service des clients (Spring Boot, MySQL)
├── gateway/                passerelle d'entrée (Spring Cloud Gateway)
├── server_eureka/          annuaire des services (Eureka Server)
├── deploy/                 docker-compose.yml et .env du déploiement
├── sonarqube/              docker-compose.yml de SonarQube + PostgreSQL
├── Jenkinsfile             pipeline utilisable avec « Pipeline script from SCM »
├── pipeline-script-a-coller.groovy   même pipeline, à coller dans le job Jenkins
├── scripts/                scripts PowerShell (vérification des prérequis, nettoyage)
├── docs/                   schéma d'architecture et guide pas à pas
├── captures/               captures d'écran du TP
└── RAPPORT.md              modèle de rapport
```

## Les microservices

Le service **client** gère les clients (identifiant, nom, âge) et les enregistre dans une base MySQL avec Spring Data JPA. Il expose `GET /api/client` pour lister les clients, `GET /api/client/{id}` pour en consulter un et `POST /api/client` pour en ajouter. Il s'enregistre auprès d'Eureka et tourne sur le port 8088 dans le déploiement.

Le service **car** gère les voitures (marque, modèle, matricule, identifiant du client propriétaire) dans sa propre base MySQL. Il expose `GET /api/car` et `GET /api/car/{id}` ; pour chaque voiture, il va chercher le client correspondant auprès du service client, puis renvoie une réponse qui regroupe les deux. Il s'enregistre lui aussi auprès d'Eureka et tourne sur le port 8089.

Le **server_eureka** est l'annuaire de l'architecture. Les services s'y déclarent au démarrage et peuvent ainsi se retrouver par leur nom plutôt que par leur adresse. Son tableau de bord est sur le port 8761.

La **gateway** est la porte d'entrée prévue de l'architecture (Spring Cloud Gateway, port 8888). Elle est cliente d'Eureka, ce qui lui permet de connaître les services disponibles.

Le dossier **deploy** décrit le déploiement complet : MySQL, Consul, Eureka, la gateway, les services client et voiture, et phpMyAdmin, reliés par un même réseau Docker. Les ports et mots de passe de démonstration sont dans le fichier `.env`.

## Le pipeline Jenkins

Le pipeline s'exécute sur un agent Windows (commandes `bat`) et se déroule en trois grandes étapes.

**1. Cloner le dépôt.** Jenkins récupère la branche `main` du dépôt GitHub.

**2. Build et analyse SonarQube, en parallèle.** Les quatre services sont compilés en même temps avec `mvn clean install -DskipTests`, ce qui réduit le temps total du build. Pour `car` et `client`, une seconde étape lance ensuite `mvn clean verify sonar:sonar` à travers `withSonarQubeEnv`, qui fournit à Maven l'adresse du serveur SonarQube et son token. Les projets SonarQube portent les clés `car` et `client`. `gateway` et `server_eureka` sont seulement compilés ; l'analyse peut s'ajouter en dupliquant le modèle de `car`.

**3. Docker Compose.** Dans le dossier `deploy/`, la commande `docker compose up -d --build` reconstruit les images et redémarre tous les conteneurs.

Le déclenchement est automatique : un webhook GitHub (événement push) appelle l'URL publique fournie par ngrok, qui redirige vers Jenkins ; l'option « GitHub hook trigger for GITScm polling » du job lance alors le pipeline.

## SonarQube

SonarQube inspecte le code Java de `car` et `client` et mesure les bugs, les vulnérabilités et les « code smells » (mauvaises pratiques qui rendent le code difficile à maintenir). Il tourne dans un conteneur, adossé à une base PostgreSQL, et son interface est sur `http://localhost:9999`. Jenkins le connaît sous deux noms, `SonarQube-Car` et `SonarQube-Client`, chacun avec son token. Ces noms doivent correspondre exactement à ceux du pipeline.

## Services et ports

Une fois le tout démarré, voici où trouver chaque brique : Jenkins sur le port 8080, SonarQube sur 9999, le tableau de bord Eureka sur 8761, la gateway sur 8888, le service client sur 8088, le service voiture sur 8089, phpMyAdmin sur 8081, Consul sur 8500 et MySQL sur 3306.

## Démarrage rapide

Il faut Docker Desktop, Java 17, Git, Jenkins (avec le plugin SonarQube Scanner) et un compte ngrok. Le déroulé complet, avec les réglages de Jenkins, la création des tokens SonarQube et du webhook, est dans le [guide pas à pas](docs/GUIDE.md). En résumé :

```powershell
# 1. Démarrer SonarQube
docker compose -f sonarqube/sonarqube-compose.yml up -d

# 2. Exposer Jenkins
ngrok http http://localhost:8080

# 3. Lancer le pipeline depuis Jenkins (Build Now) ou par un git push
```

Pour arrêter le déploiement : `scripts\nettoyer.ps1` (option `-Sonar` pour arrêter aussi SonarQube).

## Captures d'écran

### Mise en place

Le dépôt contient les quatre microservices et le dossier de déploiement.

![Structure du dépôt](captures/01_clone_structure.png)

Le tableau de bord de Jenkins, une fois l'installation terminée.

![Dashboard Jenkins](captures/02_jenkins_dashboard.png)

Les outils déclarés dans Jenkins (Manage Jenkins, Tools) : le JDK, Maven sous le nom `maven` et le scanner SonarQube.

![Outils Jenkins](captures/03_jenkins_tools.png)

SonarQube et sa base PostgreSQL démarrés par Docker Compose.

![Conteneurs SonarQube](captures/04_sonarqube_docker_ps.png)

Les projets `car` et `client` créés dans SonarQube, chacun avec son token.

![Projets SonarQube](captures/05_sonarqube_projets.png)

Les deux serveurs SonarQube déclarés dans Jenkins (Manage Jenkins, System).

![Serveurs SonarQube dans Jenkins](captures/06_jenkins_sonar_servers.png)

### Déclenchement automatique

Le tunnel ngrok qui rend Jenkins accessible depuis Internet.

![Tunnel ngrok](captures/07_ngrok_tunnel.png)

Le webhook configuré sur le dépôt GitHub, pointant vers Jenkins.

![Webhook GitHub](captures/08_webhook_github.png)

La configuration du job Pipeline : projet GitHub, déclencheur webhook et script.

![Configuration du job](captures/09_job_pipeline.png)

### Exécution

Le résultat d'un build dans la Stage View : clonage, builds et analyses en parallèle, déploiement.

![Stage View](captures/10_build_stageview.png)

Extrait de la console : analyse `sonar:sonar` puis `docker compose up -d --build`.

![Console Output](captures/11_console_output.png)

Les tableaux de bord SonarQube de `car` et `client`, avec la date de la dernière analyse.

![Dashboards SonarQube](captures/12_sonarqube_dashboards.png)

Les conteneurs de l'application, démarrés par le stage Docker Compose.

![docker ps après déploiement](captures/13_docker_ps_deploiement.png)

### Preuve du déclenchement par push

Une livraison du webhook (Recent Deliveries) avec le statut 200 après un push.

![Recent Deliveries](captures/14_recent_deliveries.png)

Le build lancé automatiquement par ce push (« Started by GitHub push »).

![Build automatique](captures/15_build_automatique.png)

## Limites connues et améliorations possibles

Le service `car` appelle le service `client` à l'adresse codée en dur `http://localhost:8888/SERVICE-CLIENT`. Dans un conteneur, `localhost` désigne le conteneur lui-même, et la gateway n'a pas de route configurée vers les services : `GET /api/car` renvoie donc une erreur dans ce déploiement, alors que `GET /api/client` fonctionne. Pour corriger, il faudrait rendre l'adresse configurable (variable d'environnement renseignée dans `docker-compose.yml`) et activer le routage automatique de la gateway par Eureka.

Les tests sont désactivés dans le pipeline (`-DskipTests`). Les ré-activer rendrait la CI plus utile, mais les tests de contexte de `car` et `client` demandent une base MySQL. L'analyse SonarQube ne couvre que deux services sur quatre, et aucun seuil de qualité (quality gate) ne bloque le pipeline. Enfin, ngrok, dont l'URL change à chaque redémarrage, convient à une démonstration mais pas à la production, où l'on utiliserait un serveur Jenkins accessible en permanence.

Les mots de passe du dépôt (`root/root` pour MySQL, `sonar_pass` pour PostgreSQL) sont des valeurs de démonstration pour un usage local : ne les réutilisez pas ailleurs, et ne publiez jamais d'authtoken ngrok ni de token SonarQube.
