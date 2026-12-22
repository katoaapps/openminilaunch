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

## Update checklist

When refreshing the embedded Sable modules:

1. Keep `SableGames.catalog` as the only game list consumed by OpenMink surfaces. Every stable game
   ID must appear exactly once.
2. Preserve the `internal:sable-game:<id>` launcher route. Do not import standalone package or
   Activity identities into folders, Magic Box, Quick Apps, or All Apps.
3. Keep `LauncherAppRepository`'s embedded-component filter for `org.sableos.games.*`. The Sable
   task Activities may remain launcher-capable for independent Android tasks and Recents, but task
   Activities published by another installed Mink host must not be rediscovered beside OpenMink's
   canonical catalog targets.
4. Run `LauncherAppRepositoryTest` and `SableGamesTest`. Then test All Apps with another Mink host
   installed and confirm that every catalog game appears once while standalone non-embedded apps
   remain discoverable.

This boundary prevents a Sable source refresh from reintroducing duplicate game tiles when a device
contains OpenMink alongside PlayMink, release/debug variants, or another app embedding the modules.
