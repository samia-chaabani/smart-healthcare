# Plateforme Smart Healthcare (Hôpital connecté et suivi à domicile)

Projet 3ᵉ année GINF, Service Oriented Computing, 2026-2027.
Stack : Java 25 LTS, Spring Boot 3.5.6, Maven multi-modules, Docker.

> ⚠️ **Projet pédagogique.** Toutes les données (patients, droits CNAM, constantes, ordonnances) sont **fictives**. Cette plateforme n'est **pas** conçue pour traiter de vraies données de santé : ne la déployez pas en production ni sur un réseau public dans son état actuel (voir [Sécurité](#sécurité)).

## Architecture

```
                         ┌──────────────┐
  Client web (nginx) ──► │ API Gateway  │ ──► auth-service          (JWT,     :8085)
        :3000            │   :8080      │ ──► patient-record-soap   (SOAP,    :8081)
        :3000            │   :8080      │ ──► portal-rest           (REST,    :8082)
                         │ Spring Cloud │ ──► dashboard-graphql     (GraphQL, :8083)
                         └──────┬───────┘ ──► orchestrator          (BPM,     :8084)
                                                   │  ▲
sensor-simulator ──gRPC──► telemetry-grpc (:9090) ─┘  │ appels SOAP / REST / GraphQL
   (capteurs IoT)           flux bidirectionnel       │ + abonnement gRPC (server streaming)
```

| Module | Protocole | Rôle | Contrat |
|---|---|---|---|
| `patient-record-soap` | SOAP | Droits CNAM, feuilles de soins certifiées, historique, comparaison de garanties | `docs/patient-record.xsd`, WSDL sur `/ws/patientRecord.wsdl` |
| `portal-rest` | REST | Créneaux, rendez-vous (CRUD), ordonnances, profil patient, ambulances | OpenAPI sur `/v3/api-docs`, Swagger UI sur `/swagger-ui.html` |
| `dashboard-graphql` | GraphQL | Dossiers patients, filtres, fiches d'intervention | `docs/schema.graphqls`, GraphiQL sur `/graphiql` |
| `telemetry-grpc` | gRPC | Streaming des constantes et détection des seuils critiques | `docs/telemetry.proto` |
| `sensor-simulator` | gRPC (client) | Capteurs IoT virtuels (simple script) | |
| `orchestrator` | tous | Workflow de prise en charge d'une alerte, flux SSE | |
| `api-gateway` | HTTP | Point d'entrée unique, routage, CORS (`:8080` dans le conteneur, `:8888` sur l'hôte avec Docker) | |
| `web-client` | HTTP | Interface patient, praticien, administration | |

## Workflow d'orchestration

