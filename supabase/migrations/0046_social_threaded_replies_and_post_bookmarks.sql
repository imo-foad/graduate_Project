-- 0046: one-level Social Feed replies and private human-owned post bookmarks.
-- Forward-only extension. Existing v1/v2 comment and feed signatures/return types remain unchanged.

-- ---------------------------------------------------------------------------------------------------
-- 1. One-level comment threads. The composite FK guarantees that a parent belongs to the same post;
--    ON DELETE CASCADE makes removal of a root comment deterministically remove its replies.
-- ---------------------------------------------------------------------------------------------------
alter table public.social_post_comments
  add column parent_comment_id uuid;

alter table public.social_post_comments
  add constraint social_post_comments_id_post_key unique (id, post_id),
  add constraint social_post_comments_not_own_parent
    check (parent_comment_id is null or parent_comment_id <> id),
  add constraint social_post_comments_parent_same_post_fk
    foreign key (parent_comment_id, post_id)
    references public.social_post_comments(id, post_id)
    on delete cascade;

create index social_post_comments_parent_replies_idx
  on public.social_post_comments(parent_comment_id, created_at asc, id asc)
  where parent_comment_id is not null;
create index social_post_comments_root_page_idx
  on public.social_post_comments(post_id, created_at asc, id asc)
  where parent_comment_id is null;

create or replace function private.enforce_social_comment_parent()
returns trigger
language plpgsql security definer set search_path = ''
as $enforce_social_comment_parent$
declare
  v_parent public.social_post_comments;
begin
  if new.parent_comment_id is null then
    return new;
  end if;
  if new.parent_comment_id = new.id then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  -- Same-post membership is also enforced by the composite foreign key. This locked read closes
  -- the parent-hide/delete race and prevents a reply from targeting another thread or another level.
  select c.* into v_parent
    from public.social_post_comments c
   where c.id = new.parent_comment_id
     and c.post_id = new.post_id
   for key share;

  if not found then
    raise exception 'SOCIAL_COMMENT_NOT_FOUND' using errcode = 'PT404';
  end if;
  if v_parent.parent_comment_id is not null then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  if v_parent.moderation_status <> 'VISIBLE'
     or private.social_post_is_readable(v_parent.post_id) is not true then
    raise exception 'SOCIAL_COMMENT_NOT_FOUND' using errcode = 'PT404';
  end if;
  if tg_op = 'UPDATE' and new.parent_comment_id is not null and exists (
    select 1 from public.social_post_comments child where child.parent_comment_id = new.id
  ) then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  return new;
end
$enforce_social_comment_parent$;
revoke all on function private.enforce_social_comment_parent() from public, anon, authenticated;

create trigger social_post_comments_parent_guard
  before insert or update of parent_comment_id, post_id
  on public.social_post_comments
  for each row execute function private.enforce_social_comment_parent();

comment on column public.social_post_comments.parent_comment_id is
  'Nullable top-level parent. One-level replies only; replies to replies are rejected. Deleting a parent cascades to its replies.';

-- ---------------------------------------------------------------------------------------------------
-- 2. Social Post Bookmarks. Ownership is the authenticated human profile, never a publishing actor.
--    No direct REST table access is granted; callers use the SECURITY DEFINER RPCs below.
-- ---------------------------------------------------------------------------------------------------
create table public.social_post_bookmarks (
  user_id uuid not null references public.profiles(id) on delete cascade,
  post_id uuid not null references public.social_posts(id) on delete cascade,
  created_at timestamptz not null default now(),
  constraint social_post_bookmarks_pkey primary key (user_id, post_id)
);

create index social_post_bookmarks_user_created_idx
  on public.social_post_bookmarks(user_id, created_at desc, post_id desc);
create index social_post_bookmarks_post_user_idx
  on public.social_post_bookmarks(post_id, user_id);

alter table public.social_post_bookmarks enable row level security;
revoke all on public.social_post_bookmarks from public, anon, authenticated;

comment on table public.social_post_bookmarks is
  'Private user-owned Social Feed bookmarks. user_id is derived from auth.uid(); organization actors cannot own bookmarks.';

