# syntax = artifactory.trellix.com/orbit-dockerhub-remote/edrevo/dockerfile-plus

# ---------------------------------------------------------------------------
# Stage 1 — download
# ---------------------------------------------------------------------------
FROM --platform=linux/arm64 artifactory.trellix.com/orbit-dockerhub-remote/alpine:3.20 AS downloader
RUN apk add --no-cache curl

ARG PYPELINE_URL=https://files.orbit.corp.entsec.com/pypeline/orbit

RUN mkdir -p /staging/usr/local/orbit/pypeline \
 && curl -fsSL --retry 3 -o /staging/usr/local/orbit/pypeline/orbit "${PYPELINE_URL}" \
 && chmod 0755 /staging/usr/local/orbit/pypeline/orbit \
 && chmod -R a+rX /staging

# ---------------------------------------------------------------------------
# Stage 2 — runtime (busybox + staged file only)
# ---------------------------------------------------------------------------
FROM --platform=linux/arm64 artifactory.trellix.com/orbit-dockerhub-remote/busybox:1.36-musl

LABEL org.opencontainers.image.title="k8-init-tools-arm"
LABEL org.opencontainers.image.source="https://github.trellix.com/trellix-utilities/orbit-docker"
LABEL org.opencontainers.image.description="initContainer image (arm64) for EKS Graviton Jenkins build pods. Carries orbit-pypeline."

COPY --from=downloader /staging/ /
