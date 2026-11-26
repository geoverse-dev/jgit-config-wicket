# jgit-config-wicket
Reusable Apache Wicket panels for Git-backed configuration management. A library, not a server. Depends on dev.geoverse:jgit-config:0.1.0-SNAPSHOT.

## Build
Install the companion jgit-config source first (`mvn clean install`), then run `mvn clean verify` here. The integration baseline is Java 17 and Wicket 10.11.0, matching GeoServer 3.0.2. Override `-Dwicket.version=...` only when testing another explicitly supported host. Wicket and Jakarta Servlet are provided by the host.

## Embed
```java
add(new ConfigurationManagerPanel("gitconfig", host));
```
Host markup: `<div wicket:id="gitconfig"></div>`. Implement ConfigHost with host authorization, repository factory, identity and lifecycle. Individual panels can be embedded separately. No GeoServer, Spring, HTTP server or REST dependencies.

This kickoff uses compact operation forms rather than polished tables or diff viewers. See docs for integration and security constraints. Compilation and runtime verification are pending.
