# Contributing

Comments, commit messages, and documentation are written in English.

Coding rules live in [CODING_STANDARDS.md](CODING_STANDARDS.md). Public product rules live in [PUBLIC_STANDARDS.md](PUBLIC_STANDARDS.md).

## Development

- JDK 21 and a Domino HTTP install with the PVC servlet API (`build.ps1` picks the newest `com.ibm.pvc.servlet_*.jar`), or set `ALDHANI_SERVLET_JAR` to a `javax.servlet-api` jar for CI-style builds.
- Kyber on DRAPI for live smoke tests (`smoke.ps1`).

```powershell
.\build.ps1
.\smoke.ps1
```

| Layer | Command | When |
| --- | --- | --- |
| Version sync | `.\tools\check-version-sync.ps1` | CI `verify`; before release |
| Build and self-test | `.\build.ps1` | CI `build`; local change |
| SpotBugs | `.\tools\run-spotbugs.ps1` | CI `spotbugs` |
| Jazzer | `.\tools\run-fuzz.ps1` | CI `fuzz` on every change; not a merge gate |
| Live smoke | `.\smoke.ps1 -Url <mcp>` | Lab host after install |

## Pull requests

`main` requires a pull request and green **verify**, **build**, **spotbugs**, **Analyze (java)**, and **Analyze (actions)**. Approving reviews are not required. `enforce_admins` is on, so those rules apply to admin pushes as well.

1. Keep the change focused.
2. Run `.\build.ps1` locally when you can.
3. Update the version together in `build.ps1`, `feature.xml`, `MANIFEST.MF`, and `McpProtocol.VERSION` when you ship a release. Keep the README version line and jar paths in sync (`.\tools\check-version-sync.ps1` / CI `verify`).
4. After merge to `main`, push tag `vX.Y.Z`. The **Release** workflow builds with `javax.servlet-api`, creates the GitHub release, and attaches `infoware-aldhani-X.Y.Z.jar`, the SHA-256 file, and the CycloneDX SBOM. The tag version must match `build.ps1`. GitHub artifact attestation then signs the published JAR.

**CI:** this repository stays public. `verify` checks version sync. `build` compiles the servlet and runs `AldhaniSelfTest`. `spotbugs` runs Find Security Bugs on the compiled classes. CodeQL advanced setup scans `java` and `actions`, including Dependabot pull requests. `fuzz` runs Jazzer against `Json` and is not a merge gate. OpenSSF Scorecard runs on `main` and is not a merge gate. GitHub Actions are pinned to commit SHAs. Smoke stays on the lab host. The coding rules are in [CODING_STANDARDS.md](CODING_STANDARDS.md). The public product rules are in [PUBLIC_STANDARDS.md](PUBLIC_STANDARDS.md).

## Related

- Design API: [Kyber](https://github.com/infoware-se/kyber) — design routes and DXL (not MCP policy)
- Deploy / ops: Yavin (Infoware private repository) — host pins, install, post-deploy smoke (not MCP tools)
- Coding standards: [CODING_STANDARDS.md](CODING_STANDARDS.md)
- Public product standard: [PUBLIC_STANDARDS.md](PUBLIC_STANDARDS.md)
- Security reports: [SECURITY.md](SECURITY.md)
- Family boundary: [README — Boundary with Kyber and Yavin](README.md#boundary-with-kyber-and-yavin)
