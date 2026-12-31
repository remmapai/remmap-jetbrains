# RemMap for JetBrains IDEs

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Inline security and AI optimization annotations, plus a findings tool window, for AI agents, MCP configs, agent skills, GitHub Actions workflows, Dockerfiles, Kubernetes, Terraform, Snowflake, OpenAPI, network configs, and more. The plugin runs the **remmap CLI** installed on your machine and shows its findings in the editor, so the IDE reports the same rule IDs and results as `remmap scan` on the command line and in CI.

The current flagship release is **remmap 0.26.0**, with **912 rules across 11 modules**. Those modules cover AI security and AI optimization, including deterministic workload offloading, live rulepacks, and OCSF 1.3.0 output.

Everything runs locally. The plugin makes no network requests and collects no telemetry.

## Requirements

- IntelliJ IDEA and other IntelliJ-based IDEs, version 2025.1 or newer (build 251 up to 263.*).
- The [remmap CLI](https://github.com/remmapai/remmap) 0.26.0 or newer on your machine, so the IDE uses the current rule set. For example:

```bash
uv tool install remmap
# or
pipx install remmap
# or
brew install remmapai/tap/remmap
```

If the CLI is not found, a notification titled **RemMap: CLI not found** explains how to install it. Open **Settings | Tools | RemMap** to set the path to the remmap executable. IDEs started from the desktop often have a short PATH, so the plugin also looks in `~/.local/bin`, `/opt/homebrew/bin`, `/usr/local/bin`, and `/usr/bin`.

## Features

- Annotates the current file when it is opened and as it is edited, including unsaved changes.
- **Tools | RemMap | Scan Project** scans the whole project in one pass and lists the findings in the **RemMap** tool window. Double-click a finding, or press Enter, to open its file and line.
- **Tools | RemMap | Scan Current File** scans the file in the active editor.
- **Code | Inspect Code** reports remmap findings in batch inspection results (inspection **RemMap security findings**).
- Findings use the flagship rule IDs (for example `INF002`, `SKL003`, `MCP001`, `OPT001`) and link to the matching rule page on [remmap.com/tools](https://remmap.com/tools).
- Hover over a finding to see the rule title, details, remediation, and OWASP / MITRE ATLAS / CWE mappings.
- Severity mapping: critical and high are shown as errors, medium as warnings, and low and info as weak warnings.
- With remmap 0.26.0, the default project scan reports security findings. Add optimization to the Modules setting to include AI optimization findings, including MCP tool-schema and context-budget checks and deterministic workload offloading.
- Live rulepacks can be synced by the CLI (`remmap packs`) and are used by subsequent scans.
- The CLI can emit OCSF 1.3.0, SARIF, GitLab Code Quality, HTML, and pull-request comment formats for CI. The plugin displays the same findings in the IDE.

Run `remmap rules` to list every rule the CLI knows.

## Modules

remmap 0.26.0 ships 912 rules across 11 modules:

| Module | Focus |
| --- | --- |
| `ai-security` | MCP, MCP OAuth/headers/conformance/drift, AI skills, hooks, A2A agent cards, LLM gateways, runtime guardrails, ML models, and agent traces |
| `optimization` | AI optimization: MCP bloat, context budgets, prompt caching, runtime caps, RAG efficiency, and deterministic workload offloading |
| `finops` | LLM FinOps, prompt-cache analysis, context budgets, agent optimization, and MCP schema minification |
| `redteam` | Offline deterministic AI red-team probes |
| `compliance` | Compliance crosswalk across OWASP Agentic/MCP, NIST AI RMF, SOC 2, ISO 27001, EU AI Act, and EU CRA |
| `infra` | Cloud IAM, Kubernetes, Terraform/CloudFormation/Helm, CI/CD pipelines, Docker/Compose, OpenAPI specs, and Snowflake posture |
| `network` | Router, switch, firewall, BGP, DNS, TLS, DMARC, and RPKI auditing |
| `supply-chain` | CycloneDX/SPDX SBOM validation, cryptographic hashes, SPDX license expressions, and transitive copyleft |
| `deps` | Dependency and package supply-chain security |
| `secrets` | Git-history secret leak detection with redacted output |
| `runtime` | Runtime agent process watch, doctor posture checks, and local daemon monitoring |

## Installation

Download the latest plugin zip from [GitHub Releases](https://github.com/remmapai/remmap-jetbrains/releases), then in the IDE open **Settings | Plugins**, click the gear icon, choose **Install Plugin from Disk...**, and select the zip.

## Configuration

Settings are under **Settings | Tools | RemMap**.

| Setting | Default | Description |
| --- | --- | --- |
| Enable inline RemMap annotations | on | Enable inline RemMap annotations from the remmap CLI. |
| remmap CLI path | `remmap` | Path to the remmap CLI executable (0.26.0 or newer recommended). Leave as `remmap` to search PATH and common install locations. |
| Disabled rules | empty | Comma-separated flagship rule IDs to hide, for example `INF001, SKL003`. |
| Modules | empty | Comma-separated flagship modules to enable: `ai-security`, `optimization`, `finops`, `redteam`, `compliance`, `infra`, `network`, `supply-chain`, `deps`, `secrets`, `runtime`. Requires remmap 0.14.0 or newer; `optimization` requires a release that includes the AI optimization module. |
| Disabled modules | empty | Comma-separated flagship modules to disable. Requires remmap 0.14.0 or newer. |
| Profile | empty | Named module preset: `agent`, `enterprise`, `network`, or `full`. Requires remmap 0.14.0 or newer. |

## Development & Testing

Requires JDK 21.

```bash
./gradlew test
./gradlew buildPlugin
./gradlew verifyPlugin
./gradlew runIde
```

The plugin zip is written to `build/distributions/`.

## Links

- remmap CLI: [https://github.com/remmapai/remmap](https://github.com/remmapai/remmap)
- Website & Tool Catalog: [https://remmap.com/tools](https://remmap.com/tools)
- VS Code / Open VSX extension: [https://github.com/remmapai/remmap-vscode](https://github.com/remmapai/remmap-vscode)
- GitLab CI/CD component: [https://gitlab.com/explore/catalog/remmapai/remmap](https://gitlab.com/explore/catalog/remmapai/remmap)
- Security & Contact: [contact@remmap.com](mailto:contact@remmap.com)
- License: [MIT](LICENSE)
