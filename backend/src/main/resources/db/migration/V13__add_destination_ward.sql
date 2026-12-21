ALTER TABLE destinations ADD COLUMN ward VARCHAR(120);
UPDATE destinations
SET ward = NULLIF(btrim(regexp_replace((regexp_match(address, '.*((?:Phường|Xã|Thị trấn)[[:space:]]+[^,]+)', 'i'))[1], '[[:space:]]+', ' ', 'g')), '')
WHERE address ~* '(Phường|Xã|Thị trấn)[[:space:]]';
CREATE INDEX destinations_ward_idx ON destinations(ward);
