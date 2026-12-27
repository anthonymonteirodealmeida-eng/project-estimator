CREATE TABLE IF NOT EXISTS app_schema_metadata (
    id SMALLINT PRIMARY KEY,
    application_name VARCHAR(100) NOT NULL,
    initialized_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO app_schema_metadata (id, application_name)
VALUES (1, 'Anthony Project Estimator')
ON CONFLICT (id) DO NOTHING;
