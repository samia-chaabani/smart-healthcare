#!/bin/sh
set -eu

api="http://rabbitmq:15672/api"
auth="${RABBITMQ_ADMIN_USER}:${RABBITMQ_ADMIN_PASSWORD}"

curl --silent --show-error --fail --retry 30 --retry-connrefused --retry-delay 2 \
  --user "$auth" --request PUT "$api/exchanges/%2F/health.alerts" \
  --header "content-type: application/json" \
  --data '{"type":"topic","durable":true,"auto_delete":false,"internal":false,"arguments":{}}'
curl --silent --show-error --fail --user "$auth" --request PUT "$api/queues/%2F/orchestrator.alerts" \
  --header "content-type: application/json" \
  --data '{"durable":true,"auto_delete":false,"arguments":{}}'
curl --silent --show-error --fail --user "$auth" --request POST \
  "$api/bindings/%2F/e/health.alerts/q/orchestrator.alerts" \
  --header "content-type: application/json" --data '{"routing_key":"alert.#","arguments":{}}'

telemetry_user="$(jq -cn --arg password "$TELEMETRY_RABBITMQ_PASSWORD" '{password:$password,tags:""}')"
orchestrator_user="$(jq -cn --arg password "$ORCHESTRATOR_RABBITMQ_PASSWORD" '{password:$password,tags:""}')"
curl --silent --show-error --fail --user "$auth" --request PUT "$api/users/telemetry" \
  --header "content-type: application/json" --data "$telemetry_user"
curl --silent --show-error --fail --user "$auth" --request PUT "$api/users/orchestrator" \
  --header "content-type: application/json" --data "$orchestrator_user"
curl --silent --show-error --fail --user "$auth" --request PUT "$api/permissions/%2F/telemetry" \
  --header "content-type: application/json" \
  --data '{"configure":"^$","write":"^health\\.alerts$","read":"^$"}'
curl --silent --show-error --fail --user "$auth" --request PUT "$api/permissions/%2F/orchestrator" \
  --header "content-type: application/json" \
  --data '{"configure":"^$","write":"^$","read":"^orchestrator\\.alerts$"}'
