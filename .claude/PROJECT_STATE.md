# Project State

This file is the single source of truth for "what's currently in flight." It is
**current-state-only**: overwrite sections as work moves forward, don't append a
running log (that's what `git log` is for). It is committed so it survives editor
switches, machine switches and fresh sessions.

If you're a session picking up this project cold, read this file and `docs/PLAN.md`
before asking the user to re-explain context. If something here conflicts with what
you observe directly (git log, running containers, deployed schema), trust what you
observe and correct this file.

## Phase 0, Foundation: complete (commit `ce04d09`)

Three empty projects building in CI, 22 skills, AGENTS.md, ADRs 0001–0004.

## Phase 1, Backend core: complete (deployed 2026-10-25, image `dd82506`)

Live at `http://187.127.77.125:8099` (health UP, admin login verified). Deploys run automatically after green CI on `main` (`DEPLOY_ENABLED=true`, GitHub Actions deploy key in `VPS_SSH_KEY`, authorized for root on the VPS). Contract: `docs/API.md`; setup and rollback: `docs/runbooks/vps-first-deploy.md`.

* Flyway V1: `admin_user`, `sermon_note` (visitor tables come in phase 5).
* Admin auth (own JWT key/audience, `token_version`), seeder; note CRUD, validated JSONB content, publish/schedule/unpublish, cover upload (stored in PostgreSQL since 2026-12-01); public reads filter `publish_at <= now`; login rate limit; request ids.
* VPS `.env` at `/opt/lighthouse-fellowship/.env` (root-only), secrets generated on the server. Admin: `ntihindukaalpha@yahoo.com`, password = `ADMIN_SEED_PASSWORD` there.

Follow-ups for the user: change the seed admin password; save the VPS `.env` in a password manager; rotate the Docker Hub token (it was pasted in chat) and update `DOCKER_PASSWORD`.

## Phase 2, Dashboard: done

Live at `http://187.127.77.125:8100`: login, notes calendar, editor with blanks, publish/schedule, paper-faithful preview (matched to `docs/brand/sample-notes/`). "Seeing Jesus in David" is entered as a draft. The other two sample notes can be entered whenever answers are known.

## Phase 3, Mobile reader: 3a and 3b done

3a: Home, Archive, Reader with measured pagination, offline cache. 3b: book-like page turn (`PageTurner.tsx`, eased 3D rotation around the left edge with shadow, follows the finger, Reduce Motion respected) and an installable Android APK via EAS (`eas.json` preview profile, `app.config.js` allows HTTP only outside production; project `@alphantihinduka/lighthouse-fellowship`, remote signing key). How to build and install: `docs/runbooks/android-test-build.md`.

Still open from phase 3: confirm the scripture split and drag-and-drop on a real phone; the dashboard preview should use the same `paginate.ts`; automatic fallback to a simple slide on slow phones (not built: only Reduce Motion switches the animation off).

## Phase 4, Word game: done (merged)

Play mode (default for notes with blanks; Read via the top-bar toggle): per-page tray with only that page's answers, shuffled with a fixed seed; drag a chip onto a blank or tap chip then blank; tap a filled blank to send the word back; "x of N blanks filled"; Finish on the last page scores the whole note; results sheet (score, celebration ≥80%, missed answers, Review / Show all answers / Try again); review marks blanks green ✓ / red ✗. Repeated answers are interchangeable. Placements are saved per note + contentVersion; finished attempts are stored with a `clientAttemptId` and `synced: false` for phase 5. Archive shows the best score.

Verified on web (390×844, puppeteer) against a local backend: tap flow, drag-and-drop, finish, results, review marking. Not yet on a phone: drag hit-testing uses `measureInWindow` vs Gesture Handler `absoluteX/Y`; confirm a drop lands on Android and iPhone (tap always works).

Live data: "Seeing Jesus in David" (Sept 20) and "Killing Giants" (Sept 13, full text and answers from the photos) are drafts in the live dashboard.

## Phase 6a, Play Store internal testing: in progress (branch `phase-6a-play-store-internal`)

Going to the Play Store first (personal Google Play account); Apple later. Done in the repo: app icon, adaptive icon and splash (a drawn vector lighthouse, `docs/brand/lighthouse-icon.svg`, placeholder until a high-res logo exists), `store-test` EAS profile (AAB, internal track, still HTTP to the VPS IP), privacy policy `docs/privacy-policy.md` (no data collected; contact info@lighthousefellowshipnapoli.org), listing text and graphics `docs/store/play/`, runbook `docs/runbooks/play-store-internal-testing.md`.

Next: the user creates the app in Play Console, fills App content, uploads the first AAB by hand, adds testers. Then: Google service account for `eas submit`; start the 12-tester / 14-day closed test early (personal-account rule). Public release still needs the domain + HTTPS (`production` profile).

## Import from paper: built (branch `note-import-from-paper`)

New note → "Import from paper": photos or a PDF of a filled-in sheet go to `POST /api/admin/notes/import`; `ClaudePaperNoteReader` (anthropic-java, `claude-opus-5-5`, effort high, structured output `PaperNote`) reads it; `NoteImportServiceImpl` gives fresh ids, turns >3-word answers into text, marks unreadable blanks "?", and runs `NoteContentValidator`. Nothing is saved; the editor opens the draft with warnings. The dashboard shrinks photos in the browser (EXIF rotation applied, ≤2400 px JPEG). Needs `ANTHROPIC_API_KEY` in the VPS `.env` (503 without it). Not yet tried against the real API: first real run is with the user's key on the Killing Giants photos.

## Tester sign-up and website: built, hosting pending (branch `tester-signup`)

Public form `site/test.html` → `POST /api/testers` (public, 10/hour per IP, honeypot; AGENTS.md allowlist updated with the user's OK) → table `tester_signup` (V2: name optional, email, platform ANDROID/IOS, consent_at, invited_at). Dashboard **Testers** page: filter by device, copy new emails for Play Console / TestFlight, tick Invited, delete. Website `site/` (home, privacy, support, tester form) is static HTML. Hosting: `https://lighthousenapolifellowship.com` (the user's own domain, chosen 2026-12-01; contact email stays info@lighthousefellowshipnapoli.org). DNS is at Hostinger (parked: A `@` and `www` must point to the VPS IP, asked of the user). DNS done (A @ → VPS). The VPS host Nginx (Ubuntu, certbot) already owns 80/443, so the site is one more server block there (`deploy/nginx/lighthousenapolifellowship.com.conf`, root `/opt/lighthouse-fellowship/site` copied by each deploy, `/api/` → 127.0.0.1:8099); one-time setup by the user: `docs/runbooks/website-hosting.md`. Play closed-test steps: `docs/runbooks/play-store-internal-testing.md`.

## Super admin and admin accounts: merged (#17)

V3 migration: role SUPER_ADMIN, `must_change_password`. Super admin from `.env` (`SUPER_ADMIN_*`, falls back to `ADMIN_SEED_*`, so the existing VPS admin becomes the super admin on the next start). Super admin creates admins (random temporary password shown once), resets passwords, removes admins (dashboard **Admins** page). A temporary password must be changed before anything else: enforced by authorities (`ROLE_PASSWORD_CHANGE_REQUIRED`) and by the dashboard's forced "choose a password" screen.

## Covers in the database, HTTPS store builds: built (branch `covers-in-database`)

V4: `sermon_note_cover` (bytea, one per note, cascade). `DatabaseCoverImageStorageService` replaces Cloudinary (dependency, config and env removed). `coverImageUrl` is now a path `/api/notes/{id}/cover?v=…`: public endpoint serves published notes only (immutable cache), admin endpoint serves drafts; the app prefixes its API address (`apiAssetUrl`), the dashboard fetches with the token (`useCoverImage`) and shrinks uploads to 1200 px. `eas.json`: `store-test` and `production` call `https://lighthousenapolifellowship.com` with cleartext off; only `preview` (test APK) keeps HTTP to the IP. iOS `usesNonExemptEncryption: false`.

## Dashboard on its own subdomain: in progress (branch `dashboard-subdomain`)

`https://dashboard.lighthousenapolifellowship.com` → host Nginx → dashboard container (8100); the dashboard calls `https://lighthousenapolifellowship.com` (repo variable `DASHBOARD_API_URL`). Needs the user's DNS record, the Nginx/certbot step and `CORS_ALLOWED_ORIGINS` in the VPS `.env` (`website-hosting.md`, "Dashboard"). `http://<VPS_IP>:8100` stays open until retired.

## Incident 2026-12-01: backend down after a manual restart (fixed)

`docker compose up -d backend` on the VPS started the stale local `:latest` image from `.env` (deploys pull only the SHA-pinned tag), which crashed on the V4 schema: API 502. Restored by re-running the latest Deploy. Fix: the deploy now writes the pinned `BACKEND_IMAGE`/`DASHBOARD_IMAGE` into the VPS `.env` (branch `pin-images-in-env`), so a manual restart runs the deployed version.

## Visitor web app (PWA): built, tested on a real Android phone (branch `visitor-pwa`)

`npm run build:pwa` (mobile/) exports the Expo app for the web under `/app` (WEB_BASE_URL, phone builds unchanged), calling the API on its own address. Manifest + icons, iPhone home-screen tags, `public/sw.js` (app shell network-first; every file in the build's `precache.json` saved on install; note reads and covers cached). Deploy builds it and copies it to `site/app`; Nginx snippet `deploy/nginx/lighthouse-app.conf` (one-time include, `website-hosting.md`). Verified on the user's Infinix (Chrome): install prompt, home, note, tap and drag, page turn, full offline restart. Known: several open tabs share one stored cache, and a tab with no notes can overwrite it (seen only with many test tabs). Not yet checked on an iPhone.

## Known gaps (not blocking)

* No off-VPS Postgres backup yet (see runbook).
* Rate-limit buckets are never pruned (memory grows with distinct emails until restart).
* Sample-note fixtures use placeholder answers "spend" and "witness" for the two unknown blanks in "Jesus is in the Boat!", and "overcame these attacks" as one 3-word answer.

## Open items waiting on the user

* High-resolution logo (≥ 1024×1024, ideally SVG). Current file `docs/brand/logo-original.png` is 139×93; the app uses a drawn placeholder icon until then.
* Where database backups should be stored.
* Missing sample answers (PLAN §14). Placeholders are fine.
* Is "ICF Napoli" the church's official name, and should the app show it?

## Key facts

* GitHub: `AlphaNtihinduka/lighthouse-fellowship`. Local folder: `light-house-fellowship`.
* Java 25 target (same as SponsorDirect). **Machine-local:** the user's default `java` is 21 and there is no JDK 25; the build works with IntelliJ's JDK 26 (`JAVA_HOME=~/.jdks/openjdk-26.0.1 ./mvnw verify`), which compiles for 25. Installing Temurin 25 removes the need for this. Integration tests need Docker Desktop running.
* Spring Boot 4 notes: Jackson 3 (`tools.jackson.*`; annotations are still `com.fasterxml.jackson.annotation`), Flyway via `spring-boot-starter-flyway`, Testcontainers 2 (`org.testcontainers.postgresql.PostgreSQLContainer`).
* Delete my data: request in app → admin approves → purge 30 days after approval (ADR 0004).
* VPS is shared with SponsorDirect and other apps. Taken ports (checked 2026-10-24): 8001, 8002 and every port from 8080 to 8098. 8094 is `attendance-domain`, 8095 an MT5 orchestrator on localhost. Ours: 8099 (API), 8100 (dashboard). Deploy dir `/opt/lighthouse-fellowship`.
* Website and future HTTPS API: `lighthousenapolifellowship.com` (DNS at Hostinger). The church's own site `lighthousefellowshipnapoli.org` (Wix) is separate; only its email info@ is used. No domain set up for the app yet: test builds use HTTP to the VPS IP. Google Play account exists; Apple Developer account not yet. iPhone testing is via Expo Go only until then.
