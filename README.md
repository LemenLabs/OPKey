# OPKey — Minecraft 1.19.2 (Fabric / Quilt)

Server-side mod. Clients do not need to install it.

## Command

`/ghostkey <password>`

The command is available to players regardless of current OP status or gamemode. The configured password is `Hadopelagic`. A successful check grants the executing player permanent vanilla operator status (level 4).

## Build

Requires JDK 17 and Gradle 8.1.1 or compatible Gradle 8.x:

```sh
gradle build --no-daemon
```

Output: `build/libs/opkey-1.0.1.jar`.

## Security

The password is deliberately hardcoded as requested. It is recoverable from the public source and can be extracted from the compiled JAR. Anyone who knows it can grant themselves OP. Install only on a server whose owner explicitly wants this feature, and do not publish the JAR/source if the password must remain private.
