-- PostgreSQL example. Only on a disposable database.
CREATE TABLE IF NOT EXISTS lab_quotes (
  id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
  amount numeric(12,2) NOT NULL
);
ALTER TABLE lab_quotes ADD COLUMN IF NOT EXISTS fee numeric(12,2);