-- ---------------------------------------------------------------------------------------------------
-- 3. Reply creation and thread reads. Existing v1/v2 RPCs are intentionally untouched.
-- ---------------------------------------------------------------------------------------------------
create or replace function public.reply_to_social_comment_v2(
  p_comment_id uuid,
  p_actor_id uuid,
  p_content text
)
returns jsonb
language plpgsql security definer set search_path = ''
as $reply_to_social_comment_v2$
declare
  v_uid uuid := public._require_uid();
  v_actor public.social_actors;
  v_parent public.social_post_comments;
  v_reply public.social_post_comments;
  v_content text := nullif(btrim(coalesce(p_content, '')), '');
  v_card record;
begin
  perform public._require_active_social_user(v_uid);
  v_actor := private.require_social_actor(v_uid, p_actor_id, 'PUBLISH');

  -- The post id is taken exclusively from the locked parent row. Missing, hidden, nested, or
  -- otherwise unreadable parents are deliberately reported as not found.
  select c.* into v_parent
    from public.social_post_comments c
    join public.profiles p on p.id = c.author_profile_id and p.account_status = 'ACTIVE'
    join private.social_actor_cards ac on ac.actor_id = c.actor_id
   where c.id = p_comment_id
     and c.parent_comment_id is null
     and c.moderation_status = 'VISIBLE'
     and ac.is_active
     and (ac.company_id is null or ac.organization_status = 'VERIFIED')
     and private.social_post_is_readable(c.post_id)
   for update of c;

  if not found then
    raise exception 'SOCIAL_COMMENT_NOT_FOUND' using errcode = 'PT404';
  end if;
  if v_content is null or length(v_content) > 2000 then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  -- The existing social_comments_rate_limit trigger applies SOCIAL_COMMENT_CREATE to replies too.
  insert into public.social_post_comments(
    post_id, author_id, author_profile_id, actor_id, parent_comment_id, content
  )
  values (
    v_parent.post_id,
    case when exists (select 1 from public.graduate_profiles g where g.profile_id = v_uid) then v_uid end,
    v_uid,
    v_actor.id,
    v_parent.id,
    v_content
  )
  returning * into v_reply;

  select ac.actor_type, ac.display_name, ac.avatar_url, ac.verified
    into v_card
    from private.social_actor_cards ac
   where ac.actor_id = v_reply.actor_id and ac.is_active;

  return jsonb_build_object(
    'comment_id', v_reply.id,
    'parent_comment_id', v_reply.parent_comment_id,
    'post_id', v_reply.post_id,
    'actor_id', v_reply.actor_id,
    'actor_type', v_card.actor_type,
    'actor_name', v_card.display_name,
    'actor_avatar_url', v_card.avatar_url,
    'actor_verified', v_card.verified,
    'content', v_reply.content,
    'created_at', v_reply.created_at,
    'updated_at', v_reply.updated_at
  );
end
$reply_to_social_comment_v2$;

create or replace function public.get_social_post_comments_v3(
  p_post_id uuid,
  p_before_created_at timestamptz default null,
  p_before_id uuid default null,
  p_limit integer default 20
)
returns table (
  id uuid,
  post_id uuid,
  parent_comment_id uuid,
  actor_id uuid,
  actor_type text,
  actor_name text,
  actor_avatar_url text,
  actor_verified boolean,
  content text,
  created_at timestamptz,
  updated_at timestamptz,
  replies_count bigint
)
language plpgsql stable security definer set search_path = ''
as $get_social_post_comments_v3$
declare
  v_uid uuid := public._require_uid();
