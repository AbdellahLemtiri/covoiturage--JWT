# Observabilité avec Elasticsearch, Logstash et Kibana (ELK)

## 1. Architecture de centralisation des logs

```mermaid
flowchart LR
    APP["Spring Boot API\n(LoggingMdcFilter + Logback JSON)"] -->|TCP 5000\njson_lines| LS["Logstash"]
    LS -->|Indexation\ncovoiturage-logs-YYYY.MM.DD| ES["Elasticsearch (:9200)"]
    KB["Kibana (:5601)"] -->|Requêtes & Dashboards| ES
```

---

## 2. Démarrage de la stack ELK

```bash
cd covoiturage
docker compose up -d
```

- **PostgreSQL** : `localhost:5433`
- **Elasticsearch** : `http://localhost:9200`
- **Logstash (TCP JSON)** : `localhost:5000`
- **Kibana** : `http://localhost:5601`

---

## 3. Configuration dans Kibana

1. Ouvrir `http://localhost:5601`.
2. Aller dans **Stack Management → Data Views → Create data view**.
3. Saisir le pattern : `covoiturage-logs-*` et sélectionner `@timestamp` comme champ temporel.
4. Aller dans **Discover** pour visualiser et filtrer les logs en temps réel.

---

## 4. Champs MDC structurés & Règles de sécurité

Chaque log envoyé en JSON contient automatiquement :
- `@timestamp`, `level`, `environment`, `application`
- `utilisateur` (email ou `anonymous`) et `role` (`ROLE_CONDUCTEUR`, `ROLE_PASSAGER`, `NONE`)
- `endpoint` (ex : `POST /api/reservations`) et `statutHttp` (ex : `200`, `201`, `401`, `403`, `409`)
- `trajetId` et `reservationId` (identifiants métier)

**Règle de sécurité :** aucun mot de passe, aucun Access Token, aucun Refresh Token et aucun secret n'est jamais loggé.

---

## 5. Exemples de recherches KQL dans Kibana

- **Analyser les erreurs de sécurité (`401` et `403`) :**
  `statutHttp: 401 or statutHttp: 403`
- **Suivre le cycle de vie complet d'une réservation :**
  `reservationId: "12"`
- **Diagnostiquer les conflits métier (`409` sur un trajet) :**
  `statutHttp: 409 and trajetId: "1"`
