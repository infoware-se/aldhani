# Aldhani coding standards

These rules apply to human and AI-written changes in this repository. Public product rules live in [PUBLIC_STANDARDS.md](PUBLIC_STANDARDS.md).

Comments, commit messages, and documentation are English.

## 1. Java style

**Now**

- Target JDK 21. Compile with `--release 21`.
- Keep a change focused. Leave untouched files alone.
- Use descriptive names. Match the surrounding file for braces and imports.
- Do not reformat the whole tree unless that reformat is its own change.

**Goal**

- Pin a Java formatter in CI `verify` when the tree is ready for that layout.

## 2. Design and security

**Now**

- Design writes go through Kyber. Aldhani does not grow a second DXL writer.
- Fail closed: writes stay off unless `allowWrite` is true. ACL replace, database delete, and agent run each have their own flag.
- Every NSF argument stays inside `allowedNsf` and, for writes, `writeNsf`.
- JSON parse rejects nesting deeper than 64, non-finite numbers, overflowing integers, and bad unicode escapes. OAuth HTML escapes ticket and error text. Config-path log lines strip CR and LF. MCP POST requires `Content-Type: application/json`.
- CI `spotbugs` runs SpotBugs 4.9.3 with Find Security Bugs 1.14.0. CodeQL scans `java` and `actions`.

**Goal**

- Keep scanner pins current.

## 3. Tests

**Now**

- `AldhaniSelfTest` is the hosted unit suite. CI `build` fails when that suite fails.
- A confirmed bug gets a self-test case when the failure can be reproduced without Domino.
- Live smoke stays on the lab host.

**Goal**

- Keep the self-test as the public merge test.
