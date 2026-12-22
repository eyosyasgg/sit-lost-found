-- =====================================================
-- SIT Campus Lost and Found System
-- N07: Report Lookup Indexes
-- =====================================================

BEGIN;

-- Index for finding reports submitted by a reporter.
CREATE INDEX IF NOT EXISTS idx_reports_reporter_id
    ON sit.reports (reporter_id);


-- Index for the recent-first report feed.
-- Matches: ORDER BY created_at DESC, id ASC
CREATE INDEX IF NOT EXISTS idx_reports_created_at_id
    ON sit.reports (created_at DESC, id ASC);

COMMIT;

-- =====================================================
-- End of N07 report lookup indexes
-- =====================================================
