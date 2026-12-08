-- 0047: narrow, admin-guarded read contracts for the Android administration screens.
-- The mobile client never receives direct access to private queues or cross-user identity rows.

create or replace function public.get_admin_dashboard()
returns table (
  companies_to_review bigint,
  open_reports bigint,
  deletion_requests bigint,
  platform_jobs bigint
)
language plpgsql
stable
security definer
set search_path = ''
as $get_admin_dashboard$
begin
  if not private.is_platform_admin() then
    raise exception 'ADMIN_REQUIRED' using errcode = 'PT403';
  end if;

  return query
  select
    (select count(*)::bigint
       from public.companies c
      where c.verification_status = 'PENDING_REVIEW'),
    (select count(*)::bigint
       from private.social_content_reports r
      where r.status = 'OPEN'),
    (select count(*)::bigint
       from private.account_deletion_requests d
      where d.status = 'REQUESTED'),
    (select count(*)::bigint
       from public.opportunities o
      where o.type = 'JOB' and o.company_id is null and not o.is_sample);
end
$get_admin_dashboard$;

create or replace function public.get_admin_platform_jobs(
  p_opportunity_id uuid default null
)
returns table (
  id uuid,
  title text,
  description text,
  status text,
  applicant_count bigint
)
language plpgsql
stable
security definer
set search_path = ''
as $get_admin_platform_jobs$
begin
  if not private.is_platform_admin() then
    raise exception 'ADMIN_REQUIRED' using errcode = 'PT403';
  end if;

  return query
  select o.id, o.title, o.description, o.status,
         count(a.id)::bigint
    from public.opportunities o
    left join public.applications a on a.opportunity_id = o.id
   where o.type = 'JOB'
     and o.company_id is null
     and not o.is_sample
     and (p_opportunity_id is null or o.id = p_opportunity_id)
   group by o.id, o.title, o.description, o.status, o.created_at
   order by o.created_at desc, o.id;
end
$get_admin_platform_jobs$;

create or replace function public.get_admin_company_review_queue(
  p_limit integer default 50
)
returns table (
  id uuid,
  name text,
  initial text,
  creator_name text,
  created_at timestamptz,
  verification text,
  history jsonb
)
language plpgsql
stable
security definer
set search_path = ''
as $get_admin_company_review_queue$
begin
  if not private.is_platform_admin() then
    raise exception 'ADMIN_REQUIRED' using errcode = 'PT403';
  end if;
  if p_limit is null or p_limit < 1 or p_limit > 100 then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  return query
  select
    c.id,
    c.name,
    left(upper(btrim(c.name)), 1),
    coalesce(p.full_name, ''),
    c.created_at,
    lower(c.verification_status),
    coalesce((
      select jsonb_agg(
        jsonb_build_object('kind', events.kind, 'at', events.occurred_at)
        order by events.occurred_at desc, events.priority
      )
      from (
        select lower(h.new_status) as kind, h.changed_at as occurred_at, 0 as priority
          from public.company_verification_history h
         where h.company_id = c.id
        union all
        select 'created'::text, c.created_at, 1
      ) events
    ), '[]'::jsonb)
  from public.companies c
  left join public.profiles p on p.id = c.created_by
  where c.verification_status = 'PENDING_REVIEW'
  order by c.created_at asc, c.id
  limit p_limit;
end
$get_admin_company_review_queue$;

