CREATE TEMP TABLE destination_import_stage (
  source_id text, name text, description text, editorial_review text, address text,
  city text, country text, category text, latitude text, longitude text, tags text, source text
);
\copy destination_import_stage FROM '/tmp/vietnam-tourism-catalog-import.csv' WITH (FORMAT csv, HEADER true, ENCODING 'UTF8');
INSERT INTO destinations (id, name, description, editorial_review, address, city, country, category, latitude, longitude, tags, source)
SELECT
  (substr(md5('vietnamtourism-catalog:' || source_id),1,8) || '-' || substr(md5('vietnamtourism-catalog:' || source_id),9,4) || '-' || substr(md5('vietnamtourism-catalog:' || source_id),13,4) || '-' || substr(md5('vietnamtourism-catalog:' || source_id),17,4) || '-' || substr(md5('vietnamtourism-catalog:' || source_id),21,12))::uuid,
  left(name,200), left(description,1200), editorial_review, left(address,400), left(city,120), left(country,120), left(category,40),
  nullif(latitude,'')::double precision, nullif(longitude,'')::double precision, coalesce(tags,''), left(source,80)
FROM (SELECT DISTINCT ON (source_id) * FROM destination_import_stage ORDER BY source_id) s
ON CONFLICT DO NOTHING;
SELECT source, count(*) AS records, count(*) FILTER (WHERE latitude IS NULL OR longitude IS NULL) AS without_coordinates
FROM destinations GROUP BY source ORDER BY source;