begin
  perform public._require_active_social_user(v_uid);
  if p_limit is null or p_limit < 1 or p_limit > 50
     or ((p_before_created_at is null) is distinct from (p_before_id is null)) then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  if private.social_post_is_readable(p_post_id) is not true then
    raise exception 'SOCIAL_POST_NOT_FOUND' using errcode = 'PT404';
  end if;

  return query
  select c.id, c.post_id, c.parent_comment_id,
         c.actor_id, ac.actor_type, ac.display_name, ac.avatar_url, ac.verified,
         c.content, c.created_at, c.updated_at,
         (
           select count(*)::bigint
             from public.social_post_comments r
             join private.social_actor_cards rac on rac.actor_id = r.actor_id
             join public.profiles rp on rp.id = r.author_profile_id and rp.account_status = 'ACTIVE'
            where r.parent_comment_id = c.id
              and r.post_id = c.post_id
              and r.moderation_status = 'VISIBLE'
              and rac.is_active
              and (rac.company_id is null or rac.organization_status = 'VERIFIED')
         ) as replies_count
    from public.social_post_comments c
    join private.social_actor_cards ac on ac.actor_id = c.actor_id
    join public.profiles p on p.id = c.author_profile_id and p.account_status = 'ACTIVE'
   where c.post_id = p_post_id
     and c.parent_comment_id is null
     and c.moderation_status = 'VISIBLE'
     and ac.is_active
     and (ac.company_id is null or ac.organization_status = 'VERIFIED')
     and (p_before_created_at is null or (c.created_at, c.id) > (p_before_created_at, p_before_id))
   order by c.created_at asc, c.id asc
   limit p_limit;
end
$get_social_post_comments_v3$;

create or replace function public.get_social_comment_replies_v2(
  p_parent_comment_id uuid,
  p_before_created_at timestamptz default null,
  p_before_id uuid default null,
  p_limit integer default 20
)
returns table (
  id uuid,
  post_id uuid,
  parent_comment_id uuid,
  actor_id uuid,
  actor_type text,
  actor_name text,
  actor_avatar_url text,
  actor_verified boolean,
  content text,
  created_at timestamptz,
  updated_at timestamptz
)
language plpgsql stable security definer set search_path = ''
as $get_social_comment_replies_v2$
declare
  v_uid uuid := public._require_uid();
  v_parent public.social_post_comments;
begin
  perform public._require_active_social_user(v_uid);
  if p_parent_comment_id is null
     or p_limit is null or p_limit < 1 or p_limit > 50
     or ((p_before_created_at is null) is distinct from (p_before_id is null)) then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;

  select c.* into v_parent
    from public.social_post_comments c
    join private.social_actor_cards pac on pac.actor_id = c.actor_id
    join public.profiles pp on pp.id = c.author_profile_id and pp.account_status = 'ACTIVE'
   where c.id = p_parent_comment_id
     and c.parent_comment_id is null
     and c.moderation_status = 'VISIBLE'
     and pac.is_active
     and (pac.company_id is null or pac.organization_status = 'VERIFIED')
     and private.social_post_is_readable(c.post_id);

  if not found then
    raise exception 'SOCIAL_COMMENT_NOT_FOUND' using errcode = 'PT404';
  end if;

  return query
  select r.id, r.post_id, r.parent_comment_id,
         r.actor_id, ac.actor_type, ac.display_name, ac.avatar_url, ac.verified,
         r.content, r.created_at, r.updated_at
    from public.social_post_comments r
    join public.social_post_comments parent
      on parent.id = r.parent_comment_id
     and parent.post_id = r.post_id
     and parent.id = v_parent.id
     and parent.parent_comment_id is null
     and parent.moderation_status = 'VISIBLE'
    join private.social_actor_cards ac on ac.actor_id = r.actor_id
    join public.profiles p on p.id = r.author_profile_id and p.account_status = 'ACTIVE'
   where r.parent_comment_id = p_parent_comment_id
     and r.post_id = v_parent.post_id
     and r.moderation_status = 'VISIBLE'
     and ac.is_active
     and (ac.company_id is null or ac.organization_status = 'VERIFIED')
     and private.social_post_is_readable(r.post_id)
     and (p_before_created_at is null or (r.created_at, r.id) > (p_before_created_at, p_before_id))
   order by r.created_at asc, r.id asc
   limit p_limit;
end
$get_social_comment_replies_v2$;

-- ---------------------------------------------------------------------------------------------------
-- 4. Private, idempotent user bookmarks and backward-compatible feed v3.
-- ---------------------------------------------------------------------------------------------------
create or replace function public.bookmark_social_post_v2(p_post_id uuid)
returns jsonb
language plpgsql security definer set search_path = ''
as $bookmark_social_post_v2$
declare
  v_uid uuid := public._require_uid();
  v_post public.social_posts;
  v_created_at timestamptz;