1. **gRPC** : le capteur envoie des constantes ; `telemetry-grpc` détecte un seuil critique (FC > 150 ou < 40, SpO₂ < 90 %, chute…) et diffuse l'alerte.
2. **SOAP** : l'orchestrateur vérifie les droits CNAM (`verifierDroitsCNAM`) puis émet la feuille de soins (`emettreFeuilleDeSoins`).
3. **REST** : réservation d'un créneau d'urgence ; envoi d'une ambulance si l'alerte est critique, même sans couverture (l'urgence vitale prime).
4. **GraphQL** : enregistrement de l'alerte et création de la fiche d'intervention enrichie (profil, constantes, traitement), poussée en temps réel (SSE) vers le client.

Cas d'échec gérés : droits expirés (P003), service indisponible (chaque étape est tracée et le workflow continue), abonnement gRPC perdu (reconnexion automatique).

## Lancement avec Docker

```bash
docker compose up --build
```

Avant le premier démarrage, copier `.env.example` vers `.env`, remplacer tous les placeholders par des valeurs uniques, puis générer les clés/certificats locaux avec `.\docker\security\generate-development-keys.ps1`. Puis exécuter `docker compose up --build` et ouvrir http://localhost:3000. Le premier build télécharge les dépendances Maven (plusieurs minutes).
Les capteurs virtuels injectent une anomalie environ toutes les 30 s ; le bouton « Déclencher une alerte » permet de forcer un scénario.

> Tous les ports sont publiés sur `127.0.0.1` : la démo n'est accessible que depuis la machine qui l'exécute. Pour l'ouvrir volontairement au réseau, remplacer `127.0.0.1:` par `0.0.0.0:` dans `docker-compose.yml` et ajuster `CORS_ALLOWED_ORIGINS` (à éviter hors réseau de confiance, voir [Sécurité](#sécurité)).

## Lancement sans Docker (développement)

Prérequis : JDK 25 LTS et Maven 3.9+.

```bash
mvn clean package -DskipTests
# un terminal par service (ordre conseillé)
java -jar patient-record-soap/target/*.jar
java -jar portal-rest/target/*.jar
java -jar dashboard-graphql/target/*.jar
java -jar telemetry-grpc/target/*.jar
java -jar orchestrator/target/*.jar
java -jar api-gateway/target/*.jar
java -jar sensor-simulator/target/*.jar
# client web : ouvrir web-client/index.html avec ?api=http://localhost:8888
# (ex. : cd web-client && python3 -m http.server 3000, puis http://localhost:3000/?api=http://localhost:8888)
```

Le paramètre `?api=` n'accepte que des adresses locales (`localhost`, `127.0.0.1`, `::1`) ; toute autre valeur est ignorée.

## Jeux de données

| Patient | Cas d'usage |
|---|---|
| P001 Ahmed Ben Salah | Droits ouverts, cardiologie |
| P002 Salma Trabelsi | Droits ouverts, asthme |
| P003 Mohamed Gharbi | **Droits expirés** : ambulance envoyée sans couverture |
| P004 Leila Jaziri | Droits ouverts, diabète |

## Tests rapides (via la Gateway)

> **Port de la Gateway** : avec Docker Compose elle est publiée sur `localhost:8888` (mapping `8888:8080`) ; sans Docker elle écoute sur `localhost:8080`. Les exemples ci-dessous utilisent la variable `GW` pour couvrir les deux cas.

```bash
export GW=http://localhost:8888   # Docker ; utiliser http://localhost:8080 sans Docker
```

```bash
# Login (passwords are configured in .env)
curl -i -c cookies.txt -X POST "$GW/api/auth/login" -H 'Content-Type: application/json' \
     -d '{"username":"P001","password":"<DEMO_PATIENT_P001_PASSWORD>"}'
# Use the returned accessToken as ACCESS_TOKEN.
curl "$GW/api/portal/patients/P001" -H "Authorization: Bearer $ACCESS_TOKEN"

# SOAP (PRATICIEN or ADMIN)
curl -X POST "$GW/api/soap/ws" -H "Authorization: Bearer $ACCESS_TOKEN" -H 'Content-Type: text/xml' -d '
<soapenv:Envelope xmlns:soapenv="http://schemas.xmlsoap.org/soap/envelope/" xmlns:hc="http://enicarthage.tn/health/patientrecord">
 <soapenv:Body><hc:verifierDroitsCNAMRequest><hc:patientId>P001</hc:patientId>
 <hc:codeVignetteCNAM>CNAM-100001</hc:codeVignetteCNAM><hc:codeActe>CS</hc:codeActe></hc:verifierDroitsCNAMRequest></soapenv:Body>
</soapenv:Envelope>'

# SSE authentifié (fetch + ReadableStream dans le client web)
curl -N "$GW/api/orchestrator/stream" -H "Authorization: Bearer $ACCESS_TOKEN"

# Orchestration manuelle
curl -X POST "$GW/api/orchestrator/simulate" -H "Authorization: Bearer $ACCESS_TOKEN" -H 'Content-Type: application/json' \
     -d '{"patientId":"P003","type":"CARDIAC_ARREST_RISK","severity":"CRITICAL"}'
```

## Documentation technique

- `docs/patient-record.xsd` : schéma du service SOAP (le WSDL en est généré).
- `docs/schema.graphqls` : SDL GraphQL.
- `docs/telemetry.proto` : contrat gRPC.
- `docs/fetch-contracts.sh` : télécharge le WSDL et l'OpenAPI une fois les services lancés (`docker compose up`).

## Corrections de robustesse

- Annulation d'un rendez-vous idempotente et réservation des créneaux sous verrou (pas de double réservation).
- Dédoublonnage des alertes critiques par patient (`orchestrator.dedup-seconds`, 60 s) : une urgence ne déclenche qu'un workflow.
- Le niveau de risque CRITICAL d'un patient redescend 30 min après la dernière alerte critique.
- `Intervention.alert` nullable dans le SDL, versions gRPC alignées par le BOM, healthchecks Docker.

## Sécurité

### Mesures en place

- **Authentification** : auth-service signe des jetons RS256 de 15 minutes; les refresh tokens aléatoires sont hachés en base et tournés à chaque utilisation. Les mots de passe utilisent BCrypt.
- **Comptes de démonstration** : créés uniquement si la table est vide. Leurs mots de passe viennent exclusivement des variables `DEMO_*_PASSWORD`.
- **Autorisation** : la Gateway et les services contrôlent les rôles; portal-rest et dashboard-graphql limitent les dossiers PATIENT à son patientId signé.
- **Confiance entre services** : la Gateway supprime les en-têtes d'identité fournis par le client puis les reconstruit du JWT. Un secret interne et la clé SOAP sont requis pour les appels serveur-à-serveur.
- **Ports** : uniquement web-client (`127.0.0.1:3000`) et Gateway (`127.0.0.1:8888`) sont publiés pour les utilisateurs; PostgreSQL/RabbitMQ restent sur loopback, les ports applicatifs internes ne sont pas publiés.
- **Transport et débit** : TLS gRPC et métadonnée partagée; limite de débit par compte et IP; CORS via `CORS_ALLOWED_ORIGINS`, en-têtes HTTP de sécurité et CSP.
- **Client web** : access token en mémoire, refresh token HttpOnly/SameSite=Strict, renouvellement automatique, SSE via fetch authentifié; les valeurs visibles sont échappées.
- **Audit** : connexions, refus, accès aux dossiers et émissions de feuilles de soins sont journalisés sans mot de passe ni jeton.
- **RabbitMQ** : utilisateurs distincts; la télémétrie publie et l'orchestrateur ne lit que `orchestrator.alerts`.
- **Secrets** : copier `.env.example` vers `.env`, remplacer tous les placeholders, puis générer les clés/certificats locaux avec `.\docker\security\generate-development-keys.ps1`. Ces fichiers sont ignorés par Git.

### Limites connues (démo)

- Les certificats auto-signés conviennent uniquement au développement. Les services HTTP internes utilisent HTTP dans le réseau Compose.
- Le limiteur en mémoire n'est pas partagé entre plusieurs réplicas; utiliser un stockage partagé pour un déploiement distribué.
- L'audit est structuré dans les logs applicatifs et n'est pas inviolable.
- Les données restent fictives; les comptes existants ne sont pas réinitialisés automatiquement.

### Bonnes pratiques

- Lancer la démo uniquement en local ou derrière un pare-feu / VPN, ne jamais l'exposer sur Internet.
- Ne jamais utiliser de données réelles de patients.
- Ne jamais committer de secrets ; fournir un `.env.example` sans valeurs réelles.
- Signaler une vulnérabilité en privé au propriétaire du dépôt (onglet *Security* → *Report a vulnerability*) plutôt que dans une issue publique.

### Durcissement restant avant tout usage réel

Configurer HTTPS devant la Gateway, remplacer les certificats dev par une PKI gérée, isoler les comptes PostgreSQL par service, durcir rotation/révocation des clés et secrets, exporter les audits vers un stockage central protégé, puis évaluer la conformité applicable aux données de santé.

## Pistes d'amélioration

Camunda pour le BPMN, davantage de tests d'intégration et l'usage exclusif de données fictives.

## Données durables et messagerie

- **PostgreSQL 16** : une base par service (`portal`, `dashboard`, `soap`, `auth`), créées par `docker/postgres/init-databases.sql`. Les données survivent au redémarrage (volume `pgdata`). Hors Docker, les services retombent sur H2 en mémoire.
- **RabbitMQ 3.13** : la télémétrie publie chaque alerte sur l'exchange `health.alerts` ; l'orchestrateur la consomme dans la file durable `orchestrator.alerts`. Une alerte émise pendant un arrêt de l'orchestrateur est traitée au redémarrage. Console : http://localhost:15672.
- Les utilisateurs RabbitMQ de service et la topologie sont initialisés par `rabbitmq-setup`.
- Avant le premier démarrage, copier `.env.example` vers `.env`, remplacer les placeholders et exécuter `.\docker\security\generate-development-keys.ps1`.
- Repartir de zéro : `docker compose down -v` (supprime aussi les volumes).
- Les identifiants de démonstration sont `P001` à `P004`, `praticien1`, `praticien2`, `admin`; leurs mots de passe ne figurent pas dans le dépôt.
