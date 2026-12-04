# Docker Compose for a Local RAG Stack

Docker Compose describes a multi-container application in one file. For a RAG service it is a
convenient way to run the API, PostgreSQL with pgvector, an embedding service and a web frontend on
one machine with one command.

## Services and images

Each service has a name, an image or a build context, and optional environment variables, ports
and volumes. A build context points at a directory containing a Dockerfile; the resulting image is
tagged automatically. Using an image for PostgreSQL with the pgvector extension avoids installing
the extension by hand.

## Startup order

Compose starts services in dependency order, but starting a database container does not mean the
database is ready to accept connections. A healthcheck runs a command such as pg_isready inside
the container until it succeeds. A dependent service can then declare a condition on
service_healthy, so the API waits for PostgreSQL rather than crashing on the first migration.

## Volumes

A named volume stores database files outside the container lifecycle. Without one, stopping and
removing the container deletes the data and every re-ingestion starts from zero. A bind mount is
useful for development because it reflects host files immediately, but it is less portable. A
read-only mount is appropriate for a corpus that the container should not modify.

## Building images

A multi-stage Dockerfile builds the application in one stage and copies only the runtime artifact
into the final stage. This keeps the runtime image small and avoids shipping a compiler and build
cache. Layer order matters: copying dependency manifests and resolving them before copying source
lets Docker reuse the dependency layer when only source changes.

## Configuration

Environment variables are the normal way to configure a Compose stack: database URL, embedding
endpoint, model name and feature flags. Secrets should not be committed to the Compose file. A
sample environment file documents the variables, while the real values stay local.
