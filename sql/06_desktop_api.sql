-- Supabase only. Apply after 05_report_photos.sql. The Edge Function is the only RPC caller.
BEGIN;
CREATE TABLE IF NOT EXISTS sit.desktop_sessions (
    digest bytea PRIMARY KEY,
    user_id text NOT NULL REFERENCES sit.app_users(id) ON DELETE CASCADE,
    expires_at timestamptz NOT NULL DEFAULT now() + interval '12 hours'
);
CREATE INDEX IF NOT EXISTS desktop_sessions_expiry ON sit.desktop_sessions(expires_at);
CREATE TABLE IF NOT EXISTS sit.desktop_limits (
    bucket bytea PRIMARY KEY,
    hits int NOT NULL,
    expires_at timestamptz NOT NULL
);
CREATE INDEX IF NOT EXISTS desktop_limits_expiry ON sit.desktop_limits(expires_at);
REVOKE ALL ON sit.desktop_sessions, sit.desktop_limits FROM PUBLIC, anon, authenticated, sit_app;
ALTER TABLE sit.photo_uploads ADD COLUMN IF NOT EXISTS desktop_owner text;

CREATE OR REPLACE FUNCTION sit.check_budget(scope text, maximum int) RETURNS boolean
LANGUAGE plpgsql SET search_path = '' AS $$
DECLARE n int;
BEGIN
    INSERT INTO sit.desktop_limits AS l VALUES
        (sha256(convert_to(scope,'UTF8')), 1, now()+interval '10 minutes')
    ON CONFLICT (bucket) DO UPDATE SET
        hits = CASE WHEN l.expires_at <= now() THEN 1 ELSE l.hits + 1 END,
        expires_at = CASE WHEN l.expires_at <= now() THEN excluded.expires_at ELSE l.expires_at END
    RETURNING hits INTO n;
    RETURN n <= maximum;
END $$;
REVOKE ALL ON FUNCTION sit.check_budget(text,int) FROM PUBLIC, anon, authenticated, sit_app;

CREATE OR REPLACE FUNCTION public.sit_desktop(op text, body jsonb, token text, source text)
RETURNS jsonb LANGUAGE plpgsql SECURITY DEFINER SET search_path = '' AS $$
DECLARE
    actor sit.app_users%ROWTYPE;
    entry sit.reports%ROWTYPE;
    session_key bytea := sha256(convert_to(token,'UTF8'));
    path text;
    photo text := body->>'image_url';
    kind text := body->>'report_type';
BEGIN
    IF op IN ('credentials','register') THEN
        DELETE FROM sit.desktop_limits WHERE expires_at <= now();
        DELETE FROM sit.desktop_sessions WHERE expires_at <= now();
        IF NOT sit.check_budget(op||':ip:'||source, CASE WHEN op='register' THEN 50 ELSE 200 END)
            OR NOT sit.check_budget(op||':email:'||(body->>'email'), 15) THEN
            RETURN '{"error":429}';
        END IF;
        IF op='credentials' THEN
            SELECT * INTO actor FROM sit.app_users WHERE email=body->>'email';
            RETURN jsonb_build_object('id',actor.id,'hash',actor.password_hash);
        END IF;
        INSERT INTO sit.app_users(full_name,email,password_hash,phone,telegram,student_id,dorm_block,dorm_number)
        VALUES (body->>'full_name',body->>'email',body->>'hash',body->>'phone',body->>'telegram',
            body->>'student_id',body->>'dorm_block',(body->>'dorm_number')::integer)
        ON CONFLICT DO NOTHING;
        IF NOT FOUND THEN RETURN '{"error":409}'; END IF;
        RETURN '{"ok":true}';
    END IF;

    IF token IS NULL OR length(token) < 64 THEN RETURN '{"error":401}'; END IF;
    IF op='session' THEN
        SELECT * INTO actor FROM sit.app_users WHERE id=body->>'id' AND password_hash=body->>'hash';
        IF NOT FOUND THEN RETURN '{"error":401}'; END IF;
        INSERT INTO sit.desktop_sessions(digest,user_id) VALUES (session_key,actor.id);
        RETURN to_jsonb(actor) - 'password_hash';
    END IF;
    IF op='logout' THEN
        DELETE FROM sit.desktop_sessions WHERE digest=session_key;
        RETURN '{"ok":true}';
    END IF;
    SELECT u.* INTO actor FROM sit.desktop_sessions s JOIN sit.app_users u ON s.user_id=u.id
        WHERE s.digest=session_key AND s.expires_at>now();
    IF NOT FOUND THEN RETURN '{"error":401}'; END IF;

    IF op='feed' THEN
        RETURN jsonb_build_object('items', COALESCE((SELECT jsonb_agg(t ORDER BY t.created_at DESC,t.id)
            FROM (SELECT * FROM sit.reports ORDER BY created_at DESC,id LIMIT 100 OFFSET (body->>'offset')::int) t),'[]'));
    END IF;
    IF NOT sit.check_budget('write:'||actor.id, 60) THEN RETURN '{"error":429}'; END IF;
    IF op='reserve' THEN
        path := sit.reserve_photo(body->>'extension');
        UPDATE sit.photo_uploads SET desktop_owner=actor.id WHERE name=path;
        RETURN jsonb_build_object('path',path);
    ELSIF op='insert' THEN
        IF photo LIKE 'sit-photo:%' THEN
            path := substr(photo,11);
            DELETE FROM sit.photo_uploads WHERE name=path AND desktop_owner=actor.id AND expires_at>now()
                AND EXISTS (SELECT FROM storage.objects o WHERE o.bucket_id='sit-report-photos' AND o.name=path);
            IF NOT FOUND THEN RETURN '{"error":400}'; END IF;
        END IF;
        INSERT INTO sit.reports(reporter_id,reporter_name,reporter_contact_info,report_type,
            title,description,category_tag,location,image_url,last_seen_time,urgent,dropoff_location,verification_question)
        VALUES(actor.id,actor.full_name,'Phone: '||actor.phone||' | Telegram: '||actor.telegram,kind,
            body->>'title',body->>'description',body->>'category_tag',body->>'location',photo,
            body->>'last_seen_time',(body->>'urgent')::boolean,body->>'dropoff_location',body->>'verification_question')
        RETURNING * INTO entry;
        RETURN to_jsonb(entry);
    ELSIF op='resolve' THEN
        SELECT * INTO entry FROM sit.reports WHERE id=body->>'id' FOR UPDATE;
        IF NOT FOUND THEN RETURN '{"error":404}'; END IF;
        IF actor.id<>entry.reporter_id AND NOT (actor.user_type='STAFF' AND actor.can_approve_retrieval) THEN
            RETURN '{"error":403}';
        END IF;
        IF NOT entry.resolved THEN
            UPDATE sit.reports SET resolved=true WHERE id=entry.id RETURNING * INTO entry;
        END IF;
        RETURN to_jsonb(entry);
    END IF;
    RETURN '{"error":400}';
END $$;
REVOKE ALL ON FUNCTION public.sit_desktop(text,jsonb,text,text) FROM PUBLIC, anon, authenticated, sit_app;
GRANT EXECUTE ON FUNCTION public.sit_desktop(text,jsonb,text,text) TO service_role;
NOTIFY pgrst, 'reload schema';
COMMIT;
