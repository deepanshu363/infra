#!/bin/bash

set -e

echo "Waiting for RabbitMQ..."
while ! docker exec rabbitmq.service rabbitmq-diagnostics check_port_connectivity > /dev/null 2>&1; do
    echo "RabbitMQ is down. Waiting..."
  sleep 2
done
echo "RabbitMQ is up!"
exec "$@"
