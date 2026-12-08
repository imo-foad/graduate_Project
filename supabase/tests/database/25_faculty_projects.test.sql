-- 0047: verified faculty supervision, student membership and least-privilege approval.
begin;
create extension if not exists pgtap with schema extensions;
select * from no_plan();

create schema tests;
grant usage on schema tests to anon, authenticated, service_role;
create table tests.ids (k text primary key, v uuid not null);
grant select, insert on tests.ids to anon, authenticated, service_role;
create function tests.id(p_key text) returns uuid
language sql stable
as $f$ select v from tests.ids where k = p_key $f$;

create function tests.mk_identity_user(p_key text, p_type text, p_ref text)
returns uuid language plpgsql as $f$
declare
  v_id uuid := gen_random_uuid();
  v_metadata jsonb := jsonb_build_object(
    'full_name', p_key,
    'registration_flow', 'EMAIL_IDENTITY_VERIFICATION'
  );
begin
  if p_type not in ('FACULTY','STUDENT') then
    raise exception 'INVALID_TEST_IDENTITY';
  end if;

  insert into auth.users (id, aud, role, email, email_confirmed_at, raw_user_meta_data)
  values (v_id, 'authenticated', 'authenticated', p_key || '@faculty-project-tests.local', now(), v_metadata);
  insert into tests.ids(k,v) values (p_key,v_id);
  insert into public.human_identities
    (profile_id, identity_type, institution_ref, status, verification_source, verified_at)
  values
    (v_id, p_type, p_ref, 'VERIFIED', 'SYNTHETIC_SEED', now());
  update public.profiles set account_status = 'ACTIVE' where id = v_id;
  return v_id;
end
$f$;

create function tests.as_user(p_uid uuid, p_sql text)
returns text language sql immutable as $f$
  select format(
    'select set_config(%L, %L, true); select set_config(%L, %L, true); ',
    'request.jwt.claims',
    jsonb_build_object('sub', p_uid, 'role', 'authenticated')::text,
    'role',
    'authenticated'
  ) || p_sql
$f$;

select tests.mk_identity_user('faculty_a', 'FACULTY', 'SYNTH-FAC-9001');
select tests.mk_identity_user('faculty_b', 'FACULTY', 'SYNTH-FAC-9002');
select tests.mk_identity_user('student_a', 'STUDENT', 'SYNTH-STU-9001');
select tests.mk_identity_user('student_b', 'STUDENT', 'SYNTH-STU-9002');
select tests.mk_identity_user('student_c', 'STUDENT', 'SYNTH-STU-9003');

insert into public.faculty_academic_records
  (profile_id, institution_ref, department, specialization, academic_title, record_source)
values
  (tests.id('faculty_a'), 'SYNTH-FAC-9001', 'Computer Science', 'Distributed Systems', 'PROFESSOR', 'SYNTHETIC_SEED'),
  (tests.id('faculty_b'), 'SYNTH-FAC-9002', 'Artificial Intelligence', 'Machine Learning', 'LECTURER', 'SYNTHETIC_SEED');

insert into public.graduation_projects
  (id, seed_key, supervisor_profile_id, title, term, status, progress_percent)
values
  ('91000000-0000-4000-8000-000000000001', 'faculty-a-project-1', tests.id('faculty_a'),
   'Project supervised by A', '2026/2027', 'in_progress', 65),
  ('91000000-0000-4000-8000-000000000002', 'faculty-a-project-2', tests.id('faculty_a'),
   'Second project supervised by A', '2026/2027', 'in_progress', 40),
  ('91000000-0000-4000-8000-000000000003', 'faculty-b-project-1', tests.id('faculty_b'),
   'Project supervised by B', '2026/2027', 'completed', 100);

insert into public.graduation_project_students (project_id, student_profile_id, student_name)
values
  ('91000000-0000-4000-8000-000000000001', tests.id('student_a'), 'Student A'),
  ('91000000-0000-4000-8000-000000000001', tests.id('student_b'), 'Student B'),
  ('91000000-0000-4000-8000-000000000002', tests.id('student_c'), 'Student C'),
  ('91000000-0000-4000-8000-000000000003', tests.id('student_b'), 'Student B');