create or replace function public.get_admin_identity_review_queue(
  p_limit integer default 50
)
returns table (
  id uuid,
  kind text,
  department text,
  graduation_year integer,
  requested_at timestamptz,
  masked_ref text
)
language plpgsql
stable
security definer
set search_path = ''
as $get_admin_identity_review_queue$
begin
  if not private.is_platform_admin() then
    raise exception 'ADMIN_REQUIRED' using errcode = 'PT403';
  end if;
  if p_limit is null or p_limit < 1 or p_limit > 100 then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  return query
  select
    h.id,
    lower(h.identity_type),
    coalesce(nullif(btrim(h.attributes ->> 'department'), ''),
             nullif(btrim(h.attributes ->> 'major'), ''), ''),
    case
      when h.attributes ->> 'graduation_year' ~ '^[0-9]{4}$'
        then (h.attributes ->> 'graduation_year')::integer
      else null
    end,
    h.created_at,
    case
      when length(h.institution_ref) >= 5
        then left(h.institution_ref, 3) || '••••' || right(h.institution_ref, 2)
      else '••••'
    end
  from public.human_identities h
  where h.status = 'PENDING'
  order by h.created_at asc, h.id
  limit p_limit;
end
$get_admin_identity_review_queue$;

create or replace function public.get_admin_social_moderation_log(
  p_limit integer default 50
)
returns table (
  event_id uuid,
  target_type text,
  target_id uuid,
  action text,
  reason text,
  occurred_at timestamptz,
  content_moderation_status text
)
language plpgsql
stable
security definer
set search_path = ''
as $get_admin_social_moderation_log$
begin
  if not private.is_platform_admin() then
    raise exception 'ADMIN_REQUIRED' using errcode = 'PT403';
  end if;
  if p_limit is null or p_limit < 1 or p_limit > 100 then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  return query
  select
    e.id,
    lower(e.target_type),
    e.target_id,
    case e.action
      when 'DISMISS_REPORT' then 'dismiss'
      when 'RESOLVE_MISSING_TARGET' then 'dismiss'
      else lower(e.action)
    end,
    e.reason,
    e.occurred_at,
    case e.target_type
      when 'POST' then coalesce(
        (select p.moderation_status from public.social_posts p where p.id = e.target_id),
        'MISSING'
      )
      when 'COMMENT' then coalesce(
        (select c.moderation_status from public.social_post_comments c where c.id = e.target_id),
        'MISSING'
      )
      else 'MISSING'
    end
  from private.social_moderation_events e
  where e.action in ('HIDE', 'REMOVE', 'DISMISS_REPORT', 'RESOLVE_MISSING_TARGET')
  order by e.occurred_at desc, e.id desc
  limit p_limit;
end
$get_admin_social_moderation_log$;

revoke all on function public.get_admin_dashboard() from public, anon, authenticated;
revoke all on function public.get_admin_platform_jobs(uuid) from public, anon, authenticated;
revoke all on function public.get_admin_company_review_queue(integer) from public, anon, authenticated;
revoke all on function public.get_admin_identity_review_queue(integer) from public, anon, authenticated;
revoke all on function public.get_admin_social_moderation_log(integer) from public, anon, authenticated;

grant execute on function public.get_admin_dashboard(),
  public.get_admin_platform_jobs(uuid),
  public.get_admin_company_review_queue(integer),
  public.get_admin_identity_review_queue(integer),
  public.get_admin_social_moderation_log(integer)
to authenticated;

comment on function public.get_admin_platform_jobs(uuid) is
  'Admin-only list and detail read contract for real platform-managed JOB opportunities and applicant counts.';
comment on function public.get_admin_dashboard() is
  'Admin-only aggregate counts for the mobile administration dashboard.';
comment on function public.get_admin_company_review_queue(integer) is
  'Admin-only pending company review queue, including safe creator display name and verification history.';
comment on function public.get_admin_identity_review_queue(integer) is
  'Admin-only pending identity review queue; returns only a masked institution reference.';
comment on function public.get_admin_social_moderation_log(integer) is
  'Admin-only moderation audit log with target identity and current moderation state for safe restore controls.';


-- Keep the app's two ownership actions independent: membership OWNER transfer must not
-- rewrite companies.created_by, while creator transfer must not change company roles.
alter table private.company_role_audit
  add column if not exists reason text;

