begin;
create extension if not exists pgtap with schema extensions;
select * from no_plan();

create schema tests;
grant usage on schema tests to anon, authenticated, service_role;
create table tests.ids (k text primary key, v uuid not null);
grant select on tests.ids to anon, authenticated, service_role;
create function tests.id(p_k text) returns uuid language sql stable as $f$
  select v from tests.ids where k = p_k
$f$;
create function tests.put(p_k text, p_v uuid) returns uuid
language plpgsql security definer set search_path = ''
as $f$
begin
  delete from tests.ids where k = p_k;
  insert into tests.ids values (p_k, p_v);
  return p_v;
end
$f$;
create function tests.put(p_k text, p_v text) returns uuid
language sql security definer set search_path = ''
as $f$ select tests.put(p_k, p_v::uuid) $f$;
create function tests.mk_user(p_key text) returns uuid language plpgsql as $f$
declare v uuid := gen_random_uuid();
begin
  insert into auth.users (id, aud, role, email, raw_user_meta_data)
  values (v, 'authenticated', 'authenticated', p_key || '@thread-bookmark.test',
          jsonb_build_object('full_name', p_key));
  insert into tests.ids values (p_key, v);
  return v;
end
$f$;
create function tests.login(p_key text) returns void language plpgsql as $f$
begin
  perform set_config('request.jwt.claims',
    jsonb_build_object('sub', tests.id(p_key), 'role', 'authenticated')::text, true);
  perform set_config('role', 'authenticated', true);
end
$f$;
create function tests.human_actor(p_key text) returns uuid
language sql stable security definer set search_path = ''
as $f$
  select id from public.social_actors
   where actor_type = 'HUMAN' and profile_id = tests.id(p_key)
$f$;
create function tests.company_actor(p_name text) returns uuid
language sql stable security definer set search_path = ''
as $f$
  select a.id from public.social_actors a
  join public.companies c on c.id = a.company_id
  where a.actor_type = 'ORGANIZATION' and c.name = p_name
$f$;
create function tests.comment_parent_id(p_id uuid) returns uuid
language sql stable security definer set search_path = ''
as $f$ select c.parent_comment_id from public.social_post_comments c where c.id = p_id $f$;
create function tests.comment_post_id(p_id uuid) returns uuid
language sql stable security definer set search_path = ''
as $f$ select c.post_id from public.social_post_comments c where c.id = p_id $f$;
create function tests.comment_created_at(p_id uuid) returns timestamptz
language sql stable security definer set search_path = ''
as $f$ select c.created_at from public.social_post_comments c where c.id = p_id $f$;
create function tests.comment_reply_count(p_parent_id uuid) returns integer
language sql stable security definer set search_path = ''
as $f$ select count(*)::integer from public.social_post_comments c where c.parent_comment_id = p_parent_id $f$;
create function tests.bookmark_count(p_user_id uuid, p_post_id uuid) returns integer
language sql stable security definer set search_path = ''
as $f$ select count(*)::integer from public.social_post_bookmarks b
       where (p_user_id is null or b.user_id = p_user_id) and b.post_id = p_post_id $f$;
create function tests.bookmark_owner(p_post_id uuid) returns uuid
language sql stable security definer set search_path = ''
as $f$ select b.user_id from public.social_post_bookmarks b where b.post_id = p_post_id limit 1 $f$;

-- Synthetic users and company memberships only.
do $$
declare v_company uuid;
begin
  perform tests.mk_user('student');
  perform tests.mk_user('graduate');
  perform tests.mk_user('other');
  perform tests.mk_user('owner');
  perform tests.mk_user('viewer');

  insert into public.companies(name, verification_status, created_by)
  values ('Thread Verified Co', 'VERIFIED', tests.id('owner'))
  returning id into v_company;
  insert into public.companies(name, verification_status, created_by)
  values ('Thread Pending Co', 'PENDING_REVIEW', tests.id('owner'));
  insert into public.company_memberships(company_id, user_id, role)
  values (v_company, tests.id('owner'), 'OWNER'),
         (v_company, tests.id('viewer'), 'VIEWER');
  insert into public.company_memberships(company_id, user_id, role)
  select c.id, tests.id('owner'), 'OWNER' from public.companies c
   where c.name = 'Thread Pending Co';
