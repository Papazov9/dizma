-- Add invoice_number column to bank_transactions table
-- This will store invoice numbers extracted from payment details

ALTER TABLE bank_transactions 
ADD COLUMN invoice_number VARCHAR(50) NULL COMMENT 'Invoice number extracted from payment details';

-- Create index for faster lookups
CREATE INDEX idx_bank_transactions_invoice_number ON bank_transactions(invoice_number); 