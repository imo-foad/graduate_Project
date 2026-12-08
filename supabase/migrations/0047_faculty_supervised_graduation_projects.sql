-- 0047: supervisor-owned graduation projects for verified faculty identities.
-- The graduate portfolio table `projects` remains graduate-owned; it is not reused here.
create table public.graduation_projects (
  id uuid primary key default gen_random_uuid(),
  seed_key text unique check (seed_key is null or length(btrim(seed_key)) between 1 and 120),
  supervisor_profile_id uuid not null references public.profiles(id) on delete cascade,
  title text not null check (length(btrim(title)) between 1 and 200),
  term text not null check (length(btrim(term)) between 1 and 100),
  status text not null default 'in_progress'
    check (status in ('in_progress', 'completed')),
  progress_percent smallint not null default 0
    check (progress_percent between 0 and 100),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  check (status <> 'completed' or progress_percent = 100)
);
create index graduation_projects_supervisor_idx
  on public.graduation_projects (supervisor_profile_id, created_at desc, id desc);

create table public.graduation_project_students (
  project_id uuid not null references public.graduation_projects(id) on delete cascade,
  student_profile_id uuid not null references public.profiles(id) on delete cascade,
  -- A service-owned name snapshot avoids exposing another user's private profile row to supervisors.
  student_name text not null check (length(btrim(student_name)) between 1 and 200),
  created_at timestamptz not null default now(),
  primary key (project_id, student_profile_id)
);
create index graduation_project_students_student_idx
  on public.graduation_project_students (student_profile_id, project_id);

alter table public.graduation_projects enable row level security;
alter table public.graduation_project_students enable row level security;

revoke all on public.graduation_projects, public.graduation_project_students
  from public, anon, authenticated;
grant select on public.graduation_projects, public.graduation_project_students to authenticated;
-- The app can only approve completion; title, term, owner, progress and membership remain service-owned.
grant update (status, progress_percent) on public.graduation_projects to authenticated;
grant select, insert, update, delete on public.graduation_projects,
  public.graduation_project_students to service_role;

create policy graduation_projects_select_supervisor
  on public.graduation_projects for select to authenticated
  using (supervisor_profile_id = (select auth.uid()));

create policy graduation_projects_update_supervisor
  on public.graduation_projects for update to authenticated
  using (supervisor_profile_id = (select auth.uid()))
  with check (supervisor_profile_id = (select auth.uid()));

create policy graduation_project_students_select_supervisor
  on public.graduation_project_students for select to authenticated
  using (
    exists (
      select 1
        from public.graduation_projects gp
       where gp.id = graduation_project_students.project_id
         and gp.supervisor_profile_id = (select auth.uid())
    )
  );

-- Membership and supervisor roles are supplied by the trusted synthetic/institutional registry only.
create or replace function private.require_verified_graduation_project_identity()
returns trigger
language plpgsql
security definer
set search_path = ''
as $require_verified_graduation_project_identity$
begin
  if tg_table_name = 'graduation_projects' then
    if not exists (
      select 1 from public.human_identities h
       where h.profile_id = new.supervisor_profile_id
         and h.identity_type = 'FACULTY'
         and h.status = 'VERIFIED'
    ) then
      raise exception 'VERIFIED_FACULTY_SUPERVISOR_REQUIRED' using errcode = '23514';
    end if;
  elsif tg_table_name = 'graduation_project_students' then
    if not exists (
      select 1 from public.human_identities h
       where h.profile_id = new.student_profile_id
         and h.identity_type = 'STUDENT'
         and h.status = 'VERIFIED'
    ) then
      raise exception 'VERIFIED_STUDENT_MEMBER_REQUIRED' using errcode = '23514';
    end if;
  else
    raise exception 'UNSUPPORTED_GRADUATION_PROJECT_TABLE' using errcode = '23514';
  end if;
  return new;
end
$require_verified_graduation_project_identity$;
revoke all on function private.require_verified_graduation_project_identity()
  from public, anon, authenticated;

create trigger graduation_projects_verified_supervisor
  before insert or update on public.graduation_projects
  for each row execute function private.require_verified_graduation_project_identity();

create trigger graduation_project_students_verified_student
  before insert or update on public.graduation_project_students
  for each row execute function private.require_verified_graduation_project_identity();

create trigger graduation_projects_updated_at
  before update on public.graduation_projects
  for each row execute function public.set_updated_at();

comment on table public.graduation_projects is
  'Graduation projects assigned to verified faculty supervisors. Distinct from graduate-owned portfolio projects.';
comment on table public.graduation_project_students is
  'Student membership and service-owned display-name snapshots for supervisor-visible graduation projects.';
comment on column public.graduation_project_students.student_name is
  'Name snapshot supplied by the trusted registry; avoids granting supervisors access to private student profiles.';
