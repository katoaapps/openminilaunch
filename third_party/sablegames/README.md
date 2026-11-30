# Embedded Sable Games

OpenMink embeds the reusable modules from [Sable Games](https://github.com/aimindseye/sablegames):

- `sable-design`
- `sable-games-runtime`
- `sable-games-console`

The source is Apache-2.0. See `LICENSE`, `NOTICE`, and `THIRD_PARTY_NOTICES.md` in this directory.

## OpenMink adaptations

OpenMink changed the Gradle module names and build files to match its dependency catalog and Android configuration. The reusable game source is pinned to Sable Games `v2.0.0`; OpenMink adds its own per-game Android task hosts, launcher adapter, discovery UI, and game-folder presentation around it. Existing Mink arcade-badge artwork remains launcher-owned, while the two games introduced in 2.0.0 use their upstream artwork.

OpenMink configures the console as a closed bundled library. The standalone Sable Games Console can
load Lua games from a user-selected folder; that capability is disabled in the embedded launcher.

The exact imported tag and commit are recorded in `/sablegames-source.properties`. OpenMink intentionally keeps the launcher name **Tilt Games**, its Android 26-compatible system-bar host, and the closed embedded-console policy rather than adopting the standalone app wrappers.