end $$;

-- Create two visible posts from a graduate owner.
select tests.login('graduate');
select tests.put('post', (public.create_social_post_v2(
  tests.human_actor('graduate'), 'Threaded replies and bookmark fixture', null, null))->>'post_id');
select tests.put('other_post', (public.create_social_post_v2(
  tests.human_actor('graduate'), 'Second post for cross-post guard', null, null))->>'post_id');

-- Surface area and RLS: bookmarks are private and RPC-only.
reset role;
select ok((select relrowsecurity from pg_class where oid = 'public.social_post_bookmarks'::regclass),
  'Social Post Bookmarks has RLS enabled');
select ok(not has_table_privilege('anon', 'public.social_post_bookmarks', 'SELECT'),
  'anon cannot read bookmark rows directly');
select ok(not has_table_privilege('authenticated', 'public.social_post_bookmarks', 'SELECT'),
  'authenticated cannot read bookmark rows directly');
select ok(not has_table_privilege('authenticated', 'public.social_post_bookmarks', 'INSERT'),
  'authenticated cannot insert bookmark rows directly');
select ok(not has_table_privilege('authenticated', 'public.social_post_bookmarks', 'DELETE'),
  'authenticated cannot delete bookmark rows directly');
select ok(has_function_privilege('authenticated',
  'public.reply_to_social_comment_v2(uuid,uuid,text)', 'EXECUTE'),
  'authenticated can execute the scoped reply RPC');
select ok(not has_function_privilege('anon',
  'public.reply_to_social_comment_v2(uuid,uuid,text)', 'EXECUTE'),
  'anon cannot execute the reply RPC');
select ok(has_function_privilege('authenticated',
  'public.get_social_post_comments_v3(uuid,timestamptz,uuid,integer)', 'EXECUTE'),
  'authenticated can execute root comments v3');
select ok(has_function_privilege('authenticated',
  'public.get_social_comment_replies_v2(uuid,timestamptz,uuid,integer)', 'EXECUTE'),
  'authenticated can execute replies v2');
select ok(has_function_privilege('authenticated',
  'public.bookmark_social_post_v2(uuid)', 'EXECUTE'),
  'authenticated can bookmark a post');
select ok(has_function_privilege('authenticated',
  'public.unbookmark_social_post_v2(uuid)', 'EXECUTE'),
  'authenticated can unbookmark a post');
select ok(has_function_privilege('authenticated',
  'public.get_my_social_bookmarked_posts_v2(timestamptz,uuid,integer)', 'EXECUTE'),
  'authenticated can list own bookmarks');
select ok(has_function_privilege('authenticated',
  'public.get_social_feed_v3(timestamptz,uuid,integer)', 'EXECUTE'),
  'authenticated can read feed v3');
select ok(not has_function_privilege('anon',
  'public.get_my_social_bookmarked_posts_v2(timestamptz,uuid,integer)', 'EXECUTE'),
  'anon cannot list bookmarks');

-- Replies: root comment, one-level replies, actor attribution, pagination and validation.
select tests.login('graduate');
select tests.put('root', (public.add_social_comment_v2(
  tests.id('post'), tests.human_actor('graduate'), 'Root comment'))->>'comment_id');
select tests.login('student');
select tests.put('reply1', (public.reply_to_social_comment_v2(
  tests.id('root'), tests.human_actor('student'), 'First reply'))->>'comment_id');
select tests.put('reply2', (public.reply_to_social_comment_v2(
  tests.id('root'), tests.human_actor('student'), 'Second reply'))->>'comment_id');
