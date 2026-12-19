// A coller dans : job > Configure > Pipeline > Definition = "Pipeline script"
// Remplacer VOTRE_PSEUDO par votre identifiant GitHub (depot prive : ajouter credentialsId).
// Pipeline CI/CD : clone -> build + analyse SonarQube (en parallèle) -> déploiement Docker Compose
// Agent Windows (bat). Sous Linux, remplacer bat par sh.
pipeline {
    agent any

    tools {
        maven 'maven'      // même nom que dans Manage Jenkins > Tools
    }

    stages {

        stage('Cloner le depot') {
            steps {
                echo 'Clonage du depot GitHub...'
                git branch: 'main', url: 'https://github.com/VOTRE_PSEUDO/jenkins2.git'
            }
        }

        stage('Build and SonarQube Analysis') {
            parallel {

                stage('Car Service') {
                    stages {
                        stage('Build Car Service') {
                            steps {
                                dir('car') {
                                    echo 'Compilation du service Car...'
                                    bat 'mvn clean install -DskipTests'
                                }
                            }
                        }
                        stage('SonarQube Analysis Car Service') {
                            steps {
                                dir('car') {
                                    withSonarQubeEnv('SonarQube-Car') {
                                        bat 'mvn clean verify sonar:sonar -Dsonar.projectKey=car -Dsonar.projectName=car -DskipTests'
                                    }
                                }
                            }
                        }
                    }
                }

                stage('Client Service') {
                    stages {
                        stage('Build Client Service') {
                            steps {
                                dir('client') {
                                    echo 'Compilation du service Client...'
                                    bat 'mvn clean install -DskipTests'
                                }
                            }
                        }
                        stage('SonarQube Analysis Client Service') {
                            steps {
                                dir('client') {
                                    withSonarQubeEnv('SonarQube-Client') {
                                        bat 'mvn clean verify sonar:sonar -Dsonar.projectKey=client -Dsonar.projectName=client -DskipTests'
                                    }
                                }
                            }
                        }
                    }
                }

                stage('Gateway Service') {
                    steps {
                        dir('gateway') {
                            echo 'Compilation du service Gateway...'
                            bat 'mvn clean install -DskipTests'
                        }
                    }
                }

                stage('Eureka Server') {
                    steps {
                        dir('server_eureka') {
                            echo 'Compilation du serveur Eureka...'
                            bat 'mvn clean install -DskipTests'
                        }
                    }
                }
            }
        }

        stage('Docker Compose') {
            steps {
                dir('deploy') {
                    echo 'Creation et deploiement des conteneurs Docker...'
                    bat 'docker compose up -d --build'
                }
            }
        }
    }

    post {
        success { echo 'Pipeline termine : services deployes (voir docker ps).' }
        failure { echo 'Pipeline en echec : lire la premiere erreur dans la Console Output.' }
    }
}
