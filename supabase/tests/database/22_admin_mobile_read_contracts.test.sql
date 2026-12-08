begin;
create extension if not exists pgtap with schema extensions;
select * from no_plan();

create schema tests;
grant usage on schema tests to anon, authenticated, service_role;
create table tests.ids (k text primary key, v uuid not null);
grant select, insert on tests.ids to anon, authenticated, service_role;

create function tests.mk_user(p_key text) returns uuid language plpgsql as $f$
declare v uuid := gen_random_uuid();
begin
  insert into auth.users (
    id, aud, role, email, email_confirmed_at, raw_user_meta_data
  ) values (
    v, 'authenticated', 'authenticated', p_key || '@admin-rpc.test',
    now(), jsonb_build_object('full_name', 'Test ' || p_key)
  );
  insert into tests.ids values (p_key, v);
  return v;
end $f$;

create function tests.id(p_key text) returns uuid language sql stable as $f$
  select v from tests.ids where k = p_key
$f$;

create function tests.login(p_key text) returns void language plpgsql as $f$
begin
  perform set_config(
    'request.jwt.claims',
    jsonb_build_object('sub', tests.id(p_key), 'role', 'authenticated')::text,
    true
  );
  perform set_config('role', 'authenticated', true);
end $f$;

select tests.mk_user('admin');
select tests.mk_user('ordinary');
select tests.mk_user('identity_subject');
select tests.mk_user('company_creator');
reset role;

insert into private.platform_admins(user_id, is_active)
values (tests.id('admin'), true);

insert into public.human_identities (
  profile_id, identity_type, institution_ref, status,
  verification_source, attributes
) values (
  tests.id('identity_subject'), 'GRADUATE', 'SYNTH-GRAD-0099', 'PENDING',
  'INSTITUTION_PROVIDER',
  jsonb_build_object('department', 'Computer Science', 'graduation_year', 2024)
);

insert into public.companies(id, name, created_by, verification_status)
values (
  'badd0000-0000-4000-8000-000000000001',
  'Admin Queue Test Company',
  tests.id('company_creator'),
  'PENDING_REVIEW'
);

insert into public.company_memberships(company_id, user_id, role, is_active)
values
  ('badd0000-0000-4000-8000-000000000001', tests.id('company_creator'), 'OWNER', true),
  ('badd0000-0000-4000-8000-000000000001', tests.id('identity_subject'), 'RECRUITER', true);

insert into private.account_deletion_requests(user_id, status, reason)
values (tests.id('identity_subject'), 'REQUESTED', 'Test account deletion request');

insert into private.social_moderation_events(
  target_type, target_id, action, actor_user_id, reason
) values (
  'POST', 'badd0000-0000-4000-8000-000000000002',
  'HIDE', tests.id('admin'), 'Policy violation'
);

select tests.login('ordinary');
select throws_ok(
  $$ select * from public.get_admin_dashboard() $$,
  'PT403', 'ADMIN_REQUIRED',
  'ordinary authenticated account cannot read admin dashboard'
);
select throws_ok(
  $$ select * from public.get_admin_company_review_queue() $$,
  'PT403', 'ADMIN_REQUIRED',
  'ordinary authenticated account cannot read company review queue'
);
select throws_ok(
  $$ select * from public.get_admin_identity_review_queue() $$,
  'PT403', 'ADMIN_REQUIRED',
  'ordinary authenticated account cannot read identity review queue'
);
select throws_ok(
  $$ select * from public.get_admin_platform_jobs() $$,
  'PT403', 'ADMIN_REQUIRED',
  'ordinary authenticated account cannot read platform admin jobs'
);
select throws_ok(
  $$ select * from public.get_admin_social_moderation_log() $$,
  'PT403', 'ADMIN_REQUIRED',
  'ordinary authenticated account cannot read moderation audit log'
);
select throws_ok(
  $$ select public.transfer_company_membership_ownership(
       'badd0000-0000-4000-8000-000000000001', tests.id('identity_subject'), 'Routine ownership handover')
  $$,
  'PT403', 'ADMIN_REQUIRED',
  'ordinary account cannot transfer company owner membership'
);
select throws_ok(
  $$ select public.transfer_company_creator_profile(
       'badd0000-0000-4000-8000-000000000001', tests.id('identity_subject'), 'Routine creator handover')
  $$,
  'PT403', 'ADMIN_REQUIRED',
  'ordinary account cannot transfer company creator'
);