select is(tests.comment_parent_id(tests.id('reply1')),
  tests.id('root'), 'reply is linked to the selected top-level parent');
select is(tests.comment_post_id(tests.id('reply1')),
  tests.id('post'), 'reply derives and stores the parent post id');
select is((public.reply_to_social_comment_v2(
  tests.id('root'), tests.human_actor('student'), '  Trim this reply  '))->>'content',
  'Trim this reply', 'reply content is trimmed');
select is((public.reply_to_social_comment_v2(
  tests.id('root'), tests.human_actor('student'), 'x'))->>'content',
  'x', 'a one-character reply is the minimum accepted content');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('reply1'), tests.human_actor('student'), 'Nested reply')$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'a reply cannot target another reply');
select throws_ok($q$select public.reply_to_social_comment_v2(
  gen_random_uuid(), tests.human_actor('student'), 'Missing parent')$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'a missing parent is not disclosed');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('root'), tests.human_actor('student'), '   ')$q$,
  'PT422', 'INVALID_INPUT', 'empty reply content is rejected');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('root'), tests.human_actor('student'), repeat('x', 2001))$q$,
  'PT422', 'INVALID_INPUT', 'reply content is capped at 2000 characters');
select is((select count(*)::int from public.get_social_post_comments_v3(tests.id('post'), null, null, 50)), 1,
  'root-comments v3 excludes replies');
select is((select count(*)::int from public.get_social_post_comments_v2(tests.id('post'), null, null, 50)), 1,
  'the existing v2 read remains top-level-only for older clients');
select is((select replies_count from public.get_social_post_comments_v3(tests.id('post'), null, null, 50)
           where id = tests.id('root')), 4::bigint,
  'root comments report the visible reply count');
select is((select count(*)::int from public.get_social_comment_replies_v2(tests.id('root'), null, null, 50)), 4,
  'replies endpoint returns direct replies only');
select is((select actor_type from public.get_social_comment_replies_v2(tests.id('root'), null, null, 50)
           where id = tests.id('reply1')), 'HUMAN',
  'reply read preserves actor attribution');
select is((select count(*)::int from public.get_social_comment_replies_v2(
  tests.id('root'),
  (select created_at from public.get_social_comment_replies_v2(tests.id('root'), null, null, 1)),
  (select id from public.get_social_comment_replies_v2(tests.id('root'), null, null, 1)), 1)), 1,
  'reply pagination returns the next chronological page exactly once');
select is((select count(*)::int from public.get_social_post_comments_v3(tests.id('post'), null, null, 1)), 1,
  'root comment page size is honored');

-- Cross-post parent references are rejected by the trigger and composite FK.
reset role;
select throws_ok($q$insert into public.social_post_comments
  (post_id, author_profile_id, actor_id, parent_comment_id, content)
  values (tests.id('other_post'), tests.id('student'), tests.human_actor('student'), tests.id('root'), 'cross post')$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'a reply cannot reference a parent from another post');
select ok(exists (
  select 1 from pg_constraint
   where conrelid = 'public.social_post_comments'::regclass
     and conname = 'social_post_comments_parent_same_post_fk'
), 'a composite parent/post foreign key is installed');
select tests.put('self_id', gen_random_uuid());
select throws_ok($q$insert into public.social_post_comments
  (id, post_id, author_profile_id, actor_id, parent_comment_id, content)
  values (tests.id('self_id'), tests.id('post'), tests.id('student'),
          tests.human_actor('student'), tests.id('self_id'), 'self')$q$,
  'PT422', 'INVALID_INPUT', 'a comment cannot be its own parent');

-- The composite FK has deterministic cascading deletion for a parent and its replies.
select is(tests.comment_reply_count(tests.id('root')), 4,
  'root has four persisted direct replies');