begin
  perform public._require_active_social_user(v_uid);
  v_post := private.require_visible_social_post(p_post_id);
  insert into public.social_post_bookmarks(user_id, post_id)
  values (v_uid, v_post.id)
  on conflict (user_id, post_id) do nothing;

  select b.created_at into v_created_at
    from public.social_post_bookmarks b
   where b.user_id = v_uid and b.post_id = v_post.id;

  return jsonb_build_object(
    'saved', true,
    'post_id', v_post.id,
    'created_at', v_created_at,
    'removed', false
  );
end
$bookmark_social_post_v2$;

create or replace function public.unbookmark_social_post_v2(p_post_id uuid)
returns jsonb
language plpgsql security definer set search_path = ''
as $unbookmark_social_post_v2$
declare
  v_uid uuid := public._require_uid();
  v_deleted uuid;
begin
  perform public._require_active_social_user(v_uid);
  if p_post_id is null then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  delete from public.social_post_bookmarks b
   where b.user_id = v_uid and b.post_id = p_post_id
  returning b.post_id into v_deleted;

  return jsonb_build_object(
    'saved', false,
    'post_id', p_post_id,
    'created_at', null,
    'removed', v_deleted is not null
  );
end
$unbookmark_social_post_v2$;

create or replace function public.get_my_social_bookmarked_posts_v2(
  p_before_created_at timestamptz default null,
  p_before_id uuid default null,
  p_limit integer default 20
)
returns table (
  id uuid,
  actor_id uuid,
  actor_type text,
  actor_name text,
  actor_avatar_url text,
  actor_verified boolean,
  content text,
  created_at timestamptz,
  updated_at timestamptz,
  edited_at timestamptz,
  likes_count bigint,
  comments_count bigint,
  shares_count bigint,
  liked_by_me boolean,
  shared_by_me boolean,
  media jsonb,
  shared_post jsonb,
  bookmark_created_at timestamptz
)
language plpgsql stable security definer set search_path = ''
as $get_my_social_bookmarked_posts_v2$
declare
  v_uid uuid := public._require_uid();
  v_actor uuid;
begin
  perform public._require_active_social_user(v_uid);
  if p_limit is null or p_limit < 1 or p_limit > 50
     or ((p_before_created_at is null) is distinct from (p_before_id is null)) then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  select a.id into v_actor from public.social_actors a
   where a.actor_type = 'HUMAN' and a.profile_id = v_uid;

  return query
  select sp.id, sp.actor_id, ac.actor_type, ac.display_name, ac.avatar_url, ac.verified,
         sp.content, sp.created_at, sp.updated_at, sp.edited_at,
         (select count(*) from public.social_post_likes l where l.post_id = sp.id),
         (select count(*) from public.social_post_comments c
           where c.post_id = sp.id and c.moderation_status = 'VISIBLE'
             and (c.parent_comment_id is null or exists (
               select 1 from public.social_post_comments parent
                where parent.id = c.parent_comment_id and parent.post_id = c.post_id
                  and parent.parent_comment_id is null and parent.moderation_status = 'VISIBLE'
             ))),
         (select count(*) from public.social_posts s
           where s.shared_post_id = sp.id and s.moderation_status = 'VISIBLE'
             and private.social_post_is_readable(s.id)),
         exists (select 1 from public.social_post_likes mine
                  where mine.post_id = sp.id and mine.actor_id = v_actor),
         exists (select 1 from public.social_posts mine_share
                  where mine_share.shared_post_id = sp.id and mine_share.actor_id = v_actor
                    and mine_share.moderation_status = 'VISIBLE'),
         private.social_post_media_json(sp.id),
         case when sp.shared_post_id is null then null else (
           select jsonb_build_object(
             'id', o.id,
             'actor_id', o.actor_id,
             'actor_type', oac.actor_type,
             'actor_name', oac.display_name,
             'actor_avatar_url', oac.avatar_url,
             'actor_verified', oac.verified,
             'content', o.content,
             'created_at', o.created_at,
             'media', private.social_post_media_json(o.id)
           )
             from public.social_posts o
             join private.social_actor_cards oac on oac.actor_id = o.actor_id
            where o.id = sp.shared_post_id
              and o.moderation_status = 'VISIBLE'
              and private.social_post_is_readable(o.id)
         ) end,
         b.created_at
    from public.social_post_bookmarks b
    join public.social_posts sp on sp.id = b.post_id
    join private.social_actor_cards ac on ac.actor_id = sp.actor_id
    join public.profiles publisher on publisher.id = sp.author_profile_id and publisher.account_status = 'ACTIVE'
   where b.user_id = v_uid
     and sp.moderation_status = 'VISIBLE'
     and ac.is_active
     and (ac.company_id is null or ac.organization_status = 'VERIFIED')
     and private.social_post_is_readable(sp.id)
     and (sp.shared_post_id is null or private.social_post_is_readable(sp.shared_post_id))
     and (p_before_created_at is null or (b.created_at, b.post_id) < (p_before_created_at, p_before_id))
   order by b.created_at desc, b.post_id desc
   limit p_limit;
