-- Runtime role: DML only. Flyway connects as the owner and keeps DDL.
-- Passwords are supplied through Flyway placeholders, never written into this file.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = '${appUser}') THEN
        EXECUTE format('CREATE ROLE %I LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD %L',
                       '${appUser}', '${appPassword}');
    ELSE
        EXECUTE format('ALTER ROLE %I WITH LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD %L',
                       '${appUser}', '${appPassword}');
    END IF;
END
$$;

DO $$
BEGIN
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO %I', current_database(), '${appUser}');
END
$$;

GRANT USAGE ON SCHEMA public TO ${appUser};
GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE documents, chunks, ingest_runs, eval_runs TO ${appUser};
GRANT USAGE, SELECT ON SEQUENCE ingest_runs_id_seq TO ${appUser};
