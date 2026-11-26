# jgit-config-wicket
Reusable Apache Wicket panels for Git-backed configuration management. A library, not a server. Depends on dev.geoverse:jgit-config:0.1.0-SNAPSHOT.

## Build
Install the companion jgit-config source first (`mvn clean install`), then run `mvn clean verify` here. Java 17; Wicket 9.19.0 is a provisional baseline, override with `-Dwicket.version=...` to match the host. Wicket is provided by the host.

## Embed
```java
add(new ConfigurationManagerPanel("gitconfig", host));
```
Host markup: `<div wicket:id="gitconfig"></div>`. Implement ConfigHost with host authorization, repository factory, identity and lifecycle. Individual panels can be embedded separately. No GeoServer, Spring, HTTP server or REST dependencies.

This kickoff uses compact operation forms rather than polished tables or diff viewers. See docs for integration and security constraints. Compilation and runtime verification are pending.
