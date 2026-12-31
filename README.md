# jgit-config-wicket
Reusable Apache Wicket panels for Git-backed configuration management. A library, not a server. Depends on dev.geoverse:jgit-config:0.3.0-SNAPSHOT.

## Build
Install the companion jgit-config source first (`mvn clean install`), then run `mvn clean verify` here. The integration baseline is Java 17 and Wicket 10.12.0. Release acceptance uses vanilla GeoServer 3.0.3 (Wicket 10.13.0) and Cloud 3.1.0-SNAPSHOT (Wicket 10.12.0). Override `-Dwicket.version=...` only when testing another explicitly supported host. Wicket and Jakarta Servlet are provided by the host.

The build enforces at least 85% line and branch coverage with JaCoCo. Repository-local
commands are available through `make test`, `make coverage`, `make verify`, and
`make clean`. The HTML report is generated at `target/site/jacoco/index.html`.

CI installs the companion core at the immutable `JGIT_CONFIG_REF` commit in
`.github/workflows/ci.yml`, rather than the core's default branch. Use that
revision for a matching local build and update the pin deliberately when adopting
new core APIs. This keeps coordinated development branches reproducible.

## Embed
`ConfigurationReviewPanel`, also embedded in the history panel, validates pending
changes and compares two immutable saved versions through Ajax. It preserves
selection, groups paths using host descriptions, escapes preview output and
omits binary/unsupported text. The host's `canPreviewFile` is independent of raw
blob access. GeoServer keeps unrestricted historical reads/diffs disabled.
`SnapshotDownload` authorizes and revalidates on every download request; its ZIP
contains no repository metadata. Warnings and blockers are displayed separately.

```java
add(new ConfigurationHistoryPanel("history", host));
add(new ConfigurationManagerPanel("gitconfig", host));
```
`ConfigurationHistoryPanel` is the user-oriented view for pending changes, saved versions, safe discard and non-destructive restoration. `ConfigurationManagerPanel` retains technical operations for advanced diagnostics. Implement ConfigHost with host authorization, repository factory, identity, lifecycle and optional domain-specific path descriptions. Individual panels can be embedded separately. No GeoServer, Spring, HTTP server or REST dependencies.

Hosts may override `restore`, `checkout`, `activateBranch` and remote update to dispatch a complete activation transaction outside the Wicket request. `activationPending()` distinguishes queued work from completed activation; the host page must display progress and eventual verification/recovery status. The default implementations remain synchronous. No repository, credential or host service is serialized into a page.

WicketTester covers rendering and the user mutation flows. See docs for integration and security constraints.

Embed `SynchronizationPanel` alongside the history panel for optional remote synchronization. Hosts implement
`configuredRemote` and `prepareRemote` and authorize `FETCH`, `PUBLISH` and
`UPDATE` separately. Default methods delegate all Git operations to the core
and close operation credentials. Configure these permissions explicitly when
migrating an existing host that previously supported only `REMOTE`.
The panel preserves the history selection when submitting its forms and never
accepts a destination URL or secret from the browser. Status uses last-observed
tracking refs; remote checks are explicit.

## Security and Operational Considerations

The host supplies fresh credentials for each remote operation. Remote panels
close those credentials on both success and failure; credentials must never be
stored in a page model or in a serializable host implementation.

- Never commit passwords, credentials, tokens, private keys, or sensitive personal data to Git.
- Restrict access to configuration repositories and their history.
- Use trusted and appropriately secured remote Git repositories.
- Review configuration files before publishing or synchronizing repositories.
- Deleting a file from the current configuration does not remove it from Git history.
- Review the [security policy](SECURITY.md), [privacy information](PRIVACY.md), [support policy](SUPPORT.md), and [disclaimer](DISCLAIMER.md).

This software is provided "as is", without warranties or guarantees, subject to the terms of the Apache License 2.0. Users are responsible for evaluating its suitability, security, configuration, deployment, and regulatory compliance.

This software is not designed, tested, or certified for safety-critical or mission-critical applications.

To the extent permitted by applicable law, the authors and maintainers assume no liability for damages resulting from the use, misuse, modification, or integration of this software into other systems.