end
$get_my_social_bookmarked_posts_v2$;

create or replace function public.get_social_feed_v3(
  p_before_created_at timestamptz default null,
  p_before_id uuid default null,
  p_limit integer default 20
)
returns table (
  id uuid,
  actor_id uuid,
  actor_type text,
  actor_name text,
  actor_avatar_url text,
  actor_verified boolean,
  content text,
  created_at timestamptz,
  updated_at timestamptz,
  edited_at timestamptz,
  likes_count bigint,
  comments_count bigint,
  shares_count bigint,
  liked_by_me boolean,
  shared_by_me boolean,
  saved_by_me boolean,
  media jsonb,
  shared_post jsonb
)
language plpgsql stable security definer set search_path = ''
as $get_social_feed_v3$
declare v_uid uuid := public._require_uid(); v_actor uuid;
begin
  perform public._require_active_social_user(v_uid);
  if p_limit is null or p_limit < 1 or p_limit > 50
     or ((p_before_created_at is null) is distinct from (p_before_id is null)) then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  select a.id into v_actor from public.social_actors a
   where a.actor_type = 'HUMAN' and a.profile_id = v_uid;

  return query
  select sp.id, sp.actor_id, ac.actor_type, ac.display_name, ac.avatar_url, ac.verified,
         sp.content, sp.created_at, sp.updated_at, sp.edited_at,
         (select count(*) from public.social_post_likes l where l.post_id = sp.id),
         (select count(*) from public.social_post_comments c
           where c.post_id = sp.id and c.moderation_status = 'VISIBLE'
             and (c.parent_comment_id is null or exists (
               select 1 from public.social_post_comments parent
                where parent.id = c.parent_comment_id and parent.post_id = c.post_id
                  and parent.parent_comment_id is null and parent.moderation_status = 'VISIBLE'
             ))),
         (select count(*) from public.social_posts s
           where s.shared_post_id = sp.id and s.moderation_status = 'VISIBLE'
             and private.social_post_is_readable(s.id)),
         exists (select 1 from public.social_post_likes mine
                  where mine.post_id = sp.id and mine.actor_id = v_actor),
         exists (select 1 from public.social_posts mine_share
                  where mine_share.shared_post_id = sp.id and mine_share.actor_id = v_actor
                    and mine_share.moderation_status = 'VISIBLE'),
         exists (select 1 from public.social_post_bookmarks mine_bookmark
                  where mine_bookmark.user_id = v_uid and mine_bookmark.post_id = sp.id),
         private.social_post_media_json(sp.id),
         case when sp.shared_post_id is null then null else (
           select jsonb_build_object(
             'id', o.id,
             'actor_id', o.actor_id,
             'actor_type', oac.actor_type,
             'actor_name', oac.display_name,
             'actor_avatar_url', oac.avatar_url,
             'actor_verified', oac.verified,
             'content', o.content,
             'created_at', o.created_at,
             'media', private.social_post_media_json(o.id)
           )
             from public.social_posts o
             join private.social_actor_cards oac on oac.actor_id = o.actor_id
            where o.id = sp.shared_post_id and o.moderation_status = 'VISIBLE'
         ) end
    from public.social_posts sp
    join private.social_actor_cards ac on ac.actor_id = sp.actor_id
    join public.profiles publisher on publisher.id = sp.author_profile_id and publisher.account_status = 'ACTIVE'
   where sp.moderation_status = 'VISIBLE'
     and ac.is_active
     and (ac.company_id is null or ac.organization_status = 'VERIFIED')
     and private.social_post_is_readable(sp.id)
     and (sp.shared_post_id is null or private.social_post_is_readable(sp.shared_post_id))
     and (p_before_created_at is null
       or (sp.created_at, sp.id) < (p_before_created_at, p_before_id))
   order by sp.created_at desc, sp.id desc
   limit p_limit;
