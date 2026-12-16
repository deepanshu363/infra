# Compile the application into /app/dist
FROM artifactory.trellix.com/orbit-dockerhub-remote/node:23.6-alpine AS builder
WORKDIR /app
COPY . .
RUN yarn install --immutable --immutable-cache
RUN yarn create-build

# Copy the compiled app and configuration into the nginx image
FROM artifactory.trellix.com/orbit-dockerhub-remote/nginx:1.27.3-alpine AS runner
WORKDIR /usr/share/nginx/html
COPY --from=builder /app/dist .
COPY --from=builder /app/.env .
COPY --from=builder /app/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /app/entrypoint.sh /entrypoint.sh

# This script is used to write the app configuration
# before launching the server.
ENTRYPOINT ["/entrypoint.sh"]

# Start nginx
CMD ["nginx", "-g", "daemon off;"]
