# Alpine layer for openssl
FROM alpine:latest AS cert-generator

# Install openssl
RUN apk add --no-cache openssl

# Generate a self-signed cert
RUN openssl req -x509 -nodes -days 36500 -newkey rsa:2048 \
    -keyout /etc/ssl/certs/key.pem \
    -out /etc/ssl/certs/bundle.crt \
    -subj "/C=US/ST=Dev/L=Dev/O=Dev/CN=localhost"

# Final image layer
FROM artifactory.trellix.com/orbit-dockerhub-remote/openresty/openresty:alpine
COPY src /app

# Update default nginx configuration
RUN rm /etc/nginx/conf.d/default.conf && \
    cp /app/nginx.conf /usr/local/openresty/nginx/conf/nginx.conf

# Install templating tool
RUN apk add gettext-envsubst

# Copy the self-signed cert
COPY --from=cert-generator /etc/ssl/certs/key.pem /etc/ssl/certs/key.pem
COPY --from=cert-generator /etc/ssl/certs/bundle.crt /etc/ssl/certs/bundle.crt

# This script is used to write the app configuration
# before launching the server.
ENTRYPOINT ["/app/entrypoint.sh"]

# Start openresty
CMD ["openresty", "-g", "daemon off;"]
