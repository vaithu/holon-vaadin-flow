-- Load engine (Phase 4): files a scenario version needs on a worker (k6 script, runtime library, test data,
-- the scrubbed recording). Artifacts belong to an immutable version and are immutable themselves.
CREATE TABLE scenario_artifact (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    scenario_version_id UUID NOT NULL REFERENCES scenario_version (id) ON DELETE CASCADE,
    name                TEXT NOT NULL CHECK (name ~ '^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$'),
    media_type          TEXT NOT NULL,
    size_bytes          BIGINT NOT NULL CHECK (size_bytes >= 0),
    sha256              CHAR(64) NOT NULL CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    content             BYTEA NOT NULL,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (scenario_version_id, name)
);

CREATE FUNCTION scenario_artifact_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'scenario artifacts are immutable; create a new scenario version instead';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER scenario_artifact_no_update BEFORE UPDATE ON scenario_artifact
    FOR EACH ROW EXECUTE FUNCTION scenario_artifact_immutable();
