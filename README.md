# Aldhani — Infoware MCP server for HCL Domino design

[![CI](https://github.com/infoware-se/aldhani/actions/workflows/ci.yml/badge.svg)](https://github.com/infoware-se/aldhani/actions/workflows/ci.yml)
[![OpenSSF Scorecard](https://api.scorecard.dev/projects/github.com/infoware-se/aldhani/badge)](https://scorecard.dev/viewer/?uri=github.com/infoware-se/aldhani)
[![OpenSSF Best Practices](https://www.bestpractices.dev/projects/19118/badge)](https://www.bestpractices.dev/projects/19118)
[![Release](https://img.shields.io/github/v/release/infoware-se/aldhani)](https://github.com/infoware-se/aldhani/releases/latest)
[![License](https://img.shields.io/github/license/infoware-se/aldhani)](LICENSE)

An MCP server for an AI agent that creates, reads, updates, and deletes Domino design through Kyber, and that reads and writes application documents through DRAPI.

Aldhani is an MCP server for HCL Domino design. It runs as an OSGi servlet on the Domino HTTP task and answers MCP at `POST /mcp`. Every design call is a Kyber call on DRAPI. Kyber remains the API that changes design. Document calls go to DRAPI basis and setup. Writes are off unless `allowWrite` is true.

Aldhani is an Infoware Solutions Svenska AB product, not an HCL product, and it is published under [Apache-2.0](LICENSE). The sandbox database is `aldhanitest.nsf`. Kyber only lists a database whose catalog category is `KyberEnabled`.

| | |
|--|--|
| **Version** | 0.1.26 |
| **MCP** | `POST /mcp` |
| **JAR** | `infoware-aldhani-0.1.26.jar` |
| **Design API** | [Kyber](https://github.com/infoware-se/kyber) `/api/kyber-v1` |
| **Documents** | DRAPI basis `/api/v1` and setup `/api/setup-v1` |
| **NSF gate** | `allowedNsf` (optional `writeNsf`) |
| **Source** | https://github.com/infoware-se/aldhani |
| **Deploy** | Yavin (Infoware private repository) |
| **Contributing** | [CONTRIBUTING.md](CONTRIBUTING.md) |
| **Coding standards** | [CODING_STANDARDS.md](CODING_STANDARDS.md) |
| **Public product** | [PUBLIC_STANDARDS.md](PUBLIC_STANDARDS.md) |
| **Security** | [SECURITY.md](SECURITY.md) |
| **Releases** | [jar attachments](https://github.com/infoware-se/aldhani/releases) |

Version 0.1.26.

## Language

Comments, commit messages, and documentation are written in English. Coding rules are in [CODING_STANDARDS.md](CODING_STANDARDS.md). Public product rules are in [PUBLIC_STANDARDS.md](PUBLIC_STANDARDS.md).

## Purpose

An agent needs to work with Domino design through the products Infoware already runs. The agent speaks MCP. Domino is where that endpoint lives, because Domino is the product being worked on and the servlet installs on another Domino server the same way Kyber's jar does. Kyber on DRAPI is the design API, and it stays the only component that creates or updates a design element.

Aldhani translates MCP into Kyber calls and DRAPI document calls, and limits which NSF files the agent may ask about. DRAPI can stay on the server. The agent reaches `/mcp` on the HTTP task. `kyberUser` is the identity Kyber and DRAPI see, for reads and for writes. An ACL replacement stays off unless `allowAclWrite` is true. Database delete stays off unless `allowDatabaseDelete` is true. Document writes stay off unless `allowWrite` is true.

## Boundary with Kyber and Yavin

Aldhani is one of three Infoware Domino products. Yavin holds the detailed family map in a private Infoware repository; this table is the short form for contributors here.

| | Kyber | Aldhani | Yavin |
|--|--|--|--|
| Role | Design API on DRAPI | MCP server for agents | Deploy / ops |
| Runs as | JAR on Domino REST (`restapi`) | OSGi servlet on Domino HTTP | Scripts + host profiles |
| Speaks | `/api/kyber-v1` (+ DRAPI auth) | MCP `POST /mcp` | Domino console / Notes COM / file copy |
| Changes design in an NSF | Yes | No — every design mutation is Kyber as `kyberUser` | No |
| NSF gate | `KyberEnabled` + Domino ACL | `allowedNsf` (optional `writeNsf`) before Kyber | Host reachable; no NSF category logic |
| Agent surface | Full design API | Tool list, `allowWrite`, explicit refusals | N/A |
| Own work without Kyber | — | `repo_path` / `repo_status` / `sync_repo` under `repoRoot` (disk only); `debug_kyber` | Host pins / quit-load |

**Where new work goes**

| Kind of change | Belongs in |
|--|--|
| Design route, DXL round-trip, blank NSF chrome, JAR element defaults | **[Kyber](https://github.com/infoware-se/kyber)** |
| MCP tool, allowlist / `writeNsf`, `allowWrite`, refuse policy, agent UX, repo sync | **Aldhani** (this repo — wrap Kyber after the route exists) |
| Host inventory, version pins, promote lab→prod, restart restapi/http, post-deploy “what’s loaded?” smoke | **Yavin** |

Aldhani must not grow a second DXL writer. New Domino design capability belongs in Kyber first; Aldhani wraps it and applies policy. Kyber backlog is design routes and round-trip — see [Kyber's Improvements](https://github.com/infoware-se/kyber#improvements). Installing which Aldhani/Kyber build a host runs is Yavin, not this repo. See also [Kyber's Boundary with Aldhani and Yavin](https://github.com/infoware-se/kyber#boundary-with-aldhani-and-yavin).

Refused on purpose in Aldhani (still available in Kyber for other clients): ACL delete. Database delete stays off unless `allowDatabaseDelete` is true. Agent run stays off unless `allowAgentRun` is true. Outside this MCP: server console, compact, quota, user administration, and Yavin host deploy. Application documents and DQL go through DRAPI for an allowlisted NSF.

## How a call moves

```mermaid
sequenceDiagram
  participant Client
  participant HTTP as Domino HTTP
  participant Aldhani
  participant Kyber as Kyber on DRAPI
  Client->>HTTP: POST /mcp
  Note over Client,HTTP: Authorization: Aldhani token
  HTTP->>Aldhani: servlet
  Aldhani->>Kyber: /api/kyber-v1 as kyberUser
  Note over Aldhani,Kyber: Document tools call /api/v1 and /api/setup-v1
  Kyber-->>Aldhani: JSON, including DXL
  Aldhani-->>Client: MCP tools/call result
```

Two checks happen on every call.

1. The servlet accepts `Authorization: Aldhani`, `X-Aldhani-Token`, the `aldhani_at` cookie, or an access token Aldhani itself signed. An opaque token is compared with `bearerToken`. A JWT is accepted when Aldhani signed it, `iss` and `aud` match this host, it is unexpired, and it carries the `aldhani` scope.
2. The servlet logs in to Kyber with `kyberUser` and `kyberPassword`, then sends Kyber's bearer on the design request.

The allowlist is applied before Kyber is called, except `create_database` and `create_database_from_template`, which may name a new path-safe NSF when `allowWrite` is true. A path that contains `..`, starts with `/`, or contains `:` is rejected. When `allowedNsf` has one entry, `nsfPath` may be omitted and that entry is used. When several are listed, omit `nsfPath` only after the MCP session has already used one: the servlet remembers that NSF for later calls on the same `MCP-Session-Id`. A missing `nsfPath` with no session default returns an error that names every allowlisted path. `list_databases` asks Kyber for databases and then keeps only allowlist names. Names on the allowlist that Kyber did not return are listed under `missing`.

## What this version leaves to Kyber

With `allowWrite` false, Aldhani only reads (including `search_design`, `get_design` by `unid`/`noteId`, `list_templates`, `preview_starter`, `get_content`, `list_fields`, `list_columns`, `get_design_summary`, `diff_design`, `list_agents_schedule`, `compare_inventories`, `list_acl_entries`, `list_acl_roles`, `list_scopes`, `get_schema`, `list_documents`, `get_document`, `query_documents`, `run_formula`, `query_formula`, `list_attachments`, `get_attachment`, `get_richtext`, and `bulk_get_documents`). With `allowWrite` true, database tools (`create_database`, `create_database_from_template`, `delete_database` when `allowDatabaseDelete` is true, `set_db_title`, `set_kyber_enabled`), design tools (`create_design` with optional `template`, `update_design`, `import_design`, `import_design_element`, `patch_design`, `copy_design`, `rename_design`, `update_content`, `recompile_lotusscript`, `inherit_design`, `delete_design`, `validate_design`), and document tools (`enable_rest`, `create_document`, `update_document`, `delete_document`, `add_attachment`, `delete_attachment`, `bulk_create_documents`, `bulk_update_documents`, `bulk_delete_documents`, `bulk_folder_documents`) call the matching Kyber or DRAPI route. Write tools accept `dxlParts` (ordered fragments) instead of one `dxl` string when a host truncates large bodies. Residual notes use type `designnote`. `validate_design` writes nothing. ACL writes (`set_acl_entry`, `delete_acl_entry`, `create_acl_role`, `delete_acl_role`, and `replace_acl`) require `allowAclWrite` in addition to `allowWrite`. `replace_acl` puts ACL DXL via `PUT /acl`. `delete_database` requires `allowDatabaseDelete` in addition to `allowWrite`. `run_agent` and `run_agent_with_context` require `allowAgentRun` in addition to `allowWrite`. The agent names an NSF; Aldhani maps that path to the DRAPI scope and does not take `dataSource`.

A tool result is text. A body over 100 000 characters is returned as JSON with `truncated` and `chars`, plus `name` and `unid` when the payload has them. The DXL is left out, so the result is never cut in the middle of a string. `get_design` and `export_design` take `part`, a zero-based page of 40 000 characters of the raw body. `list_design` and `search_design` take an optional `limit`. Prefer `search_design` or `inventory_design`, then `get_design` for one element.

## Improvements

Kyber is the design API. This section is Aldhani's own backlog: MCP, allowlist, writes policy, repo sync, smoke, and wrapping Kyber helpers that agents still invent from inventory loops. Aldhani only wraps what Kyber exposes. Remaining Kyber-side work is tracked in [Kyber's Improvements](https://github.com/infoware-se/kyber#improvements).

### Open

Optional Domino Bearer + OIDC Internet Site trust so raw `Authorization: Bearer` reaches `/mcp`. Not required: clients already use `Authorization: Aldhani`, `X-Aldhani-Token`, or the `aldhani_at` cookie.

Missing design tools (lower value; need Kyber first). Design-note undo or version history, formula-only validate separate from DXL `validate_design`, and list private vs shared design.

Prompts exist but many MCP hosts barely surface them. Session default `nsfPath`, resources, progress, completions, `outputSchema`, and `debug_kyber` are shipped.

### Shipped

Shipped in 0.1.26. JSON parse rejects bad unicode escapes and incomplete numbers. Access JWTs must match this host's `iss` and `aud`, stay unexpired, and already be valid. `POST /mcp` requires `Content-Type: application/json` and returns 413 for an oversized body. Lab builds pick the current Domino servlet jar.

Shipped in 0.1.25. Inventory fills missing UNIDs, reads `launchsettings`, compares design by DXL, and recovers skipped stylesheets and shared columns. `create_database` can create a new path-safe NSF. `delete_database` needs `allowDatabaseDelete`. `import_design` writes a full export. `replace_acl` needs `allowAclWrite`. DRAPI document tools cover documents, formula, attachments, rich text, and bulk create/update/delete/folder. `run_agent` needs `allowAgentRun`.

Shipped in 0.1.24. Authorize HTML parks OAuth params server-side (ticket only); redirect Location uses canonical/registered URI rebuilt from trusted values.

Shipped in 0.1.23. CodeQL closeout on OauthServlet (HTML encode + fixed authorize errors + redirect re-check) and lab smoke TrustManager gated by `insecureTls` / excluded from CodeQL paths.
Shipped in 0.1.22. ACL entry/role policy against Kyber 0.26.13+: `list_acl_entries` / `list_acl_roles` always; `set_acl_entry`, `delete_acl_entry`, `create_acl_role`, `delete_acl_role` only when `allowAclWrite` (requires `allowWrite`). Bulk ACL DXL replace stayed refused in that release.

Shipped in 0.1.21. Improvements split into Open / Shipped / Keep out. `aldhani.json.example` omits empty `repoNsf` / `repoRoot` so copy-paste does not disable sync; README warns that an empty `repoNsf` list syncs nothing.

Shipped in 0.1.20. OAuth/MCP auth works without Domino OIDC site trust: token response hints + `aldhani_at` cookie, 401/`resource` metadata prefer `Authorization: Aldhani` / `X-Aldhani-Token`.

Shipped in 0.1.19. `compare_inventories` diffs two allowlisted NSF inventories. Write tools accept `dxlParts` for oversized DXL. `repoRoot` may be relative to the Domino data directory. Design writes without `repoRoot` return `repoSync.skipped` with an actionable reason.

Shipped in 0.1.18 against Kyber 0.26.8+. Wraps `list_fields`, `list_columns`, `get_design_summary`, `diff_design`, `list_agents_schedule`, and `import_design_element` (`PUT /upsert`). Aldhani does not parse DXL locally for those.

Shipped in 0.1.17. Every tool declares `outputSchema`. `debug_kyber` and debug-level logs expose the last Kyber method/path/status without tokens. `repo_status` reports synced trees under `repoRoot`. Inventory includes `skippedElements`. Smoke asserts get-after-put and `validate_design` on a known-good form. `delete_design` refreshes the repo tree when `repoNsf` matches so stale DXL is removed.

Shipped against Kyber 0.26+. Helpers for search/lookup/copy/rename/patch, templates/binary/compile, database title/category/fromTemplate/inherit, typed `designnote` CRUD, `databases.more`, ACL `entries`/`roles` on `get_design` type `acl`, `/named` for parenthesis titles, and per-NSF `writeNsf` grants wrap the matching Kyber routes and Aldhani policy.

### Keep out

ACL writes stay off unless `allowAclWrite` is set. ACL delete stays refused, because the ACL note always exists. Database delete stays off unless `allowDatabaseDelete` is set. Agent run stays off unless `allowAgentRun` is set. Document writes stay off unless `allowWrite` is set. Server console, compact, quota, and user administration stay outside this MCP; another product can cover those.

## Requirements

- Domino HTTP task with the Equinox servlet registry (`javax.servlet` 2.4 or 2.5, the `com.ibm.pvc.servlet` bundle)
- Java 21
- Kyber installed on DRAPI, reachable from the HTTP task
- JDK 21 on the build machine. `build.ps1` uses `C:\Domino\jvm` when that JVM has `javac`, and the JDK on `PATH` when the Domino JVM has no compiler.

DRAPI's data port can stay unpublished. Aldhani calls it from the same machine. The example configuration uses `https://domino.example:8880` and trusts that certificate (`insecureTls`). Replace the host with the Domino server that runs DRAPI.

## Build

```powershell
.\build.ps1
```

The build compiles the servlet, runs `AldhaniSelfTest` in process, and writes `target\infoware-aldhani-0.1.26.jar`. That jar is the OSGi plugin. `feature.xml` is packed inside it for `install.ps1`. The self-test does not call Domino or Kyber. `build.ps1` and `smoke.ps1` use `ALDHANI_SERVLET_JAR` when it is set; otherwise they pick the newest Domino `com.ibm.pvc.servlet_*.jar`.

CI also runs `.\tools\check-version-sync.ps1`, `.\tools\run-spotbugs.ps1`, and `.\tools\run-fuzz.ps1`. Hosted CI sets `ALDHANI_SERVLET_JAR` with `.\tools\download-servlet-api.ps1`.

`target\` is gitignored.

## Install

The HTTP task loads the feature only when it is listed in `platform.xml`. The applications site on Domino uses the `USER-EXCLUDE` policy, and Equinox reads the feature as a directory, so copying a jar into `plugins` is not enough. `install.ps1` does three things:

- copies the plugin to `plugins\se.infoware.domino.aldhani_0.1.26.jar`
- unpacks `feature.xml` to `features\se.infoware.domino.aldhani.feature_0.1.26\`
- adds the feature under the applications site in `domino\workspace\.config\org.eclipse.update\platform.xml`

Stop HTTP first. On shutdown the HTTP task rewrites `platform.xml` from memory, so an edit made while HTTP is running is lost. `tell http restart` does not reload this configuration.

```text
tell http quit
.\install.ps1 -DataDir <Domino data>
load http
```

`install.ps1` refuses to run when `nhttp` is running and `<Domino data>\notes.ini` exists. Leave the Windows service running. Restart only the HTTP task.

`-Jar` defaults to the single `target\infoware-aldhani-*.jar` from the build.

A new jar is picked up on the next HTTP start. `aldhani.json` is read again when its modification time changes, without an HTTP restart.

## Configuration

Copy `aldhani.json.example` to `<Domino data>\aldhani.json`. `ALDHANI_CONFIG` can point at another file. The example file's `_comment` key is ignored.

| Field | Meaning |
| --- | --- |
| `kyberBaseUrl` | DRAPI data URL, without a trailing slash. |
| `kyberUser` | Domino name Aldhani sends to `POST /api/v1/auth`. |
| `kyberPassword` | Password for that name. |
| `bearerToken` | Token the MCP client must send. |
| `allowedNsf` | NSF paths Kyber may be asked about. At least one. |
| `insecureTls` | Trust DRAPI's certificate and skip hostname checks. Use this for a private certificate on the same server. |
| `allowWrite` | When true, list the write tools (create/update/patch/copy/rename/delete/validate, plus create_database, enable_rest, and document writes). Missing or false keeps an existing install read-only. |
| `allowAclWrite` | When true (and `allowWrite` is true), list ACL write tools (`set_acl_entry`, `delete_acl_entry`, `create_acl_role`, `delete_acl_role`, `replace_acl`). Missing or false keeps ACL mutation off even when design writes are on. |
| `allowDatabaseDelete` | When true (and `allowWrite` is true), list `delete_database`. Missing or false keeps database delete off even when design writes are on. |
| `allowAgentRun` | When true (and `allowWrite` is true), list `run_agent` and `run_agent_with_context`. Missing or false keeps NSF agent execution off even when design writes are on. |
| `writeNsf` | Optional list of allowlisted NSFs that accept writes when `allowWrite` is true. Omit the key (do not use an empty list) to allow every allowlisted NSF. Use this to keep app NSFs readable while only the sandbox is writable. |
| `repoRoot` | Optional directory for Package Explorer sync. Absolute, or relative to the Domino data directory. A design write refreshes that NSF here, and `sync_repo` refreshes every NSF in `repoNsf`. |
| `repoNsf` | Optional list of allowlisted NSFs to write under `repoRoot`. Omit the key (do not use an empty list) to sync every allowlisted NSF. An empty list syncs nothing. |
| `publicBaseUrl` | Optional HTTPS origin used in OAuth metadata, with no trailing slash. When it is missing, Aldhani uses the request host. |
| `oauthSubject` | Optional Domino name placed in the access token. When it is missing, `kyberUser` is used. Domino must be able to find that person. |

`aldhani.json`, `aldhani-oauth.pem`, `.env`, and `.cursor/mcp.json` hold passwords, tokens, and the OAuth signing key. They are gitignored. A later save of `aldhani.json` is read on the next call. A save that does not parse leaves the last good configuration in place, including the caller token.

## Call the endpoint

`POST /mcp` with `Content-Type: application/json` and an `Accept` of `application/json`, `text/event-stream`, or `*/*`. A missing or other `Content-Type` returns 415. A body over 1 000 000 characters returns 413. `GET` and `DELETE` return 405. A notification, a request with no `id`, returns 202 and an empty body. `initialize` returns `MCP-Session-Id`. Later requests may send it back. The design calls do not require it.

Accepted protocol versions are `2024-11-05`, `2025-03-26`, `2025-06-18`, and `2025-11-25`. Any other version is answered as `2025-11-25`. A later request with an `MCP-Protocol-Version` outside that list returns 400. A request whose `Origin` is present and is neither this host nor a loopback host returns 403.

`initialize` returns server instructions. Methods are `initialize`, `notifications/initialized`, `ping`, `tools/list`, `tools/call`, `resources/list`, `resources/templates/list`, `resources/read`, `completion/complete`, `prompts/list`, `prompts/get`, and `logging/setLevel`. `notifications/cancelled` stops a call that is still running.

A successful tool result that is a JSON object is also returned as `structuredContent`. Tools whose result is a JSON object declare `outputSchema`. `export_design` does not, because its usual result is DXL text.

Resources:

| URI | Content |
| --- | --- |
| `aldhani://types` | Collection and singleton type names (no Kyber call). |
| `aldhani://<nsf>` | That allowlisted database from `list_databases`. |
| `aldhani://<nsf>/inventory` | `inventory_design` for that NSF. |
| `aldhani://<nsf>/<type>` | `list_design` or a singleton `get_design`. |
| `aldhani://<nsf>/<type>/<name>` | One element via `get_design`. |

The NSF path may contain slashes; the longest allowlisted path wins. Templates mirror the same shapes with `{nsfPath}`.

`completion/complete` finishes `type`, `nsfPath` from `allowedNsf`, `fileType`, `match`, and, when `type` is already set, element `name` / `toName` / `newName` from `list_design`, or `template` from `list_templates`.

Prompts are `review_design` and `explain_design`. `create_element` is listed when `allowWrite` is true. Each one tells the agent which tool to call. They do not write by themselves. A `cursor` on `prompts/list` is an error, because the list is not paged.

`logging/setLevel` takes a syslog severity (`debug` through `emergency`). A tool call then emits `notifications/message` at that severity and above. A call that includes `_meta.progressToken` also emits `notifications/progress` (including mid-call updates from `export_design`, `inventory_design`, and `sync_repo`). When `Accept` contains `text/event-stream`, those messages are written on the response as they happen, and the JSON-RPC result is the last event. A client that asks only for `application/json` still receives the result.

A missing or wrong token returns 401. The challenge is `Aldhani`, and also `Bearer` with `resource_metadata` pointing at `/.well-known/oauth-protected-resource/mcp`.

Two ways reach the servlet:

- `Authorization: Aldhani <token>` or `X-Aldhani-Token`, compared with `bearerToken` or a JWT Aldhani signed. Domino session authentication does not consume these. Prefer them for Cursor and other MCP hosts.
- Cookie `aldhani_at` (HttpOnly, set by `POST /oauth/token`) carries the same access JWT for browser-style clients without Domino OIDC config.
- OAuth 2.1 with PKCE. Discovery is under `/oauth`. The authorize page asks for `bearerToken`. The access token is an RS256 JWT (10 minutes, scopes `aldhani` and `Domino.user.all`). Token JSON keeps `token_type: Bearer` for OAuth clients but adds `aldhani_*` hints to send the token as `Authorization: Aldhani` / `X-Aldhani-Token`. Optional: trust this host as an OIDC provider on the Internet Site so raw `Authorization: Bearer` also reaches `/mcp`. Signing key: `aldhani-oauth.pem` beside `aldhani.json` (created on first use).

The access token is a Domino bearer for `oauthSubject` (or `kyberUser`) for those 10 minutes. It is not limited to `/mcp`. The refresh token is opaque, lasts 12 hours, and cannot be used against the rest of the server. An authorization code lasts 2 minutes and can be exchanged once.

PKCE `S256` is required. The built-in client id `aldhani` may redirect to loopback or `cursor://`. Any other client registers at `POST /oauth/register` with `redirect_uris`. A redirect must be `https`, loopback, or `cursor://`.

| Path | Role |
| --- | --- |
| `GET /.well-known/oauth-protected-resource` | Resource metadata for the host. |
| `GET /.well-known/oauth-protected-resource/mcp` | Resource metadata for `/mcp`. The 401 challenge points here. |
| `GET /.well-known/oauth-authorization-server/oauth` | Authorization server metadata. |
| `GET /.well-known/openid-configuration/oauth` | The same metadata, for an issuer with a path. |
| `GET /oauth/.well-known/openid-configuration` | The same metadata, appended to the issuer. Domino's OIDC client reads this one. |
| `GET /oauth/jwks` | The RS256 public key. |
| `GET /oauth/authorize` | Asks for `bearerToken`, then redirects with a code. |
| `POST /oauth/token` | Exchanges a code or a refresh token. |
| `POST /oauth/register` | Dynamic client registration. |

Cursor, with the direct header, in `.cursor/mcp.json`:

```json
{
  "mcpServers": {
    "Aldhani": {
      "type": "http",
      "url": "https://domino.example/mcp",
      "placement": "client",
      "headers": {
        "Authorization": "Aldhani <token>"
      }
    }
  }
}
```

Replace the host. The header value is the same string as `bearerToken`.

## Tools

`tools/call` returns the Kyber body as a text content block. A Kyber error or a rejected argument sets `isError` to true. An unknown tool name does the same. An unknown MCP method is a JSON-RPC error `-32601`.

### list_databases

Kyber databases of the given `fileType` that are also on `allowedNsf`. The default `fileType` is `database`. Also accepted: `notes_database`, `template`, `replica_candidate`, `template_candidate`, and the Notes file-type numbers Kyber accepts (`1247`, `1248`, `1245`, `1246`).

The result has `allowedNsf`, `databases` (`nsfPath`, `replicaId`, `dbTitle`), and `missing`. When Kyber signals more pages, the result also has `more` set to true.

### list_design

Lists one collection in an allowed NSF. `type` is required. Singular and plural names both work (`form` and `forms`). `limit` keeps the first rows. When the collection is longer, the result has `truncated`, `returned`, and `total`.

| `type` | What Kyber lists |
| --- | --- |
| `forms` | Forms |
| `subforms` | Subforms |
| `pages` | Pages |
| `views` | Views |
| `folders` | Folders |
| `framesets` | Framesets |
| `outlines` | Outlines |
| `navigators` | Navigators |
| `agents` | Agents |
| `scriptlibraries` | Script libraries |
| `sharedfields` | Shared fields |
| `sharedcolumns` | Shared columns |
| `sharedactions` | Shared actions |
| `images` | Image resources |
| `fileresources` | File resources |
| `stylesheets` | Style sheets |
| `themes` | Themes |
| `dataconnections` | Data connections |
| `applets` | Applets |
| `javasources` | Java sources |
| `jars` | JARs |
| `webservices` | Web service providers |
| `webserviceconsumers` | Web service consumers |
| `compositeapplications` | Composite applications |
| `compositecomponents` | Composite components |
| `customcontrols` | Custom controls |
| `wiringproperties` | Wiring properties |
| `webcontent` | WebContent files |
| `xpages` | XPages |
| `xpagesresources` | XPages project files |
| `designnotes` | Residual named design notes |

A database note is not a collection. Read it with `get_design`.

### get_design

Returns one Kyber JSON object, including its DXL.

- For a collection, `name` is the element name. XPages resource paths may contain a slash. `part` reads a large body in pages of raw text. The first page is `0`.
- For a database note, omit `name`. `type` is one of `about`, `acl`, `applicationproperties`, `databasescript`, `dbicon`, `launchsettings`, `using`, `xspproperties`. `launchsettings` is the launch DXL from Kyber export; Kyber has no `/launchsettings` collection, so `list_design` asks for `get_design` the same way as the other database notes.
- Or pass `unid` or `noteId` (not both, and not with `type`/`name`) to call Kyber `GET /lookup`. `includeDxl` defaults to true.

### export_design

Exports the design of one allowed NSF as DXL. The body is large. Prefer `inventory_design`, then `get_design`, when the DXL bodies are not needed. `part` reads the raw export in pages.

### inventory_design

Lists every design element in one allowed NSF without DXL. Each row has `type`, `name` when present, `noteId`, and `unid`. When Kyber export omits `unid` for a Java, XPages, or resource note, inventory fills it from `list_design`, or from `get_design` for a database note such as `xspproperties`. When Kyber export skips a note that typed GET can still read, such as a style sheet or shared column, inventory fills that row from the typed collection. Notes that typed reads also cannot return stay in `skipped` and `skippedElements` (`type`, optional `name`, `message`). Prefer this before `get_design`.

### search_design

Searches design names and optionally DXL via Kyber `GET /search`. `q` is required. Optional `types` (comma-separated or a string list), `match` (`name`, `dxl`, or `both`), and `limit` (at most 200).

### list_templates

Lists starter names for one design type via Kyber `GET /templates`. Optional `kind` for agents, script libraries, and Java sources. `nsfPath` is usually omitted (Kyber uses KeepConfig / `kyber.nsf`).

### preview_starter

Resolves empty-create starter DXL via `POST /defaults/preview` without writing. Optional `template`, `name`, and `kind`.

### get_content

Returns binary content as `contentBase64` via `GET /content`. `type` is `image`, `fileresource`, `jar`, or `dbicon`. `name` is required except for `dbicon`. `part` pages a large body the same way as `get_design`.

### list_fields

Lists fields on one form or subform via Kyber `GET /fields` without full DXL. `type` is `form` or `subform` (singular or plural). `name` is required.

### list_columns

Lists columns on one view or folder via Kyber `GET /columns` without full DXL. `type` is `view` or `folder`. `name` is required.

### get_design_summary

Compact metadata for one note via Kyber `GET /summary`: aliases, kind, comment, agent trigger/schedule, field or column counts, view forms. Pass `type` and `name` (or `type` alone for a database note), or `unid` / `noteId`. DXL is omitted unless `includeDxl` is true.

### diff_design

Compares two live notes (`type`, `name`, `toName`, optional `toType`) via `GET /diff`, or a live note to proposed DXL / nested `left`/`right` via `POST /diff`. Returns structured field/column/comment changes and DXL line hunks.

### list_agents_schedule

NSF-wide agent trigger and schedule inventory via Kyber `GET /schedules`. Optional `trigger` and `scheduledOnly`.

### compare_inventories

Runs `inventory_design` for `nsfPath` and `toNsfPath` (both allowlisted) and returns `onlyInLeft`, `onlyInRight`, `changed`, and `sameCount`. Rows match on `type` and `name`, or on singleton type when there is no name. `unid` stays identity metadata. A matched row is `changed` only when the design DXL differs after identity, timestamps, and signer data are stripped. Two freshly created NSFs therefore report shared default design in `sameCount`. The result has no DXL.

### list_scopes, get_schema, list_documents, get_document, query_documents, run_formula, query_formula, list_attachments, get_attachment, get_richtext, bulk_get_documents

These tools read DRAPI document access for an allowlisted NSF. The agent passes `nsfPath`. Aldhani looks up the NSF schema and uses that scope as `dataSource`. A Kyber NSF has no schema until `enable_rest` creates one. When the NSF has more than one schema, pass `scope`. `list_scopes` without `nsfPath` reports every allowlisted database and does not list other databases on the server. `list_documents` without `view` lists the views on the scope; with `view` it lists that view or folder. `get_document` reads one UNID. `query_documents` posts a DQL query and writes nothing. The schema must allow DQL. `run_formula` posts a Domino formula to `POST /api/v1/run/formula`. Optional `unid` evaluates against one document. `save` writes computed values and needs `allowWrite`. `query_formula` posts a formula query to `POST /api/v1/queryformula` and returns documents. `list_attachments` lists names on a UNID. `get_attachment` returns that file as `contentBase64`. `get_richtext` reads Body, or another item, as html, markdown, mime, or plain. Design `get_content` stays for design resources. `bulk_get_documents` reads several UNIDs through `POST /api/v1/bulk/unid`.

### enable_rest, create_document, update_document, delete_document, add_attachment, delete_attachment, bulk_create_documents, bulk_update_documents, bulk_delete_documents, bulk_folder_documents

Listed only when `allowWrite` is true. Path safety, `allowedNsf`, and `writeNsf` still apply. `enable_rest` posts `POST /api/setup-v1/admin/scope?createSchema=true` with a scope name derived from the NSF file name, or from `scope` when given. When the schema already exists, it attaches the scope. `create_document` posts JSON that includes `Form` to `POST /api/v1/document`. `update_document` patches fields on one UNID. `delete_document` deletes one UNID. `add_attachment` posts `contentBase64` as multipart to `POST /api/v1/attachments/{unid}`. `delete_attachment` deletes one named file. `bulk_create_documents` posts `{documents:[...]}` to `POST /api/v1/bulk/create`. `bulk_update_documents` patches fields for a DQL query through `PATCH /api/v1/bulk/update`. `bulk_delete_documents` deletes several UNIDs. `bulk_folder_documents` adds or removes UNIDs from a folder. Document access still stops at the NSF ACL.

### run_agent, run_agent_with_context

Listed only when `allowWrite` and `allowAgentRun` are both true. Path safety, `allowedNsf`, and `writeNsf` still apply. The NSF needs a REST schema, the same as document tools. `run_agent` posts `agentName` and optional `payload` to `POST /api/v1/run/agent`. `run_agent_with_context` posts `agentName` and `unid` or `unids` to `POST /api/v1/run/agentWithContext`. Design writes stay on Kyber.

### repo_path

Returns the Package Explorer path for a design file. It does not call Kyber. Omit `type` to list every folder. `nsfPath` and `replicaId` are set together and produce `domino/<nsfPath>-<replicaId>`. `noteId` makes the file `<name>-<noteId>.dxl`. Singular and plural type names both work. Java sources keep their package under `Code/Java`. An XPages resource under `WEB-INF` is `WebContent/WEB-INF`.

### repo_status

Reads `manifest.json` trees under `repoRoot` and returns `nsfPath`, `replicaId`, `elementCount`, `root`, and `syncedAt`. Does not call Kyber. Fails when `repoRoot` is unset.

### sync_repo

Reads `GET /export` and writes every element under `repoRoot`, replacing that NSF's folder. The database icon is `Resources/Images/$DBIcon-<noteId>.dxl`. Omit `nsfPath` to refresh every NSF in `repoNsf`. Design writes and deletes that change an NSF do the same refresh when that NSF is in `repoNsf`, so stale DXL is removed. `validate_design` does not. Fails when `repoRoot` is unset.

### debug_kyber

Returns `kyberBaseUrl` and the last Kyber HTTP `method`, `path` (query stripped), `status`, and `ok`. Never includes tokens, passwords, or bodies.

### create_database, create_database_from_template, delete_database, set_db_title, set_kyber_enabled, create_design, update_design, import_design, import_design_element, patch_design, copy_design, rename_design, update_content, recompile_lotusscript, inherit_design, delete_design, validate_design, replace_acl, enable_rest, create_document, update_document, delete_document, add_attachment, delete_attachment, bulk_create_documents, bulk_update_documents, bulk_delete_documents, bulk_folder_documents, run_agent, run_agent_with_context

Listed only when `allowWrite` is true, except `delete_database`, which also needs `allowDatabaseDelete`, `replace_acl`, which also needs `allowAclWrite`, and `run_agent` / `run_agent_with_context`, which also need `allowAgentRun`. Design tools call Kyber as `kyberUser`. Document and agent-run tools call DRAPI as `kyberUser`.

- `create_database` posts to `POST /database`. When `allowWrite` is true, `nsfPath` may be a new path-safe name that is not yet on `allowedNsf`. `dbTitle` sets the title. Kyber sets the category `KyberEnabled` and gives the caller Manager. An existing file is left unchanged. After a successful create of a new name, later calls may use that `nsfPath` without editing `aldhani.json`. An existing file that was not allowlisted is not opened.
- `create_database_from_template` posts to `POST /database/fromTemplate`. The same create gate applies to the target `nsfPath`. `templateNsfPath` is path-safe but need not be allowlisted. Optional `encryption` (`none`, `simple`, `medium`, `strong`, `aes128`, `aes256`).
- `delete_database` is listed only when `allowDatabaseDelete` is true. It deletes one allowlisted KyberEnabled NSF via `DELETE /database`. Path safety, `allowedNsf`, and `writeNsf` still apply. After delete, later calls on that path fail the same way a missing file does.
- `set_db_title` puts `dbTitle` via `PUT /database`.
- `set_kyber_enabled` puts `enabled` via `PUT /database/category`.
- `create_design` posts to the collection (including `designnotes`). `name` is required. Omit `dxl` to copy Kyber's starter. `template` selects a named starter from `list_templates` (not with `dxl`). Agents, script libraries, and Java sources take `kind`. `about`, `using`, `databasescript`, and `xspproperties` can be created. `acl`, `applicationproperties`, and `dbicon` cannot.
- `update_design` puts DXL onto an existing element or database note. `acl` is replaced only when `allowAclWrite` is true, via `PUT /acl`. `applicationproperties` and `dbicon` can. Pass `dxlParts` (ordered fragments) instead of `dxl` when the host truncates a large string.
- `import_design` puts a full export document via `PUT /import`. The NSF must already be allowlisted. A missing allowlisted NSF may be created. Optional `compile`, `dbTitle`, and `encryption` are passed to Kyber. Pass `elements`, or `dxl` / `dxlParts` holding the export document. A payload that includes `type` `acl` replaces the ACL only when `allowAclWrite` is true. `validate_design` stays the dry run.
- `import_design_element` puts one note via `PUT /upsert` (create-or-replace, preserves UNID). Use `import_design` for a full NSF import. `acl` is replaced only when `allowAclWrite` is true, via `PUT /acl`. Also accepts `dxlParts`.
- `patch_design` patches `comment` and/or `alias` via `PATCH /patch` without replacing the DXL.
- `copy_design` posts to `POST /copy`. `toNsfPath` may be another allowlisted NSF.
- `rename_design` posts to `POST /rename`.
- `update_content` puts `contentBase64` via `PUT /content` for `image`, `fileresource`, `jar`, or `dbicon`. Optional `contentType` (for example `image/png`).
- `recompile_lotusscript` posts to `POST /compile`.
- `inherit_design` posts to `POST /database/inherit`. Optional `templateServer`.
- `delete_design` deletes a named element, or `about`, `using`, `databasescript`, or `xspproperties`. `acl`, `applicationproperties`, and `dbicon` cannot be deleted.
- `validate_design` posts `{elements:[{type, name, dxl, delete}]}` to `POST /validate` and writes nothing. `dxl` is required unless `delete` is true.
- `replace_acl` is listed only when `allowAclWrite` is true. It replaces the ACL from DXL via `PUT /acl`. Path safety, `allowedNsf`, and `writeNsf` still apply. Kyber requires Manager and refuses a body that drops `-Default-` or `LocalDomainServers`. After replace, `get_design` with `type=acl` and `list_acl_entries` show the new ACL. ACL delete stays refused.

Read tools are marked read-only. `delete_design`, `delete_database`, `import_design`, `replace_acl`, `delete_document`, `delete_attachment`, and `bulk_delete_documents` are marked destructive.

`notifications/cancelled` with the JSON-RPC `requestId` stops a design call that has not finished. The stopped call returns no result. A cancellation that arrives after the result is ignored.

## Smoke

`smoke.ps1` calls a running servlet. It checks anonymous and wrong-token rejection, the `Aldhani` challenge, `GET` and `DELETE` 405, ping, an unknown method, instructions, the prompts and logging capabilities, `review_design`, type completion, an allowlisted resource, `outputSchema` on every tool, and the read-only and destructive hints. It reads the OAuth discovery document. It reads every collection and every database note in `aldhanitest.nsf`, including `SmokeForm`, `SmokeView`, the `SmokeAgent*` agents, and `SmokeXPage.xsp`. Each sampled element has a UNID on the list and on the get. `limit` on agents keeps the first row. `type=defaults` is refused. The export is either full DXL or a JSON object with `truncated` and `chars` and no DXL. `kybertest.nsf` is refused. When the write tools are listed, the run creates `AldhaniSmokeProbe`, asserts get-after-put, validates a known-good form DXL, refuses an ACL replace while `allowAclWrite` is off, validates a broken form without writing, checks `debug_kyber`, and deletes the probe. When they are not listed, calling them is an error.

```powershell
.\smoke.ps1 -Url https://domino.example/mcp -Config C:\Domino\Data\aldhani.json
```

`smoke.ps1` needs `-Url` or `ALDHANI_MCP_URL`.

The script reads `bearerToken` from the config file and does not print it. It is not part of `build.ps1`.

## Layout

| Path | Role |
| --- | --- |
| `src/main/java/se/infoware/domino/aldhani/` | Servlet, MCP protocol, Kyber client, design tools |
| `src/main/resources/plugin.xml` | Equinox aliases for `/mcp` and the OAuth paths |
| `src/main/resources/feature.xml` | Feature installed into the applications site |
| `src/test/java/.../AldhaniSelfTest.java` | In-process checks run by `build.ps1` |
| `src/test/java/.../AldhaniSmoke.java` | Live checks run by `smoke.ps1` |
| `src/fuzz/` | Jazzer target and JSON corpus |
| `build.ps1` | Compile, self-test, and jar |
| `install.ps1` | Place the jar, feature, and `platform.xml` entry |
| `smoke.ps1` | Live servlet checks against a running host |
| `tools/` | Version sync, servlet jar, SpotBugs, fuzz, and release artifacts |
| `.github/` | CI, CodeQL, fuzz, Scorecard, and release workflows |
| `aldhani.json.example` | Configuration template |
| `CODING_STANDARDS.md` | Coding rules |
| `PUBLIC_STANDARDS.md` | Public product rules |
| `LICENSE` | Apache License, Version 2.0 |

## License

Aldhani is open-source software licensed under the Apache License, Version 2.0. Copyright 2026 Infoware Solutions Svenska AB.

[Apache-2.0](LICENSE). Report vulnerabilities in [SECURITY.md](SECURITY.md), not in public issues.