end $get_social_feed_v3$;

-- Existing v1/v2 comment clients retain their original top-level-only view. Returning a reply
-- in the old flat row shape would make older clients render it as a new root comment.
create or replace function public.get_social_post_comments_v2(
  p_post_id uuid,
  p_before_created_at timestamptz default null,
  p_before_id uuid default null,
  p_limit integer default 20
)
returns table (
  id uuid,
  post_id uuid,
  actor_id uuid,
  actor_type text,
  actor_name text,
  actor_avatar_url text,
  actor_verified boolean,
  content text,
  created_at timestamptz,
  updated_at timestamptz
)
language plpgsql stable security definer set search_path = ''
as $get_social_post_comments_v2$
declare v_uid uuid := public._require_uid();
begin
  perform public._require_active_social_user(v_uid);
  if p_limit is null or p_limit < 1 or p_limit > 50
     or ((p_before_created_at is null) is distinct from (p_before_id is null)) then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  if private.social_post_is_readable(p_post_id) is not true then
    raise exception 'SOCIAL_POST_NOT_FOUND' using errcode = 'PT404';
  end if;
  return query
  select c.id, c.post_id, c.actor_id, ac.actor_type, ac.display_name, ac.avatar_url, ac.verified,
         c.content, c.created_at, c.updated_at
    from public.social_post_comments c
    join private.social_actor_cards ac on ac.actor_id = c.actor_id
    join public.profiles p on p.id = c.author_profile_id and p.account_status = 'ACTIVE'
   where c.post_id = p_post_id
     and c.parent_comment_id is null
     and c.moderation_status = 'VISIBLE'
     and ac.is_active
     and (p_before_created_at is null or (c.created_at, c.id) > (p_before_created_at, p_before_id))
   order by c.created_at asc, c.id asc
   limit p_limit;
end $get_social_post_comments_v2$;

-- Keep the historical v2 feed counter aligned with its top-level-only comments endpoint.
create or replace function public.get_social_feed_v2(
  p_before_created_at timestamptz default null,
  p_before_id uuid default null,
  p_limit integer default 20
)
returns table (
  id uuid,
  actor_id uuid,
  actor_type text,
  actor_name text,
  actor_avatar_url text,
  actor_verified boolean,
  content text,
  created_at timestamptz,
  updated_at timestamptz,
  edited_at timestamptz,
  likes_count bigint,
  comments_count bigint,
  shares_count bigint,
  liked_by_me boolean,
  shared_by_me boolean,
  media jsonb,
  shared_post jsonb
)
language plpgsql stable security definer set search_path = ''
as $get_social_feed_v2$
declare v_uid uuid := public._require_uid(); v_actor uuid;
begin
  perform public._require_active_social_user(v_uid);
  if p_limit is null or p_limit < 1 or p_limit > 50
     or ((p_before_created_at is null) is distinct from (p_before_id is null)) then
    raise exception 'INVALID_INPUT' using errcode = 'PT422';
  end if;
  select a.id into v_actor from public.social_actors a
   where a.actor_type = 'HUMAN' and a.profile_id = v_uid;

  return query
  select sp.id, sp.actor_id, ac.actor_type, ac.display_name, ac.avatar_url, ac.verified,
         sp.content, sp.created_at, sp.updated_at, sp.edited_at,
         (select count(*) from public.social_post_likes l where l.post_id = sp.id),
         (select count(*) from public.social_post_comments c
           where c.post_id = sp.id and c.moderation_status = 'VISIBLE'
             and c.parent_comment_id is null),
         (select count(*) from public.social_posts s
           where s.shared_post_id = sp.id and s.moderation_status = 'VISIBLE'
             and private.social_post_is_readable(s.id)),
         exists (select 1 from public.social_post_likes mine
                  where mine.post_id = sp.id and mine.actor_id = v_actor),
         exists (select 1 from public.social_posts mine_share
                  where mine_share.shared_post_id = sp.id and mine_share.actor_id = v_actor
                    and mine_share.moderation_status = 'VISIBLE'),
         private.social_post_media_json(sp.id),
         case when sp.shared_post_id is null then null else (
           select jsonb_build_object(
             'id', o.id,
             'actor_id', o.actor_id,
             'actor_type', oac.actor_type,
             'actor_name', oac.display_name,
             'actor_avatar_url', oac.avatar_url,
             'actor_verified', oac.verified,
             'content', o.content,
             'created_at', o.created_at,
             'media', private.social_post_media_json(o.id)
           )
             from public.social_posts o
             join private.social_actor_cards oac on oac.actor_id = o.actor_id
            where o.id = sp.shared_post_id and o.moderation_status = 'VISIBLE'
         ) end
    from public.social_posts sp
    join private.social_actor_cards ac on ac.actor_id = sp.actor_id
    join public.profiles publisher on publisher.id = sp.author_profile_id and publisher.account_status = 'ACTIVE'
   where sp.moderation_status = 'VISIBLE'
     and ac.is_active
     and (ac.company_id is null or ac.organization_status = 'VERIFIED')
     and private.social_post_is_readable(sp.id)
     and (p_before_created_at is null
       or (sp.created_at, sp.id) < (p_before_created_at, p_before_id))
   order by sp.created_at desc, sp.id desc
   limit p_limit;
