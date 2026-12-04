# Spring Boot Observability

Observability is the ability to understand a running service from its outputs. For a Spring Boot
service the three useful signals are logs, metrics and health checks. Phase 1 of GroundTruth keeps
all three lightweight and free: no hosted monitoring account is required.

## Actuator endpoints

The Spring Boot Actuator module exposes operational endpoints over HTTP. The health endpoint
reports whether the application and its dependencies are usable. The info endpoint returns
build and application metadata. The Prometheus endpoint renders metrics in the text exposition
format that a Prometheus server can scrape. By default only health and info are exposed, so the
application configuration must include prometheus explicitly.

## Micrometer metrics

Micrometer is the metrics facade used by Spring Boot. Application code records counters, timers
and gauges through Micrometer, and a registry implementation exports them. A Counter counts
events such as completed ingest runs. A Timer records both the number of observations and their
duration, which is useful for request latency. Naming metrics with a stable prefix, such as
groundtruth.ask.latency, keeps dashboards and alerts readable.

## Structured logs

Structured logs are JSON objects with stable field names rather than free-form lines. A JSON log
line can carry the service name, the question, the retrieval strategy, the citation count and the
latency, so a log search can filter on those fields. The logstash logback encoder produces this
format from ordinary SLF4J calls. Logs should not contain secrets or full client documents.

## Health and readiness

A health check is only useful if it reflects real dependencies. A service that reports UP while
its database is unreachable will receive traffic it cannot serve. Spring Boot health indicators
check the datasource by default. In Docker Compose, a health check on PostgreSQL plus a dependency
condition on the API prevents the API from starting before migrations can run.