reset role;
select tests.login('admin');

select is(
  public.transfer_company_membership_ownership(
    'badd0000-0000-4000-8000-000000000001',
    tests.id('identity_subject'),
    'Transfer company owner membership'
  ),
  true,
  'admin can transfer owner membership independently'
);

reset role;
select is(
  (select role from public.company_memberships
    where company_id = 'badd0000-0000-4000-8000-000000000001'
      and user_id = tests.id('identity_subject')),
  'OWNER',
  'owner membership is transferred to the selected active member'
);
select is(
  (select created_by from public.companies
    where id = 'badd0000-0000-4000-8000-000000000001'),
  tests.id('company_creator'),
  'owner membership transfer does not rewrite the company creator'
);
select is(
  (select reason from private.company_role_audit
    where company_id = 'badd0000-0000-4000-8000-000000000001'
    order by created_at desc limit 1),
  'Transfer company owner membership',
  'owner membership transfer records its required reason'
);

select tests.login('admin');
select is(
  public.transfer_company_creator_profile(
    'badd0000-0000-4000-8000-000000000001',
    tests.id('identity_subject'),
    'Transfer company creator profile'
  ),
  true,
  'admin can transfer the company creator independently'
);

reset role;
select is(
  (select created_by from public.companies
    where id = 'badd0000-0000-4000-8000-000000000001'),
  tests.id('identity_subject'),
  'creator transfer updates companies.created_by'
);
select is(
  (select details ->> 'reason' from private.platform_admin_audit
    where action = 'COMPANY_CREATOR_TRANSFERRED'
      and reference_id = 'badd0000-0000-4000-8000-000000000001'
    order by occurred_at desc limit 1),
  'Transfer company creator profile',
  'creator transfer records its required reason in the admin audit'
);

select tests.login('admin');
insert into tests.ids values (
  'admin_job',
  (public.create_admin_job(
    'Admin Mobile Platform Job',
    'Alumni Connect',
    'A real platform-managed job description for admin screens.',
    null, 'ONSITE', null, 'FULL_TIME', 'FRESH_GRADUATE'
  )).id
);

select is(
  (select title from public.get_admin_platform_jobs(tests.id('admin_job'))),
  'Admin Mobile Platform Job',
  'platform admin jobs RPC returns the real admin-created job'
);
select is(
  (select applicant_count from public.get_admin_platform_jobs(tests.id('admin_job'))),
  0::bigint,
  'platform admin jobs RPC returns the current applicant count'
);

select is(
  (select companies_to_review from public.get_admin_dashboard()),
  1::bigint,
  'admin dashboard counts pending companies'
);
select is(
  (select deletion_requests from public.get_admin_dashboard()),
  1::bigint,
  'admin dashboard counts requested account deletions'
);

select is(
  (select name from public.get_admin_company_review_queue()),
  'Admin Queue Test Company',
  'company review queue returns pending company'
);
select is(
  (select creator_name from public.get_admin_company_review_queue()),
  'Test identity_subject',
  'company review queue reflects the current creator after the audited profile transfer'
);
select is(
  (select history -> 0 ->> 'kind' from public.get_admin_company_review_queue()),
  'created',
  'company review queue includes the creation event'
);

select is(
  (select kind from public.get_admin_identity_review_queue()),
  'graduate',
  'identity review queue lowercases the supported identity kind'
);
select is(
  (select department from public.get_admin_identity_review_queue()),
  'Computer Science',
  'identity review queue returns the safe department attribute'
);
select is(
  (select masked_ref from public.get_admin_identity_review_queue()),
  'SYN••••99',
  'identity review queue masks the institution reference'
);

select is(
  (select action from public.get_admin_social_moderation_log()),
  'hide',
  'moderation log returns a screen-compatible action'
);
select is(
  (select content_moderation_status from public.get_admin_social_moderation_log()),
  'MISSING',
  'moderation log marks unavailable content as missing'
);

select * from finish();
rollback;
