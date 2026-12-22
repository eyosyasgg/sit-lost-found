-- Supabase only. Create a private sit-report-photos bucket first (JPEG/PNG, 5 MB).
BEGIN;
CREATE TABLE IF NOT EXISTS sit.photo_uploads (
    name text PRIMARY KEY,
    expires_at timestamptz NOT NULL DEFAULT now() + interval '10 minutes'
);
REVOKE ALL ON sit.photo_uploads FROM PUBLIC, anon, authenticated, sit_app;

-- The JDBC role reserves random paths. It cannot choose or overwrite an object.
CREATE OR REPLACE FUNCTION sit.reserve_photo(ext text) RETURNS text
LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE path text;
BEGIN
    IF ext IS NULL OR ext NOT IN ('jpg','png') THEN
        RAISE EXCEPTION 'Unsupported image type';
    END IF;
    DELETE FROM sit.photo_uploads WHERE expires_at <= now();
    path := gen_random_uuid()::text || '.' || ext;
    INSERT INTO sit.photo_uploads(name) VALUES (path);
    RETURN path;
END;
$$;
REVOKE ALL ON FUNCTION sit.reserve_photo(text) FROM PUBLIC, anon, authenticated;
GRANT EXECUTE ON FUNCTION sit.reserve_photo(text) TO sit_app;

CREATE OR REPLACE FUNCTION sit.photo_pending(path text) RETURNS boolean
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = '' AS $$
    SELECT EXISTS(SELECT FROM sit.photo_uploads WHERE name = path AND expires_at > now())
       AND NOT EXISTS(SELECT FROM sit.reports WHERE image_url = 'sit-photo:' || path)
$$;
REVOKE ALL ON FUNCTION sit.photo_pending(text) FROM PUBLIC;
GRANT EXECUTE ON FUNCTION sit.photo_pending(text) TO anon;

DROP POLICY IF EXISTS sit_photo_insert ON storage.objects;
CREATE POLICY sit_photo_insert ON storage.objects FOR INSERT TO anon
WITH CHECK (bucket_id = 'sit-report-photos' AND sit.photo_pending(name));

-- Knowing the exact random object name allows download, never listing.
DROP POLICY IF EXISTS sit_photo_read ON storage.objects;
CREATE POLICY sit_photo_read ON storage.objects FOR SELECT TO anon
USING (bucket_id = 'sit-report-photos' AND (
    (storage.allow_any_operation(ARRAY['object.get_authenticated','object.get_authenticated_info'])
     AND name = (nullif(current_setting('request.headers', true), '')::jsonb ->> 'x-sit-photo'))
    OR (storage.allow_only_operation('object.delete') AND sit.photo_pending(name))
));

DROP POLICY IF EXISTS sit_photo_cleanup ON storage.objects;
CREATE POLICY sit_photo_cleanup ON storage.objects FOR DELETE TO anon
USING (bucket_id = 'sit-report-photos' AND sit.photo_pending(name));
COMMIT;