end $get_social_feed_v2$;

-- ---------------------------------------------------------------------------------------------------
-- 5. Explicit execute grants: only authenticated users may call client RPCs. Raw bookmark rows stay closed.
-- ---------------------------------------------------------------------------------------------------
revoke all on function public.reply_to_social_comment_v2(uuid, uuid, text) from public, anon, authenticated;
revoke all on function public.get_social_post_comments_v3(uuid, timestamptz, uuid, integer) from public, anon, authenticated;
revoke all on function public.get_social_comment_replies_v2(uuid, timestamptz, uuid, integer) from public, anon, authenticated;
revoke all on function public.bookmark_social_post_v2(uuid) from public, anon, authenticated;
revoke all on function public.unbookmark_social_post_v2(uuid) from public, anon, authenticated;
revoke all on function public.get_my_social_bookmarked_posts_v2(timestamptz, uuid, integer) from public, anon, authenticated;
revoke all on function public.get_social_feed_v3(timestamptz, uuid, integer) from public, anon, authenticated;

grant execute on function public.reply_to_social_comment_v2(uuid, uuid, text),
  public.get_social_post_comments_v3(uuid, timestamptz, uuid, integer),
  public.get_social_comment_replies_v2(uuid, timestamptz, uuid, integer),
  public.bookmark_social_post_v2(uuid),
  public.unbookmark_social_post_v2(uuid),
  public.get_my_social_bookmarked_posts_v2(timestamptz, uuid, integer),
  public.get_social_feed_v3(timestamptz, uuid, integer)
  to authenticated;

comment on function public.reply_to_social_comment_v2(uuid, uuid, text) is
  'Creates a one-level reply to a visible top-level comment. The post id is derived from the locked parent and the existing social comment rate limit applies.';
comment on function public.get_social_post_comments_v3(uuid, timestamptz, uuid, integer) is
  'Returns visible top-level comments with visible replies_count; chronological keyset pagination.';
comment on function public.get_social_comment_replies_v2(uuid, timestamptz, uuid, integer) is
  'Returns visible direct replies to one visible top-level comment; never returns nested replies.';
comment on function public.bookmark_social_post_v2(uuid) is
  'Idempotently bookmarks a currently readable Social Feed post for auth.uid().';
comment on function public.unbookmark_social_post_v2(uuid) is
  'Idempotently removes only the auth.uid() Social Feed bookmark, even when the post is no longer visible.';
comment on function public.get_my_social_bookmarked_posts_v2(timestamptz, uuid, integer) is
  'Lists the authenticated human account bookmarks with the existing Social Feed projection and private media visibility checks.';
comment on function public.get_social_feed_v3(timestamptz, uuid, integer) is
  'Backward-compatible v3 Social Feed projection; preserves v2 fields and adds saved_by_me.';
