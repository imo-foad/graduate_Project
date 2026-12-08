-- Self-service provisioning of the caller's own graduate_profiles row, through an RPC.
--
-- Why: a FACULTY (or STUDENT) account has no graduate_profiles row, so set_current_job() raises
-- GRADUATE_PROFILE_REQUIRED and the ch_insert policy on career_history rejects every write (0044).
-- The Android client also needs the row on the first professional-profile save.
--
-- The approved route is an RPC, not a table INSERT grant: public.graduate_profiles still has no
-- INSERT privilege for authenticated, so this function is the only way a caller can create the row.
--
-- Authorization: the caller must hold a VERIFIED identity in human_identities of type GRADUATE or
-- FACULTY. Company-only and admin-only accounts are rejected with a typed error code. The row is
-- always created for auth.uid(); the function takes no argument, so it can never name another account.

create or replace function public.ensure_my_graduate_profile()
returns public.graduate_profiles
language plpgsql security definer set search_path = ''
as $ensure_my_graduate_profile$
declare
  v_uid uuid := public._require_uid();
  g public.graduate_profiles;
begin
  if not exists (
    select 1 from public.human_identities h
     where h.profile_id = v_uid
       and h.identity_type in ('GRADUATE','FACULTY')
       and h.status = 'VERIFIED'
  ) then
    raise exception 'VERIFIED_GRADUATE_IDENTITY_REQUIRED' using errcode = 'PT403';
  end if;

  insert into public.graduate_profiles (profile_id)
  values (v_uid)
  on conflict (profile_id) do nothing;

  select * into g from public.graduate_profiles where profile_id = v_uid;
  return g;
end $ensure_my_graduate_profile$;

revoke all on function public.ensure_my_graduate_profile() from public, anon, authenticated;
grant execute on function public.ensure_my_graduate_profile() to authenticated;

comment on function public.ensure_my_graduate_profile() is
  'Creates the caller''s own graduate_profiles row when the caller holds a VERIFIED GRADUATE or FACULTY identity. Idempotent; returns the row. No INSERT grant is added on the table.';
