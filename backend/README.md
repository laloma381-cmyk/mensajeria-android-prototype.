# CAJUMA · Supabase backend

This branch adds the first real cloud-backed CAJUMA flow: email/password registration and login, user lookup by username, direct conversations, message sending and message history.

## 1. Configure Supabase

Project URL: `https://cxdfejzmeqrjhzupdhdb.supabase.co`

1. Open the Supabase dashboard for project `cxdfejzmeqrjhzupdhdb`.
2. Open **SQL Editor**.
3. Open [backend/supabase/schema.sql](./supabase/schema.sql) from this repository and run the entire file.
4. In **Authentication → Providers → Email**, enable email/password. Keep email confirmation enabled for public registration.
5. In **Project Settings → API**, copy the publishable key (or legacy anon public key). Never use the `service_role` key in Android.

## 2. Configure the Android build

In GitHub, open **Settings → Secrets and variables → Actions → New repository secret** and add:

- `CAJUMA_SUPABASE_URL` = `https://cxdfejzmeqrjhzupdhdb.supabase.co`
- `CAJUMA_SUPABASE_ANON_KEY` = the publishable/anon public key copied from Supabase

The Android workflow reads these secrets into BuildConfig. The public anon/publishable key is protected by database RLS; it is not an admin credential. Do not add the service_role secret.

## 3. Current implementation scope

- Email/password sign-up and sign-in through Supabase Auth.
- Profile row automatically created on registration.
- Username lookup for starting a direct chat.
- Direct conversation creation and membership.
- Cloud message send and message history.
- The open conversation refreshes messages every four seconds.

This is an initial working messaging slice, not yet the full product. Group management, media/file uploads, push notifications, calls/video, AI, full profile editing, admin dashboard and production end-to-end encryption are not implemented in this branch.

## 4. Security notes

- Row Level Security is enabled for all public tables in the schema.
- A user can read messages only in conversations they belong to.
- Users cannot grant themselves admin privileges.
- Admin promotion is a manual owner-only SQL operation after the owner has registered and verified their email.
- The Android app must only contain the public publishable/anon key. Never put the Supabase service_role secret in the APK or repository.
- Test with two separate email accounts and devices before inviting other users. Review RLS policies and privacy/legal requirements before public release.
