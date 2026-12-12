# Playwright Runtime Failure Record — 12 December 2026

## Command and environment

- Command: `npm run test:e2e`
- Browser projects: local Chrome and Edge
- Application under test: Vite dev server on `127.0.0.1:4173`, proxying API requests to the LifeLink Docker backend on `127.0.0.1:18080`
- Result: 50 executions; 40 passed and 10 failed

## Failure pattern

All 10 failed executions stopped in the shared login helper. Playwright entered
credentials, clicked **Sign in**, and did not navigate from `/login` to
`/app/dashboard` within five seconds. The captured DOM still showed the button
as **Signing in…**, so the authenticated page assertions did not run. The
affected checks covered the admin dashboard, donor search and dashboard,
donation options, mobile navigation, analytics overflow, nearby search and the
authenticated STOMP connection.

During the run, the LifeLink backend log recorded MongoDB `WriteConflict`
warnings and repeated MongoDB monitor heartbeat read timeouts. After the run,
bounded `curl.exe --max-time 8` probes to both the frontend (`15173`) and
backend (`18080`) returned HTTP 000 with no response. The Docker Compose TCP
health status did not establish application or database readiness.

After the failed run, Docker access recovered long enough to refresh the
frontend container with the rebuilt static bundle. A direct headless Chrome
check against port `15173` loaded `/` and `/login`, found no route-progress,
wipe, scroll-progress or route-transition elements, and reported no page errors.
A single synthetic admin sign-in then received no login API response and did not
leave `/login` within 45 seconds. The backend health endpoint returned HTTP 200
but took 9.7 seconds. Therefore the visual fix is confirmed in the Docker-served
frontend; authenticated operation remains unverified and blocked. The captured
login screenshot is [`screenshots/docker-login-static-route-2026-12-12.png`](screenshots/docker-login-static-route-2026-12-12.png).

This is a failed authenticated E2E gate. The evidence shows an unresponsive
local runtime during verification; it does not establish whether each affected
workflow would pass with a responsive database. Do not count these 10 as
application test passes or as confirmed application defects until rerun in a
stable isolated test environment.

## Evidence preservation

The repository's pre-existing `PLAYWRIGHT_RESULTS.json` and six tracked landing
breakpoint screenshots were restored after the run to preserve prior evidence.
This record retains the current run's observed summary and failure pattern; the
Playwright error-context files and failure screenshots remain under the local
frontend `test-results` directory and are not treated as portable release
evidence.

## Next verification

Rerun the authenticated browser suite against an isolated, responsive MongoDB
test environment, then retain the new raw Playwright report separately from
the earlier tracked evidence. Include Chromium, Firefox and WebKit where the
runner supports them, and verify the full donor-to-delivery lifecycle.
