#!/bin/sh

set -e

# Validate that the required environment variables are set
REQUIRED_VARS="DNS_RESOLVER RADAR_URL RADAR_TOKEN FLUSH_TOKEN"
MISSING=0
for VAR in $REQUIRED_VARS; do
    if ! printenv "$VAR" > /dev/null; then
        echo >&2 "Error: env var '$VAR' is not set."
        MISSING=1
    fi
done
if [ "$MISSING" -eq 1 ]; then exit 1; fi

# Ensure the directory for lua scripts is available
mkdir -p /usr/local/openresty/nginx/lua/
# Copy assets
cp -R /app/html/orbit_assets/ /usr/local/openresty/nginx/html/

# Replace all placeholders in application files
envsubst '${DNS_RESOLVER} ${RADAR_TOKEN}' < /app/conf.d/proxy.conf > /etc/nginx/conf.d/proxy.conf
for FILE in /app/html/*.html; do
  envsubst '${RADAR_URL}' < $FILE > "/usr/local/openresty/nginx/html/$(basename $FILE)"
done
for FILE in /app/lua/*.lua; do
  envsubst '${RADAR_URL} ${FLUSH_TOKEN}' < $FILE > "/usr/local/openresty/nginx/lua/$(basename $FILE)"
done

# Start the server
exec "$@"