create or replace function public.transfer_company_membership_ownership(
  p_company_id uuid,
  p_new_owner_id uuid,
  p_reason text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $transfer_company_membership_ownership$
declare
  v_actor uuid := public._require_uid();
  v_old_owner uuid;
  v_target_role text;
begin
  if not private.is_platform_admin() then
    raise exception 'ADMIN_REQUIRED' using errcode = 'PT403';
  end if;
  if p_company_id is null or p_new_owner_id is null or
     p_reason is null or length(btrim(p_reason)) not between 8 and 1000 then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  perform 1 from public.companies where id = p_company_id for update;
  if not found then
    raise exception 'COMPANY_NOT_FOUND' using errcode = 'PT404';
  end if;

  select user_id into v_old_owner
    from public.company_memberships
   where company_id = p_company_id and role = 'OWNER' and is_active
   for update;
  if not found then
    raise exception 'COMPANY_OWNER_NOT_FOUND' using errcode = 'PT404';
  end if;
  if v_old_owner = p_new_owner_id then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  select role into v_target_role
    from public.company_memberships
   where company_id = p_company_id and user_id = p_new_owner_id and is_active
     and role in ('RECRUITER','VIEWER')
   for update;
  if not found then
    raise exception 'MEMBERSHIP_NOT_FOUND' using errcode = 'PT404';
  end if;

  update public.company_memberships
     set role = 'RECRUITER'
   where company_id = p_company_id and user_id = v_old_owner
     and role = 'OWNER' and is_active;

  update public.company_memberships
     set role = 'OWNER', is_active = true
   where company_id = p_company_id and user_id = p_new_owner_id;

  insert into private.company_role_audit(
    company_id, actor_user_id, target_user_id, action, old_role, new_role, reason
  ) values (
    p_company_id, v_actor, p_new_owner_id, 'OWNERSHIP_TRANSFERRED',
    v_target_role, 'OWNER', btrim(p_reason)
  );

  return true;
end
$transfer_company_membership_ownership$;

create or replace function public.transfer_company_creator_profile(
  p_company_id uuid,
  p_new_creator_id uuid,
  p_reason text
)
returns boolean
language plpgsql
security definer
set search_path = ''
as $transfer_company_creator_profile$
declare
  v_actor uuid := public._require_uid();
  v_old_creator uuid;
begin
  if not private.is_platform_admin() then
    raise exception 'ADMIN_REQUIRED' using errcode = 'PT403';
  end if;
  if p_company_id is null or p_new_creator_id is null or
     p_reason is null or length(btrim(p_reason)) not between 8 and 1000 then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  if not exists (select 1 from public.profiles where id = p_new_creator_id) then
    raise exception 'USER_NOT_FOUND' using errcode = 'PT404';
  end if;

  select created_by into v_old_creator
    from public.companies
   where id = p_company_id
   for update;
  if not found then
    raise exception 'COMPANY_NOT_FOUND' using errcode = 'PT404';
  end if;
  if v_old_creator = p_new_creator_id then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  update public.companies
     set created_by = p_new_creator_id
   where id = p_company_id;

  insert into private.platform_admin_audit(
    actor_user_id, target_user_id, action, reference_id, details
  ) values (
    v_actor, p_new_creator_id, 'COMPANY_CREATOR_TRANSFERRED', p_company_id,
    jsonb_build_object(
      'previous_creator_id', v_old_creator,
      'reason', btrim(p_reason)
    )
  );

  return true;
end
$transfer_company_creator_profile$;

revoke all on function public.transfer_company_membership_ownership(uuid, uuid, text)
  from public, anon, authenticated;
revoke all on function public.transfer_company_creator_profile(uuid, uuid, text)
  from public, anon, authenticated;
grant execute on function public.transfer_company_membership_ownership(uuid, uuid, text),
  public.transfer_company_creator_profile(uuid, uuid, text)
  to authenticated;

comment on function public.transfer_company_membership_ownership(uuid, uuid, text) is
  'Platform-admin-only company OWNER membership transfer. Does not change companies.created_by.';
comment on function public.transfer_company_creator_profile(uuid, uuid, text) is
  'Platform-admin-only companies.created_by transfer. Does not change company membership roles.';