-- Clients can read their projects and memberships but cannot create projects or rewrite their metadata.
select is(has_table_privilege('authenticated', 'public.graduation_projects', 'SELECT'), true,
  'authenticated can read graduation projects through RLS');
select is(has_column_privilege('authenticated', 'public.graduation_projects', 'status', 'UPDATE'), true,
  'authenticated can update the supervised project status');
select is(has_column_privilege('authenticated', 'public.graduation_projects', 'progress_percent', 'UPDATE'), true,
  'authenticated can update the supervised project progress');
select is(has_column_privilege('authenticated', 'public.graduation_projects', 'title', 'UPDATE'), false,
  'authenticated cannot rewrite the project title');
select is(has_column_privilege('authenticated', 'public.graduation_projects', 'supervisor_profile_id', 'UPDATE'), false,
  'authenticated cannot transfer project supervision');
select is(has_table_privilege('authenticated', 'public.graduation_projects', 'INSERT'), false,
  'authenticated cannot create or self-assign graduation projects');
select is(has_table_privilege('authenticated', 'public.graduation_projects', 'DELETE'), false,
  'authenticated cannot delete graduation projects');
select is(has_table_privilege('authenticated', 'public.graduation_project_students', 'INSERT'), false,
  'authenticated cannot add or replace project students');

-- Faculty A sees both assigned projects and only their student-name snapshots.
select set_config('request.jwt.claims', jsonb_build_object('sub', tests.id('faculty_a'), 'role', 'authenticated')::text, true);
set local role authenticated;
select is((select count(*)::int from public.graduation_projects), 2,
  'faculty sees exactly the projects assigned to their account');
select is((select count(*)::int from public.graduation_project_students), 3,
  'faculty sees student memberships for their own projects only');
update public.graduation_projects
   set status = 'completed', progress_percent = 100
 where id = '91000000-0000-4000-8000-000000000001';
reset role;
select is((select status from public.graduation_projects where id = '91000000-0000-4000-8000-000000000001'),
  'completed', 'supervisor can approve completion of their own project');
select is((select progress_percent::int from public.graduation_projects where id = '91000000-0000-4000-8000-000000000001'),
  100, 'approval stores 100 percent completion');

-- A supervisor cannot change another supervisor's project, even when its UUID is known.
select set_config('request.jwt.claims', jsonb_build_object('sub', tests.id('faculty_a'), 'role', 'authenticated')::text, true);
set local role authenticated;
update public.graduation_projects
   set status = 'in_progress', progress_percent = 10
 where id = '91000000-0000-4000-8000-000000000003';
reset role;
select is((select status from public.graduation_projects where id = '91000000-0000-4000-8000-000000000003'),
  'completed', 'RLS prevents changing another supervisor project');

select set_config('request.jwt.claims', jsonb_build_object('sub', tests.id('faculty_b'), 'role', 'authenticated')::text, true);
set local role authenticated;
select is((select count(*)::int from public.graduation_projects), 1,
  'faculty B sees only their own assigned project');
select is((select count(*)::int from public.graduation_project_students), 1,
  'faculty B sees only student memberships for their project');
reset role;

select set_config('request.jwt.claims', jsonb_build_object('sub', tests.id('student_a'), 'role', 'authenticated')::text, true);
set local role authenticated;
select is((select count(*)::int from public.graduation_projects), 0,
  'a student cannot read the supervisor project queue');
select is((select count(*)::int from public.graduation_project_students), 0,
  'a student cannot read supervisor-only membership rows');
reset role;

-- Ownership of a project is restricted to verified FACULTY; memberships to verified STUDENT.
select throws_ok(
  format('insert into public.graduation_projects(seed_key, supervisor_profile_id, title, term) values (%L, %L, %L, %L)',
    'invalid-supervisor', tests.id('student_a'), 'Invalid project', '2026/2027'),
  '23514', 'VERIFIED_FACULTY_SUPERVISOR_REQUIRED',
  'a student identity cannot be assigned as a faculty supervisor'
);
select throws_ok(
  format('insert into public.graduation_project_students(project_id, student_profile_id, student_name) values (%L, %L, %L)',
    '91000000-0000-4000-8000-000000000001', tests.id('faculty_a'), 'Faculty A'),
  '23514', 'VERIFIED_STUDENT_MEMBER_REQUIRED',
  'a faculty identity cannot be added as a student member'
);

select * from finish();
rollback;
