# Public product standard

Aldhani is a public Java product. These rules sit beside [CONTRIBUTING.md](CONTRIBUTING.md). Each heading says what applies now, and what is a later goal.

Comments, commit messages, and documentation are English.

## 1. Public source and license

**Now**

- This repository stays public on GitHub.
- The license is [Apache-2.0](LICENSE). Source, docs, and the release JAR use that license.
- The product JAR is published on [GitHub Releases](https://github.com/infoware-se/aldhani/releases). The git tree holds source.

**Goal**

- Keep the license notice current in the README and each release.

## 2. Secrets and disclosure

**Now**

- Report a vulnerability privately as described in [SECURITY.md](SECURITY.md).
- Keep `.env`, `aldhani.json`, REST passwords, tokens, OAuth keys, and live server names out of the tree, issues, pull requests, and lab logs that are attached in public.
- GitHub secret scanning and push protection stay on.
- Local credentials stay in `aldhani.json` or `.env`.

**Goal**

- Keep secret scanning and push protection on for this public repository.

## 3. CI and merge

**Now**

- CI runs on GitHub-hosted runners. A self-hosted Domino runner stays off.
- `main` requires a pull request and green `verify`, `build`, `spotbugs`, `Analyze (java)`, and `Analyze (actions)`. Approving reviews are not required. `enforce_admins` is on.
- The repository default workflow token is read-only. CI sets `contents: read`. GitHub Actions are pinned to commit SHAs.
- Hosted `verify`, `build`, and `spotbugs` are the public merge tests. The lab host still runs live smoke against Kyber and DRAPI.
- OpenSSF Scorecard runs on `main` and on a weekly schedule. Scorecard is not a merge gate.
- The project holds the [OpenSSF Best Practices passing badge](https://www.bestpractices.dev/projects/19118).

**Goal**

- Keep the pull-request requirement, the hosted merge checks, and `enforce_admins` on. Approving reviews and `CODEOWNERS` stay off for this repository.

## 4. Supply chain

**Now**

- The servlet compiles against `javax.servlet-api` 3.1.0 on GitHub-hosted CI, or against the Domino PVC servlet jar on a lab host. That API is compile-only. The Domino HTTP task supplies `javax.servlet` at runtime. The plugin JAR does not pack it.
- CI `spotbugs` runs Find Security Bugs on the compiled servlet classes.
- Dependabot security updates are on. Dependabot version updates cover GitHub Actions. `tools/download-servlet-api.ps1` and `tools/run-spotbugs.ps1` pin the servlet API, SpotBugs, and Find Security Bugs by version and SHA-256.

**Goal**

- Keep scanner pins current.

## 5. Tests and analysis

**Now**

- CI `build` compiles the servlet, packs the plugin JAR, and runs `AldhaniSelfTest` in process. That suite does not call Domino or Kyber. JSON parse errors stay `IllegalArgumentException`. Access JWTs must match this host's `iss` and `aud`, stay unexpired, and already be valid (`nbf`). The suite also drives `McpServlet` in process for 401, 405, 413, and 415.
- CI `spotbugs` fails on the same security fail-list as Kyber. CodeQL advanced setup scans `java` and `actions`.
- CI `fuzz` runs Jazzer against `Json` parse and write from `src/fuzz`. That job is not a merge gate.

**Goal**

- Keep the hosted fuzz job current.

## 6. Release

**Now**

- A release uses a `vX.Y.Z` tag. The Release workflow builds with `javax.servlet-api`, attaches `infoware-aldhani-X.Y.Z.jar`, the SHA-256 file, and the CycloneDX SBOM, then publishes.
- GitHub immutable releases stay on for future releases. The tag and assets stay locked after publication.
- The release note includes the JAR SHA-256.
- The Release workflow then signs the published JAR with SLSA provenance and a CycloneDX SBOM predicate. The separate attestation workflow can re-sign a tag.
- Version numbers stay in sync across `build.ps1`, `feature.xml`, `MANIFEST.MF`, `McpProtocol.VERSION`, and the README.
- Yavin deploys that JAR onto hosts. This repository does not install onto live servers from CI.

**Goal**

- Keep the release attestation workflow and SBOM current.

Reference: [OpenSSF Scorecard](https://scorecard.dev/), [OpenSSF Best Practices](https://www.bestpractices.dev/)
