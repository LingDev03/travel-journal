UPDATE destinations
SET ward = CASE
    WHEN ward ILIKE 'Phường%' THEN 'Phường' || substr(ward, 7)
    WHEN ward ILIKE 'Thị trấn%' THEN 'Thị trấn' || substr(ward, 9)
    WHEN ward ILIKE 'Xã%' THEN 'Xã' || substr(ward, 3)
    ELSE ward
END
WHERE ward IS NOT NULL;
