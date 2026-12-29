# RemMap for JetBrains IDEs

[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

Inline security annotations and a findings tool window for AI agents, MCP configs, agent skills, GitHub Actions workflows, Dockerfiles, Kubernetes, Terraform, Snowflake, OpenAPI, network configs, and more. The plugin runs the **remmap CLI** installed on your machine and shows its findings in the editor, so the IDE always reports the same rule IDs and results as `remmap scan` on the command line and in CI.

Everything runs locally. The plugin makes no network requests and collects no telemetry.

## Requirements

- IntelliJ IDEA and other IntelliJ-based IDEs, version 2025.1 or newer (build 251 up to 263.*).
- The [remmap CLI](https://github.com/remmapai/remmap) 0.4.0 or newer on your machine. For example:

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
- Findings use the flagship rule IDs (for example `INF002`, `SKL003`, `MCP001`) and link to the matching rule page on [remmap.com/tools](https://remmap.com/tools).
- Hover over a finding to see the rule title, details, remediation, and OWASP / MITRE ATLAS / CWE mappings.
- Severity mapping: critical and high are shown as errors, medium as warnings, and low and info as weak warnings.

Run `remmap rules` to list every rule the CLI knows.

## Installation

Download the latest plugin zip from [GitHub Releases](https://github.com/remmapai/remmap-jetbrains/releases), then in the IDE open **Settings | Plugins**, click the gear icon, choose **Install Plugin from Disk...**, and select the zip.

## Configuration

Settings are under **Settings | Tools | RemMap**.

| Setting | Default | Description |
| --- | --- | --- |
| Enable inline RemMap annotations | on | Enable inline RemMap annotations from the remmap CLI. |
| remmap CLI path | `remmap` | Path to the remmap CLI executable (0.4.0 or newer). Leave as `remmap` to search PATH and common install locations. |
| Disabled rules | empty | Comma-separated flagship rule IDs to hide, for example `INF001, SKL003`. |
| Modules | empty | Comma-separated flagship modules to enable: `ai-security`, `finops`, `redteam`, `compliance`, `infra`, `network`, `supply-chain`, `deps`, `secrets`, `runtime`. Requires remmap 0.14.0 or newer. |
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
- Security & Contact: [contact@remmap.com](mailto:contact@remmap.com)
- License: [MIT](LICENSE)
