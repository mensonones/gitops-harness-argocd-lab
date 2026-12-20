-- Review transaction size/locks before adapting to production.
UPDATE lab_quotes SET fee = round(amount * 0.025, 2) WHERE fee IS NULL;
