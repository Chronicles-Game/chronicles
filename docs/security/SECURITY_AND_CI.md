# Chronicles — Foundation Security & CI

Task: CHR-02-07 · Decisions SEC-01–SEC-07 approved by both developers.
Status: implementation candidate; local build and GitHub Actions run pending verification.
Base: saved CHR-02-03 backend (Java 21, Maven Wrapper 3.9.11, Spring Boot 4.2.0).
GitHub Free; private repository; no automatic deployment.

## 1. Install without overwriting unrelated work

The security/CI archive contains only added or changed files. Extract it to
a separate folder. Compare its files with the current repository before
copying. Keep the relative paths from the archive at the repository root.
If a file has been edited after CHR-02-03, merge its changes rather than
blindly replacing it. Do not replace the parent pom.xml, game-engine,
Godot project, API specifications or documentation unrelated to Security.

New:
- .github/workflows/backend-ci.yml
- backend/.env.example
- backend/server/src/main/java/dev/chronicles/server/security/SecurityConfiguration.java
- backend/server/src/main/java/dev/chronicles/server/security/LocalSecurityProbeController.java
- backend/server/src/test/java/dev/chronicles/server/SecurityIntegrationTests.java
- docs/security/SECURITY_AND_CI.md

Changed:
- backend/server/pom.xml (one managed starter)
- backend/server/src/main/java/dev/chronicles/server/HealthController.java (add versioned JSON health, preserve legacy text route)
- backend/server/src/main/resources/application.properties (env variable and no forwarded header processing)
- backend/.gitignore (secret patterns, keep example)
- backend/README.md (add security instructions)

The starter spring-boot-starter-security-oauth2-resource-server supplies
Spring Security and its standard Bearer-token processing. No identity
provider, external introspection service, JWT issuance or hosted OAuth
server is required. The local token validator is explicitly temporary.
No dependencies have been added to game-engine.

## 2. Security policy

The server must bind to 127.0.0.1; startup rejects any other configured address.
Do not publish this backend via a reverse proxy, VPN forwarding or tunnel.
Remote HTTPS/WSS, real user accounts, campaign membership, character ownership,
token issuance/expiry/revocation, WebSocket authorization and production
deployments require later implementation. The initial authentication scheme is
consistent with the preliminary Bearer header convention of CHR-02-06; the
developer probe is separate from the gameplay contract.

| Request | No / invalid credential | Valid local credential |
| --- | --- | --- |
| GET /health | 200, UP (no token) | 200, UP |
| GET /api/v1/health | 200, JSON (no token) | 200, JSON |
| GET /api/v1/dev/security-check | 401 | 200 |
| All other endpoints (including /api/v1/ws and /api/v1/campaigns) | 401 | 403 |

If a malformed Bearer header is sent even to a public route, it may be rejected.
Only the two health GET routes and the authenticated GET diagnostic are allowed.
The diagnostic does not create a player account or a real session.
A 64-hex-character local secret is accepted only if explicitly configured.
Without it, authentication fails closed. Invalid token configuration fails startup.
No form login, Basic Auth, session cookies, query token or persistent session.
CSRF is disabled only in this explicitly header-only/stateless development
configuration; revisit before using any cookie-based authentication or browser
session. No CORS relaxation. No production secrets in test or CI.
The 401 and 403 errors have code, message and requestId as agreed in OpenAPI.

## 3. Local verification on Windows

Open PowerShell in the Chronicles repository root.

```powershell
cd backend
java -version
.\mvnw.cmd -B clean verify
```

Expect three Maven reactor modules to succeed: backend, game-engine, server.
Existing tests and SecurityIntegrationTests must all pass. Do not skip tests.

