# CAJUMA backend

This repository now includes the initial PostgreSQL schema for a Supabase-backed CAJUMA service.

## What this establishes

- Supabase Auth owns email/password registration, password hashing, email confirmation and password reset.
- A profile is created automatically when a user registers.
- Roles are `user` and `admin`; new accounts always start as `user`.
- Conversations, memberships, messages and abuse reports have Row Level Security (RLS).
- Administrators can review reports and suspend accounts.
- Administrators do **not** receive blanket access to private message bodies. Any exceptional disclosure process must be separately justified, documented and legally reviewed.

## Setup (free Supabase project)

1. Create a project at https://supabase.com/dashboard.
2. Open **SQL Editor** in the project.
3. Run the complete file `backend/supabase/schema.sql`.
4. In **Authentication → URL Configuration**, configure the app's allowed redirect URLs when the Android deep-link flow is added.
5. In **Authentication → Providers → Email**, enable email/password and email confirmation.
6. Copy the Project URL and the publishable/anon key from **Project Settings → API**. These are the two client configuration values the Android app will need.
7. Register your own CAJUMA account after the Android Auth screen is integrated. Verify its email, then promote only that account to admin by running the final SQL statement in `schema.sql` with your exact email address.

## Critical security rules

- Never put the Supabase `service_role` secret in the Android app, GitHub repository, APK, or client-side code.
- Never store raw passwords. Supabase Auth handles password storage and verification.
- Do not make a public admin-registration form. Admin promotion is a manual owner-only operation.
- Keep RLS enabled. Do not use permissive public policies to make the app appear to work.
- Publish a GDPR-compliant privacy notice, retention/deletion process, contact channel and terms before accepting public users. Collect only necessary data and define a lawful basis and retention periods.
- This schema is a starting point, not a completed production security audit. Test RLS with separate normal-user and admin accounts before launch.

## Current app status

The existing Android APK is still the interactive prototype. Adding this schema does not by itself connect the app to the internet. The next implementation step is to integrate Supabase Auth, database access, realtime message updates, moderation screens and secure configuration into Android, then build and test on two physical devices.
