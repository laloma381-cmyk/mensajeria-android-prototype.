# PR #17 — hardening notes

- Owner profile promotion is idempotent and sets both `is_admin = true` and `role = 'admin'` for the exact owner email.
- `public.is_admin()` now accepts either the boolean admin flag or the admin role.
- Android Storage signing rejects blank and literal `null` paths before making a request.
- Private contact matching is sent in batches of 200 identifiers.
- Agenda import excludes short dial codes and operator codes beginning with `*` or `#`.
- Matched and pending-invitation contact lists are no longer truncated.
- Invitation sharing retains the Android chooser and adds a copy-to-clipboard action.
- Chat actions include reply, quoted preview, copy, forward, and deleting the current user's own message.
- `CajumaLoginScreen`, Gradle signing configuration, keystore, alias and permanent signing identity are intentionally untouched.
- Incoming-call implementation remains out of scope for this PR.
