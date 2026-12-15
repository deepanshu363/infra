# Orbit Observability

Monitoring, logging, and alerting across the Orbit platform. This document is an honest assessment — observability coverage is thin in several areas.

## Logging

### GCP Cloud Ops Agent

The primary logging mechanism. Deployed on all 6 control-plane VMs via the `agent` Ansible role (`googlecloudplatform.google_cloud_ops_agents`). Also deployed on Jenkins masters via the `agent` role in `orbit-jenkins-master-legacy`.

#### Radar server pipelines (6 pipelines)

Each pipeline filters Docker container logs by the `app` label and applies structured parsing:

| Pipeline | Source | Parsing |
|----------|--------|---------|
| `provisioner_log` | container `app=provisioner` | JSON structured logs, severity mapping |
| `radar_backend_log` | container `app=radar-backend` | JSON structured logs, severity mapping |
| `radar_client_access_log` | container `app=radar-client` | JSON access logs (nginx), HTTP request field extraction |
| `radar_client_error_log` | container `app=radar-client` (stderr) | JSON error logs, severity mapping |
| `radar_proxy_access_log` | container `app=radar-proxy` | JSON access logs, HTTP request field extraction |
| `radar_proxy_error_log` | container `app=radar-proxy` (stderr) | JSON error logs, severity mapping |

All use the `fluent_forward` receiver type reading from Docker's JSON file driver, then `modify_fields` processors for severity mapping and field extraction.

#### Proxy server pipelines (2 pipelines)

| Pipeline | Source | Parsing |
|----------|--------|---------|
| `docker_stdout` | all containers (stdout) | JSON access logs |
| `docker_stderr` | all containers (stderr) | Lua error regex parsing (OpenResty-specific) |

#### Jenkins master pipelines (1 pipeline)

| Pipeline | Source | Parsing |
|----------|--------|---------|
| Jenkins logs | `/var/log/jenkins/*.log` | Java multiline exception grouping, regex timestamp+severity extraction, severity default=ERROR |

#### Host metrics

All Ops Agent configs collect host metrics (CPU, memory, disk, network) at 60-second intervals via the `hostmetrics` receiver.

### NPS Splunk integration

`PDS-NPS` has a dedicated `SplunkConnector` class that sends operational telemetry to Splunk:
- Connection: via Splunk Java SDK (`com.splunk.*`), TLS with 5s connect/read timeouts
- Credentials: from CDA Defaults (base64-encoded host, username, password, scheme, port)
- Index: environment-aware (`splunk_deploy_index_stage` for staging, `splunk_deploy_index` for prod)
- Data: common fields set at init, events logged per NPS job execution

### radar-backend (Serilog)

radar-backend uses `Serilog.AspNetCore` with GCP Cloud Logging sink. Structured JSON logs flow to the Ops Agent pipeline described above. This is the most structured logging in the platform.

## Metrics

### Jenkins monitoring plugins

Five monitoring-related plugins are installed on every Jenkins master:

| Plugin | Purpose | Configuration |
|--------|---------|---------------|
| **monitoring** | JVM stats, request tracing, thread dumps | Installed, default config |
| **prometheus** | Exposes `/prometheus` endpoint for scraping | Installed, no known scraper configured |
| **influxdb** | Publishes build data to InfluxDB | Installed, no InfluxDB endpoint configured |
| **metrics-graphite** | Publishes JVM metrics to Graphite | Installed, no Graphite endpoint configured |
| **logstash** | Ships logs to Logstash/Elasticsearch | Installed, no endpoint configured |

All five are installed via `plugins.yml` in `orbit-jenkins-master-legacy` but **none have custom configuration**. The prometheus plugin exposes a `/prometheus` endpoint by default, but there is no evidence of a Prometheus server scraping it.

### Host metrics only

GCP Ops Agent collects CPU, memory, disk, and network metrics from all control-plane VMs. These are available in GCP Cloud Monitoring but there are no custom dashboards or alert policies found in the codebase.

## Health checks

### radar-backend

The backend CLAUDE.md mentions `HealthCheck` and the `Launchpad.xml` references it, suggesting ASP.NET health check middleware is configured. No custom health check endpoint logic was found in the codebase grep.

### orbit-provisioner

No health check endpoints found. The provisioner is a long-running AMQP consumer — its liveness is inferred from whether it processes RabbitMQ messages.

### RabbitMQ

`ensure-rabbitmq.sh` performs a startup-time readiness check via `rabbitmq-diagnostics check_port_connectivity`. The management plugin (port 15672) provides a web UI and API that could be used for monitoring, but no automated health polling was found.

### orbit-reverse-proxy

No health endpoint. The proxy listens on port 9999 (management), but the purpose of this port is for cache-flush API calls, not health monitoring.

## Dashboards

**None found.** No Grafana, no custom GCP Cloud Monitoring dashboards, no Datadog, no New Relic, no Sentry integrations exist in any of the 18 repos examined.

GCP Cloud Monitoring's auto-generated dashboards (from Ops Agent host metrics) are the only visualization layer.

## Alerting

**None found.** No PagerDuty, OpsGenie, or GCP alerting policies in any repo. No on-call rotation configuration. No automated incident response.

The only "alerting" mechanism is:
- GChat notifications from `trigger_master_builds.py` (validation suite results)
- Jenkins email notifications for build failures (via `email-ext` and `Office-365-Connector` plugins)

These are build-level notifications, not infrastructure monitoring alerts.

## Gaps summary

| Area | Current state | Gap |
|------|--------------|-----|
| **Log aggregation** | GCP Ops Agent on all VMs, Serilog in backend | Adequate for control plane |
| **Log search/analysis** | GCP Cloud Logging console | No dedicated log analysis tool |
| **Application metrics** | Jenkins plugins installed but unconfigured | No metrics collection pipeline |
| **Infrastructure metrics** | Ops Agent host metrics only | No custom dashboards |
| **Health checks** | RabbitMQ at startup only | No continuous liveness/readiness probes |
| **Dashboards** | None | No visibility into system health at a glance |
| **Alerting** | None (build notifications only) | No infrastructure alerting |
| **Tracing** | None | No distributed tracing (Radar → provisioner → NPS) |
| **NPS telemetry** | Splunk integration | Functional but separate from control-plane monitoring |
| **Uptime monitoring** | None found | No external synthetic checks |

## AppDynamics

`orbit-ansible-template-configuration/files/jenkins.py` references AppDynamics in the `fixJavaOptions()` function (Jenkins master JVM options). AppDynamics agents appear to be installed on Windows build nodes — found in `orbit-node-changes` summary logs across 20+ Windows node templates. This is an enterprise APM tool but its configuration is managed outside the Orbit repos examined.

## Key relationships

- **orbit-delivery** — deploys the Ops Agent configuration on control-plane VMs
- **orbit-jenkins-master-legacy** — deploys Ops Agent on Jenkins masters, installs monitoring plugins
- **PDS-NPS** — owns the Splunk integration for build node telemetry
- **radar-backend** — Serilog structured logging, potential HealthCheck middleware
- **GCP Cloud Monitoring** — the de facto monitoring backend (receives all Ops Agent data)

<!-- UNKNOWN: Are there GCP alert policies defined outside the codebase (via Console/Terraform in another repo)? -->
<!-- UNKNOWN: Is anyone actively monitoring the Prometheus endpoint exposed by Jenkins? -->
<!-- UNKNOWN: What AppDynamics coverage exists and who manages it? -->
<!-- UNKNOWN: Are there SLOs defined for Radar API availability or Jenkins master uptime? -->
