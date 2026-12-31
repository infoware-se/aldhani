# Security policy

## Reporting a vulnerability

Report a security issue in Aldhani privately:

https://github.com/infoware-se/aldhani/security/advisories/new

Do not open a public GitHub issue for a security report.

Aldhani is an MCP servlet on Domino HTTP. It authenticates the MCP caller, then calls Kyber and DRAPI as `kyberUser`. A report should describe how a caller can reach a database outside `allowedNsf` without a successful create, bypass the caller token, or do more than `kyberUser` is allowed to do through Kyber or DRAPI. When `allowWrite` is true, create may add a new path-safe NSF; an existing file that was not allowlisted stays closed. Full design import still needs the allowlist, including when Kyber would create a missing NSF. Document tools take `nsfPath`, not a DRAPI `dataSource`, and stay inside `allowedNsf` and `writeNsf`.

This repository is public. Do not commit `.env`, `aldhani.json`, REST passwords, tokens, or OAuth keys. Include the Aldhani version, the MCP method or tool name, and whether `allowWrite` / `allowAclWrite` / `allowDatabaseDelete` / `allowAgentRun` were enabled. Do not include passwords, bearer tokens, or a live server name. Do not attach lab logs that contain those values. Public product rules are in [PUBLIC_STANDARDS.md](PUBLIC_STANDARDS.md).
