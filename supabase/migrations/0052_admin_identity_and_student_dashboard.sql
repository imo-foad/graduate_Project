-- 0052: هوية ADMIN في list_my_identities + أرقام لوحة الطالب.
-- additive بالكامل: بنعيد تعريف list_my_identities (زي 0051) ونضيف فرع ADMIN،
-- وبنضيف دالة جديدة للوحة الطالب. مفيش تغيير على human_identities ولا على
-- قيد identity_type (اللي بيقبل STUDENT/GRADUATE/FACULTY بس) — الأدمن زي
-- الشركة بالظبط: هوية مشتقّة، مش صف مخزّن.

create or replace function public.list_my_identities()
returns table (id uuid, identity_type text, institution_ref text, status text,
               verification_source text, verified_at timestamptz, attributes jsonb)
language sql stable security definer set search_path = ''
as $list_my_identities$
  select s.id, s.identity_type, s.institution_ref, s.status,
         s.verification_source, s.verified_at, s.attributes
    from (
      -- ١) الهويات المخزّنة: طالب/خريج/هيئة تدريس
      select h.id, h.identity_type, h.institution_ref, h.status,
             h.verification_source, h.verified_at, h.attributes, h.created_at
        from public.human_identities h
       where h.profile_id = auth.uid()

      union all

      -- ٢) الشركة (زي 0051 بالحرف): من العضوية النشطة
      select c.id, 'COMPANY'::text, c.name, c.verification_status,
             'COMPANY_REVIEW'::text, c.updated_at,
             jsonb_build_object('role', m.role, 'website', c.website), m.created_at
        from public.company_memberships m
        join public.companies c on c.id = m.company_id
       where m.user_id = auth.uid() and m.is_active

      union all

      -- ٣) الجديد: الأدمن — من private.platform_admins
      select a.user_id, 'ADMIN'::text, 'PLATFORM'::text, 'VERIFIED'::text,
             'PLATFORM_ADMIN'::text, a.created_at,
             jsonb_build_object('role', 'ADMIN'), a.created_at
        from private.platform_admins a
       where a.user_id = auth.uid() and a.is_active
    ) s
   order by s.created_at;
$list_my_identities$;

revoke all on function public.list_my_identities() from public, anon;
grant execute on function public.list_my_identities() to authenticated;


-- لوحة الطالب (f29): أرقام حقيقية بدل الـFake.
-- ترد jsonb بنفس أسماء حقول StudentDashboardDto في الأندرويد:
-- display_name / department / initial / new_opportunities /
-- training_registrations / career_tools_locked.
create or replace function public.get_my_student_dashboard()
returns jsonb
language plpgsql stable security definer set search_path = ''
as $get_my_student_dashboard$
declare
  v_uid      uuid := public._require_uid();
  v_name     text;
  v_dept     text;
  v_student  boolean;
  v_graduate boolean;
  v_new      integer;
  v_regs     integer;
begin
  select p.full_name into v_name
    from public.profiles p
   where p.id = v_uid;
  if v_name is null then
    raise exception 'PROFILE_NOT_FOUND' using errcode = 'PT404';
  end if;

  -- القسم: من سجل الطالب الأكاديمي، وإلا من ملف الخريج.
  select s.department into v_dept
    from public.student_academic_records s
   where s.profile_id = v_uid;
  if v_dept is null then
    select g.department into v_dept
      from public.graduate_profiles g
     where g.profile_id = v_uid;
  end if;

  select exists (
    select 1 from public.human_identities h
     where h.profile_id = v_uid and h.identity_type = 'STUDENT' and h.status = 'VERIFIED'
  ) into v_student;

  select exists (
    select 1 from public.human_identities h
     where h.profile_id = v_uid and h.identity_type = 'GRADUATE' and h.status = 'VERIFIED'
  ) into v_graduate;

  -- الشاشة دي لهوية الطالب بس؛ السيرفر هو اللي بيحكم مش الواجهة.
  if not v_student then
    raise exception 'STUDENT_IDENTITY_REQUIRED' using errcode = 'PT403';
  end if;

  -- "فرص جديدة" = الفرص المفتوحة في الكتالوج دلوقتي (مش عدّاد شخصي).
  select count(*) into v_new
    from public.opportunities o
   where o.status = 'ACTIVE'
     and (o.deadline is null or o.deadline > now());

  -- "تسجيلاتي في برامج" = تسجيلات فعالة (مش ملغية).
  select count(*) into v_regs
    from public.event_registrations r
   where r.graduate_id = v_uid
     and r.status in ('REGISTERED','WAITLISTED');

  return jsonb_build_object(
    'display_name', v_name,
    'department', coalesce(v_dept, ''),
    'initial', upper(left(btrim(v_name), 1)),
    'new_opportunities', v_new,
    'training_registrations', v_regs,
    -- سياسة المنصة: أدوات الملف المهني مش متاحة لهوية الطالب.
    -- بتتفتح لو الحساب كمان عنده هوية خريج موثّقة.
    'career_tools_locked', (v_student and not v_graduate)
  );
end $get_my_student_dashboard$;

revoke all on function public.get_my_student_dashboard() from public, anon;
grant execute on function public.get_my_student_dashboard() to authenticated;

comment on function public.get_my_student_dashboard() is
  'Student dashboard numbers for the signed-in student identity (frame f29).';

-- نهاية 0052


