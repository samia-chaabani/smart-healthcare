FROM alpine:3.21
RUN apk add --no-cache curl jq
COPY docker/rabbitmq/setup-users.sh /usr/local/bin/setup-users.sh
ENTRYPOINT ["sh", "/usr/local/bin/setup-users.sh"]
