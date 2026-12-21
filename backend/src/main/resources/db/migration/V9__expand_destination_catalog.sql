ALTER TABLE destinations ALTER COLUMN latitude DROP NOT NULL;
ALTER TABLE destinations ALTER COLUMN longitude DROP NOT NULL;
ALTER TABLE destinations ADD COLUMN editorial_review TEXT;
