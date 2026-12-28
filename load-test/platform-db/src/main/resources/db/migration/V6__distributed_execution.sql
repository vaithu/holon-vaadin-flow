-- Distributed execution (Phase 7). Never edit an applied migration; add a new version instead.

-- Coordinated start: a worker reports 'ready' once its files and secrets are prepared; when every worker of the run
-- is ready the control plane sets start_at, and all of them begin load at that moment.
ALTER TABLE test_run_worker DROP CONSTRAINT test_run_worker_status_check;
ALTER TABLE test_run_worker ADD CONSTRAINT test_run_worker_status_check
    CHECK (status IN ('assigned', 'ready', 'running', 'finished', 'failed'));
ALTER TABLE test_run ADD COLUMN start_at TIMESTAMPTZ;

-- Mergeable per-worker results (HdrHistograms for trends, sums for counters and rates). The control plane merges
-- every partial of a run into scope 'run' metrics, so run-level percentiles are computed over all samples rather
-- than averaged from per-worker percentiles.
CREATE TABLE run_metric_partial (
    test_run_id UUID         NOT NULL REFERENCES test_run (id) ON DELETE CASCADE,
    -- the uploading worker, e.g. 'worker:k6-1'
    scope       VARCHAR(200) NOT NULL,
    payload     JSONB        NOT NULL,
    received_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (test_run_id, scope)
);