select tests.login('other');
select throws_ok($q$select public.update_social_comment_v2(tests.id('reply1'), 'hijack')$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'another account cannot edit a reply');
select throws_ok($q$select public.delete_social_comment(tests.id('reply1'))$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'another account cannot delete a reply');
select tests.login('student');
select is((public.update_social_comment_v2(tests.id('reply1'), 'Edited reply'))->>'content',
  'Edited reply', 'reply owner can edit their own reply');
select tests.login('graduate');
select is(public.delete_social_comment(tests.id('root')), true,
  'root owner can delete the top-level comment');
reset role;
select is((select count(*)::int from public.social_post_comments
           where parent_comment_id = tests.id('root')), 0,
  'deleting a parent cascades all replies without orphans');
select ok(not exists (
  select 1 from public.social_post_comments c where c.id = tests.id('root')
), 'deleting a parent removes the root comment');

-- Organization OWNER can reply; VIEWER and suspended organization cannot.
select tests.login('graduate');
select tests.put('company_root', (public.add_social_comment_v2(
  tests.id('post'), tests.human_actor('graduate'), 'Company thread parent'))->>'comment_id');
select tests.login('owner');
select tests.put('company_reply', (public.reply_to_social_comment_v2(
  tests.id('company_root'), tests.company_actor('Thread Verified Co'), 'Company reply'))->>'comment_id');
select tests.login('viewer');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('company_root'), tests.company_actor('Thread Verified Co'), 'Viewer cannot reply')$q$,
  'PT403', 'SOCIAL_ACTOR_NOT_AUTHORIZED', 'VIEWER cannot reply as an organization');
-- A parent that already owns replies cannot be converted into another comment's reply.
select tests.login('graduate');
select tests.put('second_root', (public.add_social_comment_v2(
  tests.id('post'), tests.human_actor('graduate'), 'Second top-level parent'))->>'comment_id');
reset role;
select throws_ok($q$update public.social_post_comments
  set parent_comment_id = tests.id('second_root') where id = tests.id('company_root')$q$,
  'PT422', 'INVALID_INPUT', 'a parent with children cannot be converted into a reply');
reset role;
update public.companies set verification_status = 'SUSPENDED' where name = 'Thread Verified Co';
select tests.login('owner');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('company_root'), tests.company_actor('Thread Verified Co'), 'Suspended reply')$q$,
  'PT403', 'ORGANIZATION_SUSPENDED', 'suspended organization cannot reply');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('company_root'), tests.company_actor('Thread Pending Co'), 'Pending reply')$q$,
  'PT403', 'ORGANIZATION_NOT_VERIFIED', 'pending organization cannot reply');
reset role;
update public.companies set verification_status = 'VERIFIED' where name = 'Thread Verified Co';

-- A suspended human account cannot create a reply even with its own actor id.
reset role;
update public.profiles set account_status = 'SUSPENDED' where id = (select tests.id('student'));
select tests.login('student');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('company_root'), tests.human_actor('student'), 'Inactive user reply')$q$,
  'PT403', 'ACCOUNT_UNAVAILABLE', 'inactive accounts cannot reply');
reset role;
update public.profiles set account_status = 'ACTIVE' where id = (select tests.id('student'));

-- Hiding the parent blocks both creating and reading replies. Restoring it restores visibility.
update public.social_post_comments set moderation_status = 'HIDDEN' where id = (select tests.id('company_root'));
select tests.login('student');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('company_root'), tests.human_actor('student'), 'Reply to hidden parent')$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'hidden parents reject new replies');
select throws_ok($q$select * from public.get_social_comment_replies_v2(tests.id('company_root'), null, null, 20)$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'hidden parents do not expose replies');
select ok(not exists (
  select 1 from public.get_social_post_comments_v2(tests.id('post'), null, null, 20) c
   where c.id = tests.id('company_root')
), 'legacy v2 comment reads do not expose the hidden root');
reset role;
update public.social_post_comments set moderation_status = 'VISIBLE' where id = (select tests.id('company_root'));
update public.social_post_comments set moderation_status = 'REMOVED' where id = (select tests.id('company_root'));
select tests.login('student');
select throws_ok($q$select public.reply_to_social_comment_v2(
  tests.id('company_root'), tests.human_actor('student'), 'Reply to removed parent')$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'removed parents reject replies');
