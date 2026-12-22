# GhostKey (Minecraft 1.19.2, Fabric / Quilt)

GhostKey is a server-side password-authenticated OP-granting mod. Players do not need the mod on their clients.

## Behaviour

- `/ghostkey <password>` is available to all players, independent of gamemode and current OP status.
- A correct password grants **the player running the command** permanent vanilla operator status (level 4).
- The password is not embedded in source code or the compiled JAR.
- The first server start creates `config/ghostkey.properties` and prints a randomly generated initial password to the server log/console.
- The stored credential is a salted PBKDF2-HMAC-SHA256 verifier. The plaintext password is not written to the config.
- The server owner can rotate the password from the server console with `ghostkey-password <newPassword>` (minimum 12 characters).

## Build

Requirements: JDK 17 and Gradle 8.x (the Fabric Loom 1.3 plugin may require a compatible Gradle version).

```sh
gradle build
```

The mod JAR is produced in `build/libs/ghostkey-1.0.0.jar`.

## Install

1. Put the built JAR in the server's `mods` directory.
2. Ensure Fabric API for Minecraft 1.19.2 is installed.
3. Start the server.
4. Copy the one-time generated password from the server console/log and share it only with intended operators.
5. Rotate it when desired using `ghostkey-password <newPassword>` in the server console.

## Security notes

This mod deliberately creates an alternate route to permanent OP. Install it only on a server whose owner has explicitly chosen to enable that feature. Anyone who knows the shared password can grant themselves OP. Restrict access to server logs and console, use a long unique password, and rotate it if exposed. The command argument may appear in a player's client command history, so players should avoid sharing screenshots or logs containing it.

The initial password is printed once at startup because the server owner needs a way to retrieve it without already having OP. Anyone with access to server logs may see it.
