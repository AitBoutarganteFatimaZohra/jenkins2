# TP – CI/CD de microservices avec Jenkins, SonarQube et Docker Compose

Ce dossier contient le projet complet du TP : les quatre microservices Spring Boot (`car`, `client`, `gateway`, `server_eureka`), le dossier de déploiement `deploy/`, le fichier Docker Compose de SonarQube, le pipeline Jenkins, deux scripts PowerShell, un schéma et un modèle de rapport.

![Architecture du pipeline](docs/architecture.svg)

Le code des services vient du dépôt de base du TP (`github.com/lachgar/jenkins2`). Le pipeline est celui du sujet, avec quelques corrections de forme expliquées plus bas. Le dossier à publier sur GitHub est ce dossier en entier : Jenkins clone le dépôt et cherche `car/`, `client/`, `gateway/`, `server_eureka/` et `deploy/` à sa racine.

Les étapes qui se font dans votre environnement (installer Jenkins, créer les projets et tokens SonarQube, ngrok, webhook) sont détaillées ci-dessous dans l'ordre du sujet, avec les captures à faire à chaque étape (liste dans `captures/LISEZ-MOI.txt`).

## Ce qui a été corrigé par rapport au sujet

Quelques éléments du sujet ou du dépôt de base posaient problème, je les ai corrigés pour que le TP aille au bout.

Dans le pipeline, les lignes `bat "... ^ " + "..."` terminées par un accent circonflexe suivi d'un espace ont été remplacées par une seule commande Maven, et `-Dsonar.projectName='car'` (les apostrophes se retrouvaient dans le nom du projet) est devenu `-Dsonar.projectName=car`. Le déploiement utilise `docker compose` (sans tiret), la forme actuelle de Docker.

Dans `sonarqube/sonarqube-compose.yml`, les variables `SONARQUBE_JDBC_*` du sujet sont remplacées par `SONAR_JDBC_*`, que les images actuelles de SonarQube lisent. PostgreSQL est fixé en version 16 : avec `postgres:latest`, le volume monté sur `/var/lib/postgresql/data` pose problème depuis la version 18. Le volume `sonarqube_data`, déclaré mais inutilisé dans le sujet, est maintenant branché, ainsi que les volumes d'extensions et de logs.

Dans `deploy/docker-compose.yml`, deux corrections. Les services `client` et `car` écoutent en interne sur les ports 8081 et 8082 (fichiers `application.yml`) alors que le compose publie 8088 et 8089 : j'ai ajouté `SERVER_PORT` pour que ces ports soient réellement joignables. Et la variable d'enregistrement Eureka s'écrit `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` (sans underscore entre SERVICE et URL), sinon Spring ne la reconnaît pas et les services cherchent Eureka sur `localhost`.

