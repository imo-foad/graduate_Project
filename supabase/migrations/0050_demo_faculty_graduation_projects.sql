-- 0050: demo faculty supervision data for the graduation-projects screen.
--
-- Place as: supabase/migrations/0050_demo_faculty_graduation_projects.sql
--
-- Why: 0047 creates graduation_projects, but nothing in the mobile app can create a
-- project (title, term, supervisor and membership are service-owned), so the faculty
-- projects screen stays empty for the demo account 00cd4f2c-fbb5-443b-99e2-e9efc3dc32ec.
-- This adds two clearly named demo projects, each with up to two verified students.
--
-- Idempotent: seed_key and (project_id, student_profile_id) make a second run a no-op.
-- Depends on: 0034 (faculty_academic_records), 0047 (graduation_projects).

do $demo_faculty_projects$
declare
  v_profile uuid := '00cd4f2c-fbb5-443b-99e2-e9efc3dc32ec';
  v_ref text;
  v_project uuid;
  v_student uuid;
  v_name text;
begin
  if not exists (select 1 from public.profiles p where p.id = v_profile) then
    raise notice 'DEMO_FACULTY_PROFILE_MISSING: skipping %', v_profile;
    return;
  end if;

  -- The supervisor guard on graduation_projects needs a VERIFIED FACULTY identity.
  select h.institution_ref into v_ref
    from public.human_identities h
   where h.profile_id = v_profile
     and h.identity_type = 'FACULTY'
     and h.status = 'VERIFIED'
     and h.institution_ref ~ '^SYNTH-FAC-[0-9]{4}$'
   order by h.verified_at desc nulls last
   limit 1;
  if v_ref is null then
    v_ref := 'SYNTH-FAC-9001';
  end if;

  insert into public.human_identities
    (profile_id, identity_type, institution_ref, status, verification_source, attributes, verified_at)
  values
    (v_profile, 'FACULTY', v_ref, 'VERIFIED', 'MANUAL_ADMIN',
     '{"seed_key":"demo-faculty-account","demo_verification":"SIMULATED_LOCAL_ONLY"}'::jsonb, now())
  on conflict (profile_id, identity_type, institution_ref) do update
    set status = 'VERIFIED',
        verified_at = now();

  insert into public.faculty_academic_records
    (profile_id, institution_ref, department, specialization, academic_title, record_source)
  values
    (v_profile, v_ref, 'Computer Science', 'Software Engineering', 'PROFESSOR', 'MANUAL_ADMIN')
  on conflict (profile_id) do update
    set institution_ref = excluded.institution_ref;

  insert into public.graduation_projects
    (seed_key, supervisor_profile_id, title, term, status, progress_percent)
  values
    ('demo-faculty-project-0001', v_profile, 'لوحة متابعة التدريب العملي',
     'الفصل الدراسي الأول 2026/2027', 'in_progress', 60),
    ('demo-faculty-project-0002', v_profile, 'تطبيق إدارة مكتبة الكلية',
     'الفصل الدراسي الثاني 2026/2027', 'in_progress', 25)
  on conflict (seed_key) do update
    set supervisor_profile_id = excluded.supervisor_profile_id,
        title = excluded.title,
        term = excluded.term,
        status = excluded.status,
        progress_percent = excluded.progress_percent;

  -- Students: only VERIFIED STUDENT identities pass the membership guard, and the
  -- display name is snapshotted here so supervisors never read private profile rows.
  for v_project in
    select gp.id
      from public.graduation_projects gp
     where gp.seed_key in ('demo-faculty-project-0001', 'demo-faculty-project-0002')
     order by gp.seed_key
  loop
    for v_student, v_name in
      select h.profile_id,
             coalesce(nullif(btrim(p.full_name), ''), 'طالب')
        from public.human_identities h
        join public.profiles p on p.id = h.profile_id
       where h.identity_type = 'STUDENT'
         and h.status = 'VERIFIED'
         and h.profile_id <> v_profile
       order by (h.attributes ->> 'seed_key') nulls last, h.created_at, h.profile_id
       limit 2
    loop
      insert into public.graduation_project_students
        (project_id, student_profile_id, student_name)
      values
        (v_project, v_student, v_name)
      on conflict (project_id, student_profile_id) do update
        set student_name = excluded.student_name;
    end loop;
  end loop;
end
$demo_faculty_projects$;
