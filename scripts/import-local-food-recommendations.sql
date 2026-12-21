CREATE TEMP TABLE local_food_stage (
  slug text, name text, description text, recommended_menu text, address text,
  city text, country text, category text, latitude text, longitude text,
  tags text, source text, source_url text
);
\copy local_food_stage FROM '/tmp/local-food-recommendations.csv' WITH (FORMAT csv, HEADER true, ENCODING 'UTF8');
INSERT INTO destinations (id, name, description, recommended_menu, address, city, country, category, latitude, longitude, tags, source)
SELECT
  (substr(md5('local-food:' || slug),1,8) || '-' || substr(md5('local-food:' || slug),9,4) || '-' || substr(md5('local-food:' || slug),13,4) || '-' || substr(md5('local-food:' || slug),17,4) || '-' || substr(md5('local-food:' || slug),21,12))::uuid,
  left(name,200), left(description,1200), recommended_menu, left(address,400), left(city,120), left(country,120), left(category,40),
  nullif(latitude,'')::double precision, nullif(longitude,'')::double precision, replace(tags, ';', ','), left(source,80)
FROM local_food_stage
ON CONFLICT DO NOTHING;
SELECT count(*) AS local_food_destinations, count(*) FILTER (WHERE recommended_menu IS NOT NULL) AS with_menu
FROM destinations WHERE source IN ('danangfantasticity','hoianworldheritage','huetripo','official-restaurant','vietnam.travel','visithue');