Dans `client/Dockerfile`, la deuxième étape copiait le jar depuis le contexte local (qui n'existe que si Maven a déjà tourné) : elle le copie maintenant depuis l'étape de build, comme les trois autres services.

## Étape 1 – Récupérer le projet

Vous avez déjà le code dans ce dossier. Si vous voulez voir le dépôt d'origine, clonez-le dans un autre dossier :

```powershell
git clone https://github.com/lachgar/jenkins2.git
cd jenkins2
dir
```

(Le sujet écrit `cd jenkins`, mais le dossier créé s'appelle `jenkins2`.) Vérifiez la présence de `car`, `client`, `gateway`, `server_eureka` et `deploy`, chacun des services contenant un `pom.xml` (capture 01).

## Étape 2 – Installer et configurer Jenkins

Installez Jenkins (version LTS) depuis `jenkins.io`. Le sujet demande le type de service **LocalSystem**, mais Docker Desktop sous Windows est rattaché à votre session : un service Jenkins lancé en LocalSystem n'y a souvent pas accès, et l'étape Docker Compose échoue avec « cannot connect to the Docker daemon ». Le plus sûr est de choisir **Run service as local or domain user** avec votre compte Windows. Si Jenkins est déjà installé en LocalSystem, ouvrez `services.msc`, double-cliquez sur le service Jenkins, onglet **Log On**, saisissez votre compte puis redémarrez le service.

Gardez le port 8080 (testez-le avec le bouton prévu), renseignez le chemin de votre JDK 17, puis terminez l'installation. Le mot de passe administrateur initial se trouve dans `C:\ProgramData\Jenkins\.jenkins\secrets\initialAdminPassword`. Installez les plugins suggérés (capture 02).

Dans **Manage Jenkins**, **Tools**, ajoutez une installation Maven nommée exactement `maven` (installation automatique, version 3.9.x), puis, après l'étape 3, un **SonarQube Scanner** (capture 03).

Installez aussi le plugin **SonarQube Scanner for Jenkins** (**Manage Jenkins**, **Plugins**, **Available plugins**) : sans lui, `withSonarQubeEnv` n'existe pas et la section « SonarQube servers » n'apparaît pas.

## Étape 3 – SonarQube

Dans PowerShell, à la racine de ce dossier :

```powershell
docker compose -f sonarqube/sonarqube-compose.yml up -d
docker ps
```

Vous devez voir `sonarqube` et `sonarqube-db` (capture 04). Le démarrage prend une à deux minutes ; ouvrez ensuite `http://localhost:9999` (identifiants `admin` / `admin`, le changement du mot de passe est demandé à la première connexion).

Si SonarQube s'arrête aussitôt avec une erreur Elasticsearch sur `vm.max_map_count`, lancez `wsl -d docker-desktop sysctl -w vm.max_map_count=262144`, puis `docker compose -f sonarqube/sonarqube-compose.yml up -d`.

Créez les projets : **Projects**, **Create project**, **Manually**, clé et nom `car`, puis **Locally** et **Generate token** (donnez-lui le nom `car token`). Recopiez le token tout de suite, il ne s'affiche qu'une fois. Refaites la même chose pour `client` (capture 05). Les clés doivent être exactement `car` et `client`, car le pipeline les utilise.

Déclarez ensuite les serveurs dans Jenkins. Pour chaque token, créez un identifiant : **Manage Jenkins**, **Credentials**, **Global**, **Add Credentials**, type **Secret text**. Puis **Manage Jenkins**, **System**, section **SonarQube servers**, **Add SonarQube** deux fois :

- nom `SonarQube-Car`, URL `http://localhost:9999`, token : l'identifiant du projet car ;
- nom `SonarQube-Client`, URL `http://localhost:9999`, token : l'identifiant du projet client.

Les noms doivent correspondre exactement à ceux du pipeline (capture 06).

## Étape 4 – ngrok et webhook GitHub

Publiez d'abord le projet sur votre dépôt GitHub (vous pouvez l'appeler `jenkins2`) :

```powershell
git init
git add .
git commit -m "TP CI/CD microservices : Jenkins, SonarQube, Docker Compose"
git branch -M main
git remote add origin https://github.com/VOTRE_PSEUDO/jenkins2.git
git push -u origin main
```

Puis ngrok :

```powershell
ngrok config add-authtoken VOTRE_TOKEN
ngrok http http://localhost:8080
```

Copiez l'URL HTTPS affichée (capture 07, authtoken masqué) et laissez le terminal ouvert. Dans le dépôt GitHub, **Settings**, **Webhooks**, **Add webhook** :

- Payload URL : `https://VOTRE-URL.ngrok-free.app/github-webhook/`
- Content type : `application/json`
- Événement : Just the push event
- Active : coché

(capture 08). Dans Jenkins, **Manage Jenkins**, **System**, renseignez l'URL ngrok dans **Jenkins URL** (ou dans le champ GitHub proposé par vos plugins). À chaque redémarrage de ngrok (plan gratuit), l'URL change : mettez alors le webhook à jour.

## Étape 5 – Créer le job Pipeline

**New Item**, nom `cicd-microservices`, type **Pipeline**. Dans la configuration, cochez **GitHub project** avec l'URL de votre dépôt, et dans **Build Triggers** cochez **GitHub hook trigger for GITScm polling** (capture 09).

## Étape 6 – Le script de pipeline

Dans la section **Pipeline**, choisissez **Definition : Pipeline script** et collez le contenu de `pipeline-script-a-coller.groovy`, après avoir remplacé `VOTRE_PSEUDO` par votre identifiant GitHub. Si votre dépôt est privé, ajoutez un identifiant GitHub (jeton d'accès personnel) dans Jenkins et ajoutez `credentialsId: 'votre-id'` à la ligne `git`.

Le pipeline enchaîne le clonage, puis en parallèle le build Maven des quatre services avec l'analyse SonarQube de `car` et `client`, puis `docker compose up -d --build` dans `deploy/`. Le fichier `Jenkinsfile` est la même chose pour une définition **Pipeline script from SCM** : il utilise `checkout scm` à la place de la ligne `git`. Pour analyser aussi `gateway` et `server_eureka`, dupliquez le modèle de `car` en changeant le dossier, la clé de projet et le serveur SonarQube déclaré dans Jenkins.

## Étape 7 – Exécuter et vérifier

Avant de lancer, libérez les ports utilisés par le déploiement : 3306 (si vous avez un MySQL local ou XAMPP, arrêtez-le), 8081, 8088, 8089, 8500, 8761 et 8888. Si le stack d'un TP précédent tourne encore, faites `docker compose down` dedans. Le script `scripts\check-prerequis.ps1` affiche l'état des outils, de Jenkins, de SonarQube et de ces ports.

Cliquez sur **Build Now**. Le premier build est long (Maven télécharge les dépendances, Docker construit quatre images). Contrôlez la **Stage View** (capture 10) et la **Console Output**, où l'on voit `sonar:sonar` pour car et client, puis `docker compose up -d --build` (capture 11). Dans SonarQube (`http://localhost:9999`), ouvrez les projets `car` et `client` : une analyse récente (« Last analysis ») doit apparaître (capture 12). Puis :

```powershell
docker ps
```

Les conteneurs mysql, consul, eureka-server, gateway-service, client-service, voiture-service et phpmyadmin doivent tourner (capture 13). Quelques adresses à essayer :

- Eureka : `http://localhost:8761` (les services doivent apparaître dans la liste après une minute)
- Client : `http://localhost:8088/api/client`
- Voiture : `http://localhost:8089/api/car`
- phpMyAdmin : `http://localhost:8081`

Pour tester le déclenchement automatique, modifiez par exemple `README.md`, puis :

```powershell
git add README.md
git commit -m "test: declenchement webhook"
git push
```

Dans GitHub, **Settings**, **Webhooks**, **Recent Deliveries** : un `push` avec le statut 200 (capture 14). Dans Jenkins, un nouveau build démarre avec la mention « Started by GitHub push » (capture 15).

## Dépannage rapide

Si le pipeline échoue dès le démarrage sur `tools`, le nom de l'installation Maven n'est pas `maven`. Si l'analyse échoue sur `withSonarQubeEnv`, le nom du serveur dans Jenkins ne correspond pas à `SonarQube-Car` ou `SonarQube-Client`, ou le plugin n'est pas installé. Une erreur 401 de SonarQube vient d'un token faux ou d'un token lié au mauvais identifiant. Si Docker Compose échoue dans Jenkins (« cannot connect to the Docker daemon »), voir le compte du service à l'étape 2. Si le webhook est en échec, l'URL ngrok a changé ou le `/` final manque. Pour tout arrêter à la fin : `scripts\nettoyer.ps1` (ajoutez `-Sonar` pour arrêter aussi SonarQube).

## Rendu

Les captures vont dans `captures/`. Le modèle de rapport est `RAPPORT.md`. Pour afficher une capture dans le README ou le rapport :

```markdown
![Stage View](captures/10_build_stageview.png)
```

Ne publiez jamais l'authtoken ngrok ni les tokens SonarQube dans le dépôt ou le rapport.
