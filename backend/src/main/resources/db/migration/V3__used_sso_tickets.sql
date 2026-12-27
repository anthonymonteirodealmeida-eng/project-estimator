CREATE TABLE used_sso_tickets (
    ticket_id TEXT PRIMARY KEY,
    expires_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX used_sso_tickets_expires_at_idx ON used_sso_tickets (expires_at);