select throws_ok($q$select * from public.get_social_comment_replies_v2(
  tests.id('company_root'), null, null, 20)$q$,
  'PT404', 'SOCIAL_COMMENT_NOT_FOUND', 'removed parents do not expose their replies');
reset role;

-- Bookmark operations: JWT owner, idempotency, independent users, and saved_by_me projection.
select tests.login('student');
select is((public.bookmark_social_post_v2(tests.id('post')))->>'saved', 'true',
  'student can bookmark a visible human post');
select is((public.bookmark_social_post_v2(tests.id('post')))->>'saved', 'true',
  'repeated bookmark request is idempotent');
select is(tests.bookmark_count(tests.id('student'), tests.id('post')), 1,
  'repeated bookmark calls create exactly one row');
select is((select saved_by_me from public.get_social_feed_v3() where id = tests.id('post')), true,
  'feed v3 marks a saved post for its owner');
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(null, null, 20)
           where id = tests.id('post')), 1,
  'saved-post list returns the caller bookmark');

select tests.login('graduate');
select is((select saved_by_me from public.get_social_feed_v3() where id = tests.id('post')), false,
  'saved_by_me is false for another user');
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(null, null, 20)
           where id = tests.id('post')), 0,
  'another user cannot read the first user bookmark');
select is((public.bookmark_social_post_v2(tests.id('post')))->>'saved', 'true',
  'a second user can bookmark the same post independently');
select is(tests.bookmark_count(null, tests.id('post')), 2,
  'two users produce two independent bookmark rows');

select tests.login('student');
select is((public.unbookmark_social_post_v2(tests.id('post')))->>'saved', 'false',
  'a user can remove their own bookmark');
select is((public.unbookmark_social_post_v2(tests.id('post')))->>'removed', 'false',
  'repeated unbookmark is safe and idempotent');
select is(tests.bookmark_count(tests.id('graduate'), tests.id('post')), 1,
  'unbookmark never deletes another user row');

-- A bookmarked hidden post is suppressed and can be removed even while hidden.
select is((public.bookmark_social_post_v2(tests.id('post')))->>'saved', 'true',
  'bookmark can be re-created before moderation');
reset role;
update public.social_posts set moderation_status = 'HIDDEN' where id = (select tests.id('post'));
select tests.login('student');
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(null, null, 20)
           where id = tests.id('post')), 0,
  'hidden posts are excluded from saved-post retrieval');
select throws_ok($q$select public.bookmark_social_post_v2(tests.id('post'))$q$,
  'PT404', 'SOCIAL_POST_NOT_FOUND', 'hidden posts cannot be newly bookmarked');
select throws_ok($q$select public.unbookmark_social_post_v2(null)$q$,
  'PT422', 'INVALID_INPUT', 'unbookmark rejects a missing post id');
select is((public.unbookmark_social_post_v2(tests.id('post')))->>'saved', 'false',
  'a bookmark can be removed while the post is hidden');
reset role;
update public.social_posts set moderation_status = 'VISIBLE' where id = (select tests.id('post'));
select tests.login('graduate');
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(null, null, 20)
           where id = tests.id('post')), 1,
  'a retained bookmark reappears when its post is restored');

-- Organization posts can be bookmarked by a human account, never owned by an organization.
select tests.login('owner');
select tests.put('company_post', (public.create_social_post_v2(
  tests.company_actor('Thread Verified Co'), 'Company-authored post', null, null))->>'post_id');
select tests.login('student');
select is((public.bookmark_social_post_v2(tests.id('company_post')))->>'saved', 'true',
  'a human can bookmark a visible organization post');
select is(tests.bookmark_owner(tests.id('company_post')),
  tests.id('student'), 'bookmark ownership is the human JWT profile, not a company actor');
reset role;
update public.companies set verification_status = 'SUSPENDED' where name = 'Thread Verified Co';
select tests.login('student');
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(null, null, 50)
           where id = tests.id('company_post')), 0,
  'suspended organization posts are excluded from saved posts');
reset role;
update public.companies set verification_status = 'VERIFIED' where name = 'Thread Verified Co';

-- Pagination over two bookmarks is stable and descending by bookmark timestamp/post id.
select tests.login('student');
select tests.put('other_post_bookmark', (public.bookmark_social_post_v2(tests.id('other_post'))->>'post_id'));
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(null, null, 1)), 1,
  'saved posts honor page size');
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(
  (select bookmark_created_at from public.get_my_social_bookmarked_posts_v2(null, null, 1)),
  (select id from public.get_my_social_bookmarked_posts_v2(null, null, 1)), 1)), 1,
  'saved-post keyset cursor returns the next page exactly once');
reset role;
update public.social_posts set moderation_status = 'REMOVED' where id = (select tests.id('other_post'));
select tests.login('student');
select is((select count(*)::int from public.get_my_social_bookmarked_posts_v2(null, null, 20)
           where id = tests.id('other_post')), 0,
  'removed posts are excluded from saved-post retrieval');
select throws_ok($q$select public.bookmark_social_post_v2(tests.id('other_post'))$q$,
  'PT404', 'SOCIAL_POST_NOT_FOUND', 'removed posts cannot be newly bookmarked');
reset role;
update public.social_posts set moderation_status = 'VISIBLE' where id = (select tests.id('other_post'));

-- Inactive accounts cannot bookmark.
reset role;
update public.profiles set account_status = 'SUSPENDED' where id = (select tests.id('student'));
select tests.login('student');
select throws_ok($q$select public.bookmark_social_post_v2(tests.id('post'))$q$,
  'PT403', 'ACCOUNT_UNAVAILABLE', 'inactive accounts cannot bookmark');
reset role;
update public.profiles set account_status = 'ACTIVE' where id = (select tests.id('student'));

-- A permanently deleted post cascades its bookmarks.
select tests.login('graduate');
select tests.put('delete_post', (public.create_social_post_v2(
  tests.human_actor('graduate'), 'Post whose bookmark is cascaded', null, null))->>'post_id');
select tests.login('student');
select is((public.bookmark_social_post_v2(tests.id('delete_post')))->>'saved', 'true',
  'bookmark a post before deletion');
select tests.login('graduate');
select is(public.delete_social_post(tests.id('delete_post')), true, 'post owner deletes the post');
reset role;
select is(tests.bookmark_count(null, tests.id('delete_post')), 0,
  'deleting a post cascades its bookmark rows');

-- Legacy and v2 contracts remain callable and their return shape is not replaced.
select tests.login('student');
select ok(has_function_privilege('authenticated', 'public.get_social_feed_v2(timestamptz,uuid,integer)', 'EXECUTE'),
  'legacy feed v2 signature remains available');
select ok(has_function_privilege('authenticated', 'public.get_social_post_comments_v2(uuid,timestamptz,uuid,integer)', 'EXECUTE'),
  'v2 comments signature remains available');
select ok(has_function_privilege('authenticated', 'public.add_social_comment_v2(uuid,uuid,text)', 'EXECUTE'),
  'v2 add-comment signature remains available');
select is((select count(*)::int from public.get_social_post_comments_v2(tests.id('other_post'), null, null, 20)), 0,
  'existing v2 comment read remains callable');
select is((select count(*)::int from public.get_social_feed_v2(null, null, 50)
           where id = tests.id('other_post')), 1,
  'existing v2 feed remains callable');

select * from finish();
rollback;
