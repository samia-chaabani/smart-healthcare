#!/usr/bin/env bash
# Récupère les contrats générés par les services en cours d'exécution (docker compose up).
# Les contrats statiques (XSD, SDL, .proto) sont déjà présents dans ce dossier.
set -e
cd "$(dirname "$0")"
curl -sf http://localhost:8081/ws/patientRecord.wsdl -o patient-record.wsdl && echo "WSDL   -> docs/patient-record.wsdl"
curl -sf http://localhost:8082/v3/api-docs.yaml   -o openapi.yaml           && echo "OpenAPI -> docs/openapi.yaml"
