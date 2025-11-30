-- Add scenario_code and client_name to invoice_records
ALTER TABLE invoice_records ADD COLUMN scenario_code VARCHAR(50);
ALTER TABLE invoice_records ADD COLUMN client_name VARCHAR(200);

-- Add source field to invoice_metadata
ALTER TABLE invoice_metadata ADD COLUMN source VARCHAR(255);

-- Note: MySQL doesn't support COMMENT ON COLUMN syntax like PostgreSQL
-- Comments can be added inline during column creation or with ALTER TABLE MODIFY 