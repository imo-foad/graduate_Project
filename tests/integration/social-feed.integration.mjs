// Social Feed v2 HTTP integration against the disposable LOCAL Supabase stack only.
//
// Exercises the real gateway: Auth (password grant), PostgREST RPCs, private Storage objects and the
// social-media-upload Edge Function. Synthetic accounts only; every fixture is created here and removed
// at the end. Non-local targets are refused before the first Auth/Storage/psql call.
import assert from "node:assert/strict";
import { execFile, execFileSync } from "node:child_process";
import { promisify } from "node:util";
const execFileAsync = promisify(execFile);
import { createHash, randomUUID } from "node:crypto";
import { assertLocalDbUrl } from "../../scripts/assert-local-db.mjs";

const base = (process.env.SUPABASE_URL ?? "").replace(/\/$/, "");
const anon = process.env.SUPABASE_ANON_KEY ?? "";
const service = process.env.SUPABASE_SERVICE_ROLE_KEY ?? "";
const password = process.env.DEMO_PASSWORD ?? "";
assert.ok(base && anon && service && password, "local Supabase social-feed environment is incomplete");
const api = new URL(base);
assert.ok(api.protocol === "http:" && ["127.0.0.1", "localhost", "[::1]"].includes(api.hostname) &&
  api.port === "54321", "refusing social-feed integration outside the disposable local Supabase API");

const DB_URL = process.env.DB_URL ?? "postgresql://postgres:postgres@127.0.0.1:54322/postgres";
assertLocalDbUrl(DB_URL); // throws for any non-local target

let passed = 0;
const pass = (name, condition = true, diagnostic) => {
  if (!condition && diagnostic !== undefined) console.error("DIAGNOSTIC " + name + ": " + JSON.stringify(diagnostic));
  assert.equal(Boolean(condition), true, name);
  passed++;
  console.log("PASS " + name);
};
function sql(statement) {
  return execFileSync("psql", ["-X", "-q", "-t", "-A", "-v", "ON_ERROR_STOP=1", DB_URL, "-c", statement], {
    encoding: "utf8",
  }).trim();
}
async function sqlAsync(statement) {
  await execFileAsync("psql", ["-X", "-q", "-t", "-A", "-v", "ON_ERROR_STOP=1", DB_URL, "-c", statement], {
    encoding: "utf8",
  });
}

const headers = (token, extra = {}) => ({
  apikey: anon,
  ...(token ? { Authorization: "Bearer " + token } : {}),
  ...extra,
});
async function readResponse(res) {
  const text = await res.text();
  let json = null;
  try { json = text ? JSON.parse(text) : null; } catch { /* binary or empty body */ }
  return { status: res.status, ok: res.ok, text, json };
}
async function request(path, init = {}) {
  const res = await fetch(base + path, { ...init, signal: init.signal ?? AbortSignal.timeout(60_000) });
  return readResponse(res);
}
async function rpc(token, fn, body) {
  return request("/rest/v1/rpc/" + fn, {
    method: "POST",
    headers: headers(token, { "Content-Type": "application/json" }),
    body: JSON.stringify(body ?? {}),
  });
}
const errorCode = (response) => response.json?.message ?? response.json?.error ?? response.text?.slice(0, 200) ?? "";

// --- synthetic identities -------------------------------------------------------------------------
const run = randomUUID().slice(0, 8);
const createdUsers = [];
const createdCompanies = [];
async function createUser(label) {
  const email = `social.${label}.${run}@alumni.test`;
  const fullName = `Synthetic ${label}`;
  const response = await request("/auth/v1/admin/users", {
    method: "POST",
    headers: headers(service, { "Content-Type": "application/json" }),
    body: JSON.stringify({
      email,
      password,
      email_confirm: true,
      user_metadata: { full_name: fullName, registration_flow: "EMAIL_IDENTITY_VERIFICATION" },
    }),
  });
  assert.equal(response.status, 200, "create synthetic auth user " + label + ": " + response.text.slice(0, 200));
  const id = response.json.id;
  createdUsers.push(id);

  // Auth's handle_new_user trigger owns profile creation. The integration must not insert the same
  // profile again, because that would bypass the current email-first registration contract and the
  // profiles_social_actor provisioning trigger.
  assert.equal(
    sql(`select count(*) from public.profiles where id = '${id}' and full_name = '${fullName}' and account_status = 'PENDING_VERIFICATION'`),
    "1",
    "Auth trigger must provision exactly one pending profile for " + label,
  );

  const identityType = label === "graduate" ? "GRADUATE" : label === "faculty" ? "FACULTY" : "STUDENT";
  const institutionRef = `SYNTH-SOCIAL-${identityType}-${id.slice(0, 8).toUpperCase()}`;
  const identityPayload = JSON.stringify([{
    identity_type: identityType,
    institution_ref: institutionRef,
    attributes: { fixture: "social-feed-v2", label },
  }]);
  const nationalIdDigest = createHash("sha256").update("social-feed-v2:" + id).digest("hex");
  const verification = sql(`select public.record_identity_verification(
    '${id}'::uuid,
    'LOCAL_SOCIAL_FEED_TEST',
    '${randomUUID()}',
    '${nationalIdDigest}',
    '0000',
    '${identityPayload}'::jsonb,
    'VERIFIED',
    null,
    '{}'::jsonb,
    'SYNTHETIC_SEED'
  )`);
  const verificationResult = JSON.parse(verification);
  assert.equal(verificationResult.status, "VERIFIED", "synthetic identity verification for " + label);
  assert.equal(verificationResult.verified_identities, 1, "one synthetic identity linked for " + label);

  return { id, email, label, identityType };
}
async function login(user) {
  const response = await request("/auth/v1/token?grant_type=password", {
    method: "POST",
    headers: headers(null, { "Content-Type": "application/json" }),
    body: JSON.stringify({ email: user.email, password }),
  });
  assert.equal(response.status, 200, "password grant " + user.email + ": " + response.text.slice(0, 200));
  const token = response.json.access_token;
  const finalized = await rpc(token, "finalize_registration");
  assert.equal(finalized.status, 200, "finalize email-first registration for " + user.label + ": " + finalized.text.slice(0, 200));
  assert.equal(finalized.json?.account_status, "ACTIVE", "verified synthetic identity activates " + user.label);

  const graduateCount = sql(`select count(*) from public.graduate_profiles where profile_id = '${user.id}'`);
  const expectedGraduateCount = user.identityType === "GRADUATE" ? "1" : "0";
  pass(user.label + " receives a graduate profile only for GRADUATE identity",
    graduateCount === expectedGraduateCount, { expected: expectedGraduateCount, actual: graduateCount });

  const humanActorCount = sql(`select count(*) from public.social_actors where actor_type = 'HUMAN' and profile_id = '${user.id}' and company_id is null and is_active`);
  pass(user.label + " receives one server-provisioned HUMAN social actor", humanActorCount === "1",
    { expected: "1", actual: humanActorCount });
  return { ...user, token };
}

const PNG = Buffer.from(
  "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8DwHwAFAAH/q842iQAAAABJRU5ErkJggg==",
  "base64",
);
const encodePath = (path) => path.split("/").map(encodeURIComponent).join("/");
const objectUrl = (path) => "/storage/v1/object/social-media/" + encodePath(path);
async function uploadImage(user, path) {
  return request(objectUrl(path), {
    method: "POST",
    headers: headers(user.token, { "Content-Type": "image/png", "x-upsert": "false" }),
    body: PNG,
  });
}
async function downloadImage(token, path) {
  const res = await fetch(base + objectUrl(path), { headers: headers(token), signal: AbortSignal.timeout(60_000) });
  const body = Buffer.from(await res.arrayBuffer());
  return { status: res.status, size: body.length };
}
async function uploadViaFunction(user, actorId, altText = "synthetic diagram", bytes = PNG, mime = "image/png") {
  const form = new FormData();
  form.set("file", new Blob([bytes], { type: mime }), "synthetic.png");
  form.set("actor_id", actorId);
  form.set("alt_text", altText);
  const res = await fetch(base + "/functions/v1/social-media-upload", {
    method: "POST",
    headers: headers(user.token),
    body: form,
    signal: AbortSignal.timeout(60_000),
  });
  return readResponse(res);
}
async function registerMedia(user, actorId, path, altText = "synthetic diagram") {
  return rpc(user.token, "register_social_media", {
    p_actor_id: actorId,
    p_storage_path: path,
    p_mime_type: "image/png",
    p_size_bytes: PNG.length,
    p_width: 1,
    p_height: 1,
    p_alt_text: altText,
  });
}
async function feed(token, limit = 50) {
  const response = await rpc(token, "get_social_feed_v2", { p_limit: limit });
  assert.equal(response.status, 200, "feed read: " + response.text.slice(0, 200));
  assert.ok(Array.isArray(response.json), "feed returns an array");
  return response.json;
}
const findPost = (items, id) => items.find((item) => item.id === id) ?? null;
async function personalActor(user) {
  const response = await rpc(user.token, "get_my_social_actors");
  assert.equal(response.status, 200, "get_my_social_actors: " + response.text.slice(0, 200));
  const personal = (response.json ?? []).find((actor) => actor.actor_type === "HUMAN");
  assert.ok(personal?.actor_id, "a personal HUMAN actor exists for " + user.label);
  return personal;
}
const orgActor = (actors) => (actors ?? []).find((actor) => actor.actor_type === "ORGANIZATION") ?? null;

async function main() {
  const student = await login(await createUser("student"));
  const graduate = await login(await createUser("graduate"));
  const faculty = await login(await createUser("faculty"));
  const outsider = await login(await createUser("outsider"));
  const owner = await login(await createUser("owner"));
  const recruiter = await login(await createUser("recruiter"));
  const viewer = await login(await createUser("viewer"));

  // Students and faculty exist without any graduate profile; the personal actor still works.
  const companyId = randomUUID();
  createdCompanies.push(companyId);
  sql(`insert into public.companies (id, name, verification_status, created_by) values ('${companyId}', 'Synthetic Social Co ${run}', 'VERIFIED', '${owner.id}')`);
  sql(`insert into public.company_memberships (company_id, user_id, role) values
        ('${companyId}', '${owner.id}', 'OWNER'),
        ('${companyId}', '${recruiter.id}', 'RECRUITER'),
        ('${companyId}', '${viewer.id}', 'VIEWER')`);

  // --- Scenario A: student personal publishing, text then image, then delete ----------------------
  pass("student has no graduate profile", sql(`select count(*) from public.graduate_profiles where profile_id = '${student.id}'`) === "0");
  const studentActor = await personalActor(student);
  pass("student personal actor can publish", studentActor.can_publish === true);

  const created = await rpc(student.token, "create_social_post_v2", {
    p_actor_id: studentActor.actor_id,
    p_content: "Synthetic student post " + run,
  });
  assert.equal(created.status, 200, "student text post: " + created.text.slice(0, 300));
  pass("student text post created", Boolean(created.json?.post_id));
  pass("created post reports HUMAN actor", created.json.actor_type === "HUMAN");
  pass("text post appears in the feed", findPost(await feed(student.token), created.json.post_id)?.content === "Synthetic student post " + run);

  const edited = await rpc(student.token, "update_social_post_v2", {
    p_post_id: created.json.post_id, p_content: "Synthetic student post edited " + run,
  });
  pass("student can edit own post", edited.status === 200 && edited.json.content === "Synthetic student post edited " + run);
  const impersonation = await rpc(student.token, "create_social_post_v2", {
    p_actor_id: (await personalActor(graduate)).actor_id,
    p_content: "impersonation",
  });
  pass("student cannot publish as another human actor",
    impersonation.status === 403 && errorCode(impersonation) === "SOCIAL_ACTOR_NOT_AUTHORIZED",
    { status: impersonation.status, code: errorCode(impersonation) });

  pass("anonymous image upload is rejected", (await request("/functions/v1/social-media-upload", { method: "POST", body: new FormData() })).status === 401);
  const uploaded = await uploadViaFunction(student, studentActor.actor_id);
  pass("student uploads a signature-validated image through the Edge Function",
    uploaded.status === 201 && Boolean(uploaded.json.media_id) && uploaded.json.status === "PENDING", uploaded.text);
  const studentPath = uploaded.json.storage_path;
  pass("uploaded object stays in the caller's namespace", studentPath.startsWith(student.id + "/"));
  const media = { json: { media_id: uploaded.json.media_id } };
  const imagePost = await rpc(student.token, "create_social_post_v2", {
    p_actor_id: studentActor.actor_id, p_content: "Synthetic student image post", p_media_ids: [media.json.media_id],
  });
  pass("image post created with one image", imagePost.status === 200 && imagePost.json.media.length === 1, imagePost.text);
  const imageFeedItem = findPost(await feed(graduate.token), imagePost.json.post_id);
  pass("feed exposes ordered media metadata", imageFeedItem?.media?.length === 1 && imageFeedItem.media[0].media_id === media.json.media_id);
  const delivery = await rpc(graduate.token, "authorize_social_media", { p_media_ids: [media.json.media_id] });
  pass("visible post media is authorized for an active reader", delivery.status === 200 && delivery.json.length === 1);
  pass("authorized reader downloads the image", (await downloadImage(graduate.token, studentPath)).status === 200);
  pass("a user cannot attach foreign media",
    (await rpc(outsider.token, "create_social_post_v2", { p_actor_id: (await personalActor(outsider)).actor_id, p_content: "steal", p_media_ids: [media.json.media_id] })).status >= 400);

  pass("student deletes own post", (await rpc(student.token, "delete_social_post", { p_post_id: imagePost.json.post_id })).status === 200);
  pass("deleted post leaves the feed", findPost(await feed(graduate.token), imagePost.json.post_id) === null);
  pass("deleted post image becomes unreadable", (await downloadImage(graduate.token, studentPath)).status >= 400);
  const mediaMetadataCount = sql(`select count(*) from public.social_post_media where storage_path = '${studentPath}'`).trim();
  pass("deleted post media metadata is removed with its post", mediaMetadataCount === "0", { count: mediaMetadataCount });
  // The cleanup ledger deliberately has no FK to social_post_media: it must survive the cascade.
  // Query by the immutable Storage path because the media metadata row has now been deleted.
  const queued = sql(`select status || '|' || reason || '|' || (media_id is not null)::text from private.social_media_cleanup_queue where storage_path = '${studentPath}'`).trim();
  pass("deleted post media remains in the durable Storage cleanup ledger",
    queued === "PENDING|POST_DELETED|true", { entry: queued });
  const claim = await rpc(service, "claim_social_media_cleanup", { p_limit: 10 });
  pass("service role claims cleanup work", claim.status === 200 && claim.json.length >= 1, claim.text);
  const claimed = claim.json.find((item) => item.storage_path === studentPath);
  if (claimed) {
    await request(objectUrl(studentPath), { method: "DELETE", headers: headers(service) });
    pass("cleanup completion is recorded after the object is removed",
      (await rpc(service, "complete_social_media_cleanup", { p_id: claimed.id })).status === 200);
  } else {
    pass("cleanup claim includes the deleted post image", false, claim.json);
  }
  pass("client cannot claim cleanup work", (await rpc(graduate.token, "claim_social_media_cleanup", { p_limit: 1 })).status >= 400);

  // --- Scenario B: graduate multi-image lifecycle, comments, likes and shares ----------------------
  const gradActor = await personalActor(graduate);
  const paths = [];
  const mediaIds = [];
  for (let index = 0; index < 2; index += 1) {
    const registered = await uploadViaFunction(graduate, gradActor.actor_id, "alt " + index);
    assert.equal(registered.status, 201, "graduate image upload: " + registered.text);
    assert.ok(registered.json.storage_path.startsWith(graduate.id + "/"));
    paths.push(registered.json.storage_path);
    mediaIds.push(registered.json.media_id);
  }
  const gradPost = await rpc(graduate.token, "create_social_post_v2", {
    p_actor_id: gradActor.actor_id, p_content: "Synthetic graduate multi-image post", p_media_ids: mediaIds,
  });
  pass("graduate creates a two-image post", gradPost.status === 200 && gradPost.json.media.length === 2, gradPost.text);
  const reordered = await rpc(graduate.token, "update_social_post_v2", {
    p_post_id: gradPost.json.post_id,
    p_media: [{ media_id: mediaIds[1], alt_text: "second" }, { media_id: mediaIds[0], alt_text: "first" }],
  });
  pass("images can be reordered", reordered.status === 200 && reordered.json.media[0].media_id === mediaIds[1]);
  const trimmed = await rpc(graduate.token, "update_social_post_v2", {
    p_post_id: gradPost.json.post_id, p_media: [{ media_id: mediaIds[1] }],
  });
  pass("an image can be removed from a post", trimmed.status === 200 && trimmed.json.media.length === 1);
  pass("student cannot edit another actor's post",
    (await rpc(student.token, "update_social_post_v2", { p_post_id: gradPost.json.post_id, p_content: "hijack" })).status === 404);

  const comment = await rpc(graduate.token, "add_social_comment_v2", {
    p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id, p_content: "Synthetic comment",
  });
  pass("graduate comments as their actor", comment.status === 200 && Boolean(comment.json.comment_id), comment.text);
  pass("comment edit is owner-only",
    (await rpc(outsider.token, "update_social_comment_v2", { p_comment_id: comment.json.comment_id, p_content: "x" })).status === 404);
  pass("graduate edits own comment",
    (await rpc(graduate.token, "update_social_comment_v2", { p_comment_id: comment.json.comment_id, p_content: "Synthetic comment edited" })).status === 200);
  const comments = await rpc(student.token, "get_social_post_comments_v2", { p_post_id: gradPost.json.post_id });
  pass("comments are readable with actor attribution", comments.status === 200 && comments.json[0]?.actor_type === "HUMAN");
  pass("graduate deletes own comment", (await rpc(graduate.token, "delete_social_comment", { p_comment_id: comment.json.comment_id })).status === 200);

  const like = await rpc(graduate.token, "like_social_post_v2", { p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id });
  pass("graduate likes the post", like.status === 200 && like.json === true, like.text);
  pass("duplicate like is rejected", (await rpc(graduate.token, "like_social_post_v2", { p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id })).status === 409);
  pass("unlike removes the like",
    (await rpc(graduate.token, "unlike_social_post_v2", { p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id })).status === 200);

  // --- Scenario F: share / repost lifecycle, duplicates and moderation cascading ------------------
  const share = await rpc(graduate.token, "share_social_post", { p_actor_id: gradActor.actor_id, p_post_id: gradPost.json.post_id });
  pass("graduate shares the post", share.status === 200 && share.json.shared_post_id === gradPost.json.post_id, share.text);
  const duplicateShare = await rpc(graduate.token, "share_social_post", { p_actor_id: gradActor.actor_id, p_post_id: gradPost.json.post_id });
  pass("duplicate share is rejected", duplicateShare.status === 409 && duplicateShare.json?.message === "ALREADY_SHARED", duplicateShare.text);
  const sharedFeed = findPost(await feed(student.token), share.json.share_post_id);
  pass("share projects the original author and content", sharedFeed?.shared_post?.id === gradPost.json.post_id &&
    sharedFeed.shared_post.actor_type === "HUMAN" && sharedFeed.shared_post.media.length === 1);
  pass("share count is projected on the original", findPost(await feed(student.token), gradPost.json.post_id)?.shares_count >= 1);
  const outsiderShare = await rpc(outsider.token, "share_social_post", {
    p_actor_id: (await personalActor(outsider)).actor_id, p_post_id: gradPost.json.post_id, p_commentary: "Synthetic commentary",
  });
  pass("share with commentary is supported", outsiderShare.status === 200);
  pass("a share cannot be removed by another user",
    (await rpc(graduate.token, "unshare_social_post", { p_share_post_id: outsiderShare.json.share_post_id })).status === 404);
  pass("owner removes their own share",
    (await rpc(graduate.token, "unshare_social_post", { p_share_post_id: share.json.share_post_id })).status === 200);
  pass("removed share leaves the feed", findPost(await feed(student.token), share.json.share_post_id) === null);

  // --- Scenario C: faculty publishing without a graduate profile ----------------------------------
  pass("faculty has no graduate profile", sql(`select count(*) from public.graduate_profiles where profile_id = '${faculty.id}'`) === "0");
  const facultyActor = await personalActor(faculty);
  const facultyPost = await rpc(faculty.token, "create_social_post_v2", { p_actor_id: facultyActor.actor_id, p_content: "Synthetic faculty post" });
  pass("faculty publishes as themselves", facultyPost.status === 200);
  const facultyFeed = findPost(await feed(student.token), facultyPost.json.post_id);
  pass("faculty post is readable by other active users", Boolean(facultyFeed));
  pass("faculty projection hides private profile fields",
    !("email" in (facultyFeed ?? {})) && !("phone" in (facultyFeed ?? {})) && !("author_profile_id" in (facultyFeed ?? {})));

  // --- Scenario D: company OWNER / RECRUITER / VIEWER and revocation ------------------------------
  const ownerActors = (await rpc(owner.token, "get_my_social_actors")).json;
  const companyActor = orgActor(ownerActors);
  pass("company OWNER sees the organization actor", companyActor?.can_publish === true && companyActor.organization_verified === true, ownerActors);
  const companyPost = await rpc(owner.token, "create_social_post_v2", { p_actor_id: companyActor.actor_id, p_content: "Synthetic company post" });
  pass("OWNER publishes as the company", companyPost.status === 200 && companyPost.json.actor_type === "ORGANIZATION", companyPost.text);
  pass("feed identifies the company publisher", findPost(await feed(student.token), companyPost.json.post_id)?.actor_verified === true);
  pass("RECRUITER publishes as the company",
    (await rpc(recruiter.token, "create_social_post_v2", { p_actor_id: companyActor.actor_id, p_content: "Synthetic recruiter post" })).status === 200);
  const viewerActors = (await rpc(viewer.token, "get_my_social_actors")).json;
  const viewerActor = (viewerActors ?? []).find((actor) => actor.actor_type === "HUMAN");
  pass("VIEWER sees the organization as read-only", orgActor(viewerActors)?.can_publish === false);
  const viewerPublish = await rpc(viewer.token, "create_social_post_v2", { p_actor_id: companyActor.actor_id, p_content: "Synthetic viewer post" });
  pass("VIEWER cannot publish as the company",
    viewerPublish.status === 403 && viewerPublish.json?.message === "SOCIAL_ACTOR_NOT_AUTHORIZED", viewerPublish.text);
  sql(`delete from public.company_memberships where company_id = '${companyId}' and user_id = '${recruiter.id}'`);
  pass("revoked RECRUITER can no longer publish for the company",
    (await rpc(recruiter.token, "create_social_post_v2", { p_actor_id: companyActor.actor_id, p_content: "Synthetic revoked post" })).status >= 403);
  sql(`update public.companies set verification_status = 'SUSPENDED' where id = '${companyId}'`);
  pass("suspended company cannot publish",
    (await rpc(owner.token, "create_social_post_v2", { p_actor_id: companyActor.actor_id, p_content: "Synthetic suspended post" })).status === 403);
  pass("suspended company content is hidden from the feed", findPost(await feed(student.token), companyPost.json.post_id) === null);
  sql(`update public.companies set verification_status = 'VERIFIED' where id = '${companyId}'`);
  pass("verified company content is restored", findPost(await feed(student.token), companyPost.json.post_id) !== null);

  // --- Scenario F2: threaded replies and human-owned post bookmarks -------------------------------
  const rootComment = await rpc(graduate.token, "add_social_comment_v2", {
    p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id, p_content: "Synthetic threaded root",
  });
  pass("top-level comment is created for threaded replies",
    rootComment.status === 200 && Boolean(rootComment.json.comment_id), rootComment.text);
  const rootCommentId = rootComment.json.comment_id;

  const firstReply = await rpc(student.token, "reply_to_social_comment_v2", {
    p_comment_id: rootCommentId, p_actor_id: studentActor.actor_id, p_content: "First synthetic reply",
  });
  const secondReply = await rpc(outsider.token, "reply_to_social_comment_v2", {
    p_comment_id: rootCommentId, p_actor_id: (await personalActor(outsider)).actor_id, p_content: "Second synthetic reply",
  });
  pass("a human can reply to a visible top-level comment",
    firstReply.status === 200 && firstReply.json?.parent_comment_id === rootCommentId &&
      firstReply.json?.post_id === gradPost.json.post_id, firstReply.text);
  pass("another human can reply to the same root comment",
    secondReply.status === 200 && secondReply.json?.parent_comment_id === rootCommentId, secondReply.text);
  pass("reply-to-reply is rejected",
    (await rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: firstReply.json.comment_id, p_actor_id: studentActor.actor_id, p_content: "No third level",
    })).status === 404);
  pass("missing parent comment is not disclosed",
    (await rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: randomUUID(), p_actor_id: studentActor.actor_id, p_content: "Missing parent",
    })).status === 404);
  pass("empty reply content is rejected",
    (await rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: rootCommentId, p_actor_id: studentActor.actor_id, p_content: "   ",
    })).status === 422);
  pass("reply content above 2000 characters is rejected",
    (await rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: rootCommentId, p_actor_id: studentActor.actor_id, p_content: "x".repeat(2001),
    })).status === 422);

  const rootPage = await rpc(student.token, "get_social_post_comments_v3", {
    p_post_id: gradPost.json.post_id, p_limit: 50,
  });
  const rootProjection = rootPage.json?.find((row) => row.id === rootCommentId);
  pass("comments v3 returns top-level comments only and counts replies",
    rootPage.status === 200 && rootPage.json.length === 1 && rootProjection?.replies_count === 2, rootPage.text);
  const repliesPage1 = await rpc(student.token, "get_social_comment_replies_v2", {
    p_parent_comment_id: rootCommentId, p_limit: 1,
  });
  pass("replies endpoint returns the first chronological page",
    repliesPage1.status === 200 && repliesPage1.json.length === 1 &&
      repliesPage1.json[0].parent_comment_id === rootCommentId, repliesPage1.text);
  const repliesPage2 = await rpc(student.token, "get_social_comment_replies_v2", {
    p_parent_comment_id: rootCommentId,
    p_before_created_at: repliesPage1.json[0].created_at,
    p_before_id: repliesPage1.json[0].id,
    p_limit: 1,
  });
  pass("reply keyset pagination returns the next reply without duplicates",
    repliesPage2.status === 200 && repliesPage2.json.length === 1 &&
      repliesPage2.json[0].id !== repliesPage1.json[0].id, repliesPage2.text);

  const companyReply = await rpc(owner.token, "reply_to_social_comment_v2", {
    p_comment_id: rootCommentId, p_actor_id: companyActor.actor_id, p_content: "Synthetic company reply",
  });
  pass("verified company OWNER can reply using its organization actor",
    companyReply.status === 200 && companyReply.json?.actor_type === "ORGANIZATION", companyReply.text);
  pass("company VIEWER cannot publish a reply",
    (await rpc(viewer.token, "reply_to_social_comment_v2", {
      p_comment_id: rootCommentId, p_actor_id: companyActor.actor_id, p_content: "Viewer reply",
    })).status === 403);
  sql(`update public.companies set verification_status = 'PENDING_REVIEW' where id = '${companyId}'`);
  pass("unverified company cannot publish a reply",
    (await rpc(owner.token, "reply_to_social_comment_v2", {
      p_comment_id: rootCommentId, p_actor_id: companyActor.actor_id, p_content: "Pending company reply",
    })).status === 403);
  sql(`update public.companies set verification_status = 'VERIFIED' where id = '${companyId}'`);
  sql(`update public.profiles set account_status = 'SUSPENDED' where id = '${student.id}'`);
  pass("inactive human account cannot reply",
    (await rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: rootCommentId, p_actor_id: studentActor.actor_id, p_content: "Inactive user reply",
    })).status === 403);
  sql(`update public.profiles set account_status = 'ACTIVE' where id = '${student.id}'`);

  pass("another user cannot edit a reply",
    (await rpc(outsider.token, "update_social_comment_v2", {
      p_comment_id: firstReply.json.comment_id, p_content: "Unauthorized edit",
    })).status === 404);
  pass("another user cannot delete a reply",
    (await rpc(outsider.token, "delete_social_comment", {
      p_comment_id: firstReply.json.comment_id,
    })).status === 404);
  pass("reply owner can edit their own reply",
    (await rpc(student.token, "update_social_comment_v2", {
      p_comment_id: firstReply.json.comment_id, p_content: "Edited synthetic reply",
    })).status === 200);

  sql(`update public.social_post_comments set moderation_status = 'HIDDEN' where id = '${rootCommentId}'`);
  pass("hidden parent blocks reply reads",
    (await rpc(student.token, "get_social_comment_replies_v2", {
      p_parent_comment_id: rootCommentId,
    })).status === 404);
  pass("hidden parent blocks new replies",
    (await rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: rootCommentId, p_actor_id: studentActor.actor_id, p_content: "Reply while hidden",
    })).status === 404);
  pass("legacy v2 comment reads do not expose replies while their parent is hidden",
    (await rpc(student.token, "get_social_post_comments_v2", {
      p_post_id: gradPost.json.post_id,
    })).json.length === 0);
  sql(`update public.social_post_comments set moderation_status = 'VISIBLE' where id = '${rootCommentId}'`);
  const removedParent = await rpc(graduate.token, "add_social_comment_v2", {
    p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id, p_content: "Synthetic removed parent",
  });
  sql(`update public.social_post_comments set moderation_status = 'REMOVED' where id = '${removedParent.json.comment_id}'`);
  pass("removed parent blocks reply reads",
    (await rpc(student.token, "get_social_comment_replies_v2", {
      p_parent_comment_id: removedParent.json.comment_id,
    })).status === 404);

  // Root deletion races the reply insert. Either the reply commits first and cascades, or it
  // observes the deleted parent; neither outcome may leave an orphaned row.
  const raceParent = await rpc(graduate.token, "add_social_comment_v2", {
    p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id, p_content: "Synthetic race parent",
  });
  const raceParentId = raceParent.json.comment_id;
  const [raceReply, raceDelete] = await Promise.all([
    rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: raceParentId, p_actor_id: studentActor.actor_id, p_content: "Concurrent reply",
    }),
    rpc(graduate.token, "delete_social_comment", { p_comment_id: raceParentId }),
  ]);
  pass("concurrent parent deletion and reply insertion return safe outcomes",
    [200, 404].includes(raceReply.status) && raceDelete.status === 200,
    { replyStatus: raceReply.status, deleteStatus: raceDelete.status });
  pass("concurrent parent deletion leaves no orphaned replies",
    sql(`select count(*) from public.social_post_comments where parent_comment_id = '${raceParentId}'`) === "0");

  const hideRaceParent = await rpc(graduate.token, "add_social_comment_v2", {
    p_post_id: gradPost.json.post_id, p_actor_id: gradActor.actor_id, p_content: "Synthetic concurrent hide parent",
  });
  const hideRaceId = hideRaceParent.json.comment_id;
  const [hideRaceReply, hideRaceUpdate] = await Promise.all([
    rpc(student.token, "reply_to_social_comment_v2", {
      p_comment_id: hideRaceId, p_actor_id: studentActor.actor_id, p_content: "Reply concurrent with hide",
    }),
    sqlAsync(`update public.social_post_comments set moderation_status = 'HIDDEN' where id = '${hideRaceId}'`),
  ]);
  pass("reply creation racing parent moderation returns a safe outcome",
    [200, 404].includes(hideRaceReply.status), { replyStatus: hideRaceReply.status, moderationUpdate: Boolean(hideRaceUpdate) });
  pass("a concurrently hidden parent never exposes its reply thread",
    (await rpc(student.token, "get_social_comment_replies_v2", {
      p_parent_comment_id: hideRaceId,
    })).status === 404);
  sql(`update public.social_post_comments set moderation_status = 'VISIBLE' where id = '${hideRaceId}'`);

  // Human accounts bookmark both human and organization posts; no organization actor is accepted.
  const bookmark = await rpc(student.token, "bookmark_social_post_v2", { p_post_id: gradPost.json.post_id });
  const duplicateBookmark = await rpc(student.token, "bookmark_social_post_v2", { p_post_id: gradPost.json.post_id });
  pass("a human can bookmark a visible personal post", bookmark.status === 200 && bookmark.json?.saved === true, bookmark.text);
  pass("repeated bookmark calls are idempotent",
    duplicateBookmark.status === 200 && duplicateBookmark.json?.saved === true, duplicateBookmark.text);
  pass("repeated bookmark calls persist exactly one row",
    sql(`select count(*) from public.social_post_bookmarks where user_id = '${student.id}' and post_id = '${gradPost.json.post_id}'`) === "1");
  const feedV3Saved = await rpc(student.token, "get_social_feed_v3", { p_limit: 50 });
  const feedV3Other = await rpc(graduate.token, "get_social_feed_v3", { p_limit: 50 });
  pass("feed v3 reports saved_by_me=true for the owner",
    feedV3Saved.status === 200 && findPost(feedV3Saved.json, gradPost.json.post_id)?.saved_by_me === true);
  pass("feed v3 reports saved_by_me=false for another user",
    feedV3Other.status === 200 && findPost(feedV3Other.json, gradPost.json.post_id)?.saved_by_me === false);
  const savedList = await rpc(student.token, "get_my_social_bookmarked_posts_v2", { p_limit: 50 });
  pass("saved-post list returns the caller bookmark and bookmark timestamp",
    savedList.status === 200 && savedList.json.some((row) =>
      row.id === gradPost.json.post_id && Boolean(row.bookmark_created_at)), savedList.text);
  const otherSavedList = await rpc(graduate.token, "get_my_social_bookmarked_posts_v2", { p_limit: 50 });
  pass("a user cannot read another user's bookmark list",
    otherSavedList.status === 200 && !otherSavedList.json.some((row) => row.id === gradPost.json.post_id));

  const independentBookmark = await rpc(graduate.token, "bookmark_social_post_v2", { p_post_id: gradPost.json.post_id });
  pass("another human can independently bookmark the same post",
    independentBookmark.status === 200 &&
      sql(`select count(*) from public.social_post_bookmarks where post_id = '${gradPost.json.post_id}'`) === "2");
  const wrongOwnerUnbookmark = await rpc(outsider.token, "unbookmark_social_post_v2", { p_post_id: gradPost.json.post_id });
  pass("unbookmark cannot delete another user's bookmark",
    wrongOwnerUnbookmark.status === 200 && wrongOwnerUnbookmark.json?.removed === false &&
      sql(`select count(*) from public.social_post_bookmarks where user_id = '${student.id}' and post_id = '${gradPost.json.post_id}'`) === "1");
  const unbookmark = await rpc(student.token, "unbookmark_social_post_v2", { p_post_id: gradPost.json.post_id });
  const repeatUnbookmark = await rpc(student.token, "unbookmark_social_post_v2", { p_post_id: gradPost.json.post_id });
  pass("unbookmark removes only the caller's row and is idempotent",
    unbookmark.status === 200 && unbookmark.json?.saved === false &&
      repeatUnbookmark.status === 200 && repeatUnbookmark.json?.removed === false);

  // Bookmark visibility follows moderation and organization verification without deleting the
  // saved reference; a restored post becomes visible again while its bookmark remains.
  await rpc(student.token, "bookmark_social_post_v2", { p_post_id: gradPost.json.post_id });
  sql(`update public.social_posts set moderation_status = 'HIDDEN' where id = '${gradPost.json.post_id}'`);
  const hiddenSaved = await rpc(student.token, "get_my_social_bookmarked_posts_v2", { p_limit: 50 });
  pass("hidden posts are omitted from saved-post retrieval",
    hiddenSaved.status === 200 && !hiddenSaved.json.some((row) => row.id === gradPost.json.post_id));
  pass("hidden posts cannot be newly bookmarked",
    (await rpc(student.token, "bookmark_social_post_v2", { p_post_id: gradPost.json.post_id })).status === 404);
  pass("a hidden post can still be unbookmarked",
    (await rpc(student.token, "unbookmark_social_post_v2", { p_post_id: gradPost.json.post_id })).status === 200);
  sql(`update public.social_posts set moderation_status = 'VISIBLE' where id = '${gradPost.json.post_id}'`);

  const companyBookmark = await rpc(student.token, "bookmark_social_post_v2", { p_post_id: companyPost.json.post_id });
  pass("a human can bookmark a verified company post",
    companyBookmark.status === 200 && companyBookmark.json?.saved === true);
  sql(`update public.companies set verification_status = 'SUSPENDED' where id = '${companyId}'`);
  const suspendedSaved = await rpc(student.token, "get_my_social_bookmarked_posts_v2", { p_limit: 50 });
  pass("suspended organization posts are absent from the saved list",
    suspendedSaved.status === 200 && !suspendedSaved.json.some((row) => row.id === companyPost.json.post_id));
  sql(`update public.companies set verification_status = 'VERIFIED' where id = '${companyId}'`);

  pass("unauthenticated bookmark requests are rejected",
    (await rpc(null, "bookmark_social_post_v2", { p_post_id: gradPost.json.post_id })).status === 401);
  pass("missing posts cannot be bookmarked",
    (await rpc(student.token, "bookmark_social_post_v2", { p_post_id: randomUUID() })).status === 404);
  pass("raw bookmark table reads are denied",
    (await request("/rest/v1/social_post_bookmarks?select=user_id,post_id", {
      headers: headers(student.token),
    })).status >= 400);
  pass("raw bookmark table writes are denied",
    (await request("/rest/v1/social_post_bookmarks", {
      method: "POST",
      headers: headers(student.token, { "Content-Type": "application/json" }),
      body: JSON.stringify({ user_id: student.id, post_id: gradPost.json.post_id }),
    })).status >= 400);

  // Real concurrent HTTP requests prove the unique key and idempotent RPC behavior under contention.
  const concurrentBookmarks = await Promise.all(Array.from({ length: 8 }, () =>
    rpc(student.token, "bookmark_social_post_v2", { p_post_id: created.json.post_id })));
  pass("simultaneous bookmark requests all complete successfully",
    concurrentBookmarks.every((response) => response.status === 200),
    concurrentBookmarks.map((response) => response.status));
  pass("simultaneous bookmark requests persist one row",
    sql(`select count(*) from public.social_post_bookmarks where user_id = '${student.id}' and post_id = '${created.json.post_id}'`) === "1");
  const concurrentUnbookmarks = await Promise.all(Array.from({ length: 8 }, () =>
    rpc(student.token, "unbookmark_social_post_v2", { p_post_id: created.json.post_id })));
  pass("simultaneous unbookmark requests all complete safely",
    concurrentUnbookmarks.every((response) => response.status === 200),
    concurrentUnbookmarks.map((response) => response.status));
  pass("simultaneous unbookmark requests leave no row",
    sql(`select count(*) from public.social_post_bookmarks where user_id = '${student.id}' and post_id = '${created.json.post_id}'`) === "0");

  const deletionBookmark = await rpc(outsider.token, "bookmark_social_post_v2", { p_post_id: created.json.post_id });
  pass("another user bookmarks a post before its author deletes it", deletionBookmark.status === 200);
  pass("post author can delete the post",
    (await rpc(student.token, "delete_social_post", { p_post_id: created.json.post_id })).status === 200);
  pass("permanent post deletion cascades its bookmark rows",
    sql(`select count(*) from public.social_post_bookmarks where post_id = '${created.json.post_id}'`) === "0");

  pass("existing v2 feed remains unchanged and callable",
    (await rpc(student.token, "get_social_feed_v2", { p_limit: 50 })).status === 200);
  pass("existing v2 comments RPC remains callable",
    (await rpc(student.token, "get_social_post_comments_v2", { p_post_id: gradPost.json.post_id })).status === 200);

  // --- Scenario G: impersonation, direct writes and Storage isolation ----------------------------
  pass("faculty cannot publish as a company without membership",
    (await rpc(faculty.token, "create_social_post_v2", { p_actor_id: companyActor.actor_id, p_content: "Synthetic fake" })).status >= 403);
  pass("client-supplied actor identifiers cannot be forged",
    (await rpc(student.token, "create_social_post_v2", { p_actor_id: randomUUID(), p_content: "Synthetic forged" })).status === 404);
  pass("direct PostgREST reads of raw social tables are denied",
    (await request("/rest/v1/social_posts?select=id", { headers: headers(student.token) })).status >= 400);
  pass("direct PostgREST writes of raw social tables are denied",
    (await request("/rest/v1/social_posts", {
      method: "POST",
      headers: headers(student.token, { "Content-Type": "application/json" }),
      body: JSON.stringify({ author_profile_id: student.id, content: "direct" }),
    })).status >= 400);
  pass("Storage rejects an upload into another user's namespace",
    (await uploadImage(student, `${graduate.id}/ci-${randomUUID()}.png`)).status >= 400);
  pass("Storage rejects an unowned object read",
    (await downloadImage(student.token, `${owner.id}/ci-${randomUUID()}.png`)).status >= 400);

  // --- Scenario H: reports, moderation and image retraction --------------------------------------
  const report = await rpc(student.token, "create_social_content_report", {
    p_target_type: "POST", p_target_id: gradPost.json.post_id, p_category: "HARASSMENT", p_details: "Synthetic report",
  });
  pass("active user reports a post", report.status === 200, report.text);
  pass("duplicate report is rejected",
    (await rpc(student.token, "create_social_content_report", {
      p_target_type: "POST", p_target_id: gradPost.json.post_id, p_category: "HARASSMENT",
    })).status === 409);
  pass("reports are not readable through the raw table",
    (await request("/rest/v1/social_content_reports?select=id", { headers: headers(student.token) })).status >= 400);
  pass("non-moderator cannot read the moderation queue",
    (await rpc(student.token, "get_social_moderation_queue", {})).status >= 400);
  sql(`insert into private.platform_admins (user_id) values ('${faculty.id}') on conflict do nothing`);
  const queue = await rpc(faculty.token, "get_social_moderation_queue", { p_status: "OPEN", p_limit: 50 });
  pass("moderator reads the open report queue", queue.status === 200 && queue.json.some((row) => row.report_id === report.json[0].report_id), queue.text);
  const hide = await rpc(faculty.token, "moderate_social_report", {
    p_report_id: report.json[0].report_id, p_action: "HIDE", p_reason: "Synthetic moderation reason",
  });
  pass("moderator hides the reported post",
    hide.status === 200 && hide.json[0]?.content_moderation_status === "HIDDEN", hide.text);
  pass("hidden post disappears from the feed", findPost(await feed(student.token), gradPost.json.post_id) === null);
  pass("shares of a hidden post disappear too", findPost(await feed(student.token), outsiderShare.json.share_post_id) === null);
  const hiddenPath = paths[1];
  pass("hidden post image is no longer downloadable", (await downloadImage(student.token, hiddenPath)).status >= 400);
  pass("author cannot bypass hiding by an edit",
    (await rpc(graduate.token, "update_social_post_v2", { p_post_id: gradPost.json.post_id, p_content: "bypass" })).status >= 400);
  const restore = await rpc(faculty.token, "restore_social_content", {
    p_target_type: "POST", p_target_id: gradPost.json.post_id, p_reason: "Synthetic restore reason",
  });
  pass("moderator restores the content", restore.status === 200);
  pass("restored post is readable again", findPost(await feed(student.token), gradPost.json.post_id) !== null);
  pass("restored image is downloadable again", (await downloadImage(student.token, hiddenPath)).status === 200);
  const audit = sql(`select count(*) from private.social_moderation_events where target_id = '${gradPost.json.post_id}'`);
  pass("moderation audit history is preserved", Number(audit) >= 2);

  // --- Scenario I: media validation and suspended accounts ---------------------------------------
  const invalidBytes = Buffer.from("<!doctype html><script>alert(1)</script>");
  const invalidUpload = await uploadViaFunction(student, studentActor.actor_id, "invalid", invalidBytes, "image/png");
  pass("HTML bytes labelled as PNG are rejected by the Edge Function",
    invalidUpload.status === 422 && invalidUpload.json?.error === "SOCIAL_MEDIA_INVALID", invalidUpload.text);
  const mismatchedUpload = await uploadViaFunction(student, studentActor.actor_id, "mismatch", PNG, "image/jpeg");
  pass("a declared MIME mismatch is rejected", mismatchedUpload.status === 422, mismatchedUpload.text);
  const emptyRegistration = await rpc(student.token, "register_social_media", {
    p_actor_id: studentActor.actor_id, p_storage_path: `${student.id}/ci-${randomUUID()}.png`,
    p_mime_type: "image/png", p_size_bytes: 0, p_width: 1, p_height: 1,
  });
  pass("metadata without a real uploaded object is rejected", emptyRegistration.status >= 400);
  const foreignRegistration = await registerMedia(student, studentActor.actor_id, `${graduate.id}/ci-${randomUUID()}.png`);
  pass("metadata cannot reference another user's namespace", foreignRegistration.status >= 400);
  sql(`update public.profiles set account_status = 'SUSPENDED' where id = '${viewer.id}'`);
  pass("suspended account cannot publish",
    (await rpc(viewer.token, "create_social_post_v2", { p_actor_id: viewerActor.actor_id, p_content: "Synthetic suspended" })).status === 403);
  pass("suspended account cannot like",
    (await rpc(viewer.token, "like_social_post_v2", { p_post_id: gradPost.json.post_id, p_actor_id: viewerActor.actor_id })).status === 403);
  sql(`update public.profiles set account_status = 'ACTIVE' where id = '${viewer.id}'`);

  console.log(`SOCIAL FEED HTTP INTEGRATION PASSED (${passed} assertions)`);
}

async function cleanup() {
  for (const id of createdCompanies) {
    try { sql(`delete from public.companies where id = '${id}'`); } catch { /* best effort */ }
  }
  for (const id of createdUsers) {
    try {
      // Moderation history is immutable and deliberately RESTRICTs deletion of its actor. A
      // reporter's fixture account is also retained when its report has an audit event, because
      // deleting that report would SET NULL report_id and mutate the immutable audit row.
      const hasImmutableModerationAudit = sql(`select exists (
        select 1 from private.social_moderation_events e
         where e.actor_user_id = '${id}'
            or e.report_id in (
              select r.id from private.social_content_reports r where r.reporter_id = '${id}'
            )
      )`);
      if (hasImmutableModerationAudit === "t") continue;
      sql(`delete from auth.users where id = '${id}'`);
    } catch { /* best effort inside the disposable local database */ }
  }
}

try {
  await main();
} finally {
  await cleanup();
}
