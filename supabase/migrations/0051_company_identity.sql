-- 0051: الشركة تظهر كهوية في list_my_identities.
-- هوية COMPANY مش متخزّنة في human_identities (قيدها STUDENT/GRADUATE/FACULTY بس)،
-- فبنجيبها من company_memberships مع الشركات الموثّقة.

create or replace function public.list_my_identities()
returns table (id uuid, identity_type text, institution_ref text, status text, verification_source text,
               verified_at timestamptz, attributes jsonb)
language sql stable security definer set search_path = '' as $list_my_identities$
  select s.id, s.identity_type, s.institution_ref, s.status, s.verification_source, s.verified_at, s.attributes
    from (
      select h.id, h.identity_type, h.institution_ref, h.status, h.verification_source,
             h.verified_at, h.attributes, h.created_at
        from public.human_identities h
       where h.profile_id = auth.uid()
      union all
      select c.id, 'COMPANY'::text, c.name, c.verification_status, 'COMPANY_REVIEW'::text,
             c.updated_at, jsonb_build_object('role', m.role, 'website', c.website), m.created_at
        from public.company_memberships m
        join public.companies c on c.id = m.company_id
       where m.user_id = auth.uid() and m.is_active
    ) s
   order by s.created_at;
$list_my_identities$;
revoke all on function public.list_my_identities() from public, anon;
grant execute on function public.list_my_identities() to authenticated;