In PowerShell (still in backend), generate a random development credential
and launch Java as a child process, so that it inherits the environment variable.
The commands work in Windows PowerShell 5.1 and PowerShell 7.

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
$env:CHRONICLES_LOCAL_TOKEN = [BitConverter]::ToString($bytes).Replace("-", "").ToLowerInvariant()
$p = Start-Process -FilePath java -ArgumentList "-jar", "server/target/server-0.1.0-SNAPSHOT.jar" -PassThru
```

Wait until the backend reports Started in its console. Then, in the original
PowerShell window, execute:

```powershell
Invoke-RestMethod http://127.0.0.1:8080/health
Invoke-RestMethod http://127.0.0.1:8080/api/v1/health
$headers = @{ Authorization = "Bearer $env:CHRONICLES_LOCAL_TOKEN" }
Invoke-RestMethod http://127.0.0.1:8080/api/v1/dev/security-check -Headers $headers
try { Invoke-WebRequest http://127.0.0.1:8080/api/v1/dev/security-check -UseBasicParsing } catch { [int]$_.Exception.Response.StatusCode }
try { Invoke-WebRequest http://127.0.0.1:8080/api/v1/campaigns -Headers $headers -UseBasicParsing } catch { [int]$_.Exception.Response.StatusCode }
Stop-Process -Id $p.Id
Remove-Item Env:CHRONICLES_LOCAL_TOKEN
Remove-Variable headers, bytes
```

Never print, commit, share or add the local development credential to GitHub.

Expected: UP, JSON status UP/apiVersion 1, authenticated true/mode LOCAL_DEV, 401, 403.
For ordinary runs without a token, both health routes work but the probe is closed.
A .env.example file only documents names; Spring Boot does not load it automatically.
Do not disable Spring Security, change binding or use a token generated from a
password. Do not expose the dev probe in a deployed server.

## 4. Repository rules for two developers (GitHub Free)

1. Keep repository private and enable two-factor authentication on both accounts.
2. Use separate branches (e.g. feature/chr-02-07-security-ci).
3. Open a Pull Request to main. The other developer reviews and approves.
4. Do not merge if CI fails or has not run. Do not push/force push/delete main.
   In GitHub Free private repositories, enforce these rules by team agreement;
   do not claim the branch protection is technically enforced.
5. In Settings > Actions > General, allow GitHub's official actions as needed.
   Do not grant repository-write permissions to the workflow. Confirm that
   actions/checkout and actions/setup-java are permitted.
6. Confirm main is the default integration branch; if the actual default branch
   is different, edit the workflow's two branch filters.
7. Never commit database credentials, AI API keys, .env files or private keys.
   The backend .gitignore does not cover files outside backend. If needed, merge
   the following patterns into your existing root .gitignore (do not replace it):

```gitignore
.env
.env.*
!.env.example
application-local.properties
application-local.yml
application-local.yaml
*.jks
*.p12
*.pem
*.key
```

Gitignore does not remove secrets already tracked by Git: rotate any exposed
credential and remediate repository history separately. CI has no secret requirement.
Use GitHub Actions Secrets in later workflows only when actually needed.
Review Actions usage and billing limits on the owning account; avoid paid runners,
a paid budget or an unnecessary CD workflow.

## 5. CI and acceptance checks

.github/workflows/backend-ci.yml runs on GitHub-hosted Linux, on PRs into main,
push to main, or manual dispatch, with a 15-minute timeout and cancellation
of superseded runs. Official actions are pinned to verified full commit SHAs;
Maven dependency caching avoids repeated downloads. The workflow has contents:read
and does not persist checkout credentials. Maven Wrapper runs the exact same
reactor build and tests as the local instructions. No publishing, external AI,
database, OCI, paid scanner or Godot is needed. Revisit action pins periodically.

Check: repository Actions > Backend CI > latest run. Expected green
Backend Maven verify (Java 21), and logs show Reactor Summary SUCCESS for all modules.

Negative CI verification: use a temporary branch with a disposable failing JUnit
test, or temporarily change one assertion. Open a PR; confirm workflow red.
Do not merge it. Revert the failing change in that branch, rerun and confirm green.
This demonstrates tests are executed; do not deliberately break main.

Before Done:
- [x] SEC-01–SEC-07 approved, including GitHub Free adaptation.
- [ ] Merge only after local Maven verify passes (including both security tests).
- [ ] Confirm public /health and /api/v1/health, 401 unauthenticated, 200 local
      valid token, 403 for closed routes, and WS inaccessible.
- [ ] Confirm repository ignore rules and review that no actual secret is tracked.
- [ ] Confirm real GitHub Actions successful run and negative test detection.
- [ ] Confirm second developer review and PR merge, docs present.
- [ ] Do not mark full production authorization or WebSocket completed.

## 6. Official reference links

- Spring Security opaque tokens: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/opaque-token.html
- Spring Boot 4 migration and starters: https://github.com/spring-projects/spring-boot/wiki/Spring-Boot-4.0-Migration-Guide
- GitHub Maven CI: https://docs.github.com/en/actions/tutorials/build-and-test-code/java-with-maven
- GitHub Actions security: https://docs.github.com/en/actions/reference/security/secure-use
- Branch protection limitations: https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches
