# Sable Games 2.0.0 port audit

OpenMink's embedded game runtime is based on Sable Games tag `v2.0.0`, commit
`da13002913cd4a7ab9733401e0bb36c9ccdbd63b`. The authoritative machine-readable pin is
`/sablegames-source.properties`.

## Imported

- Updated shared game/runtime source and its upstream unit tests.
- Bitter Melons (`io.github.aimindseye.sablegames.melons` in the standalone distribution),
  including its JBox2D physics dependency and project-owned art.
- Gravel & Gears (`io.github.aimindseye.sablegames.gravelgears` in the standalone distribution),
  including its project-owned art and course data.
- Revised Bricks, 2048, input-feel, controls, layout, board/card-game, and shared shell behavior.
- Sable's new trackpad pacing/input-feel support, adapted to OpenMink's per-game activity host.

## OpenMink-owned boundaries retained

- The standalone `GamesApplication` and `MainActivity` wrappers are not embedded.
- Every top-level game keeps a distinct launcher component, task affinity, Recents entry, and
  resizable/multi-instance declaration.
- External/build-your-own console games remain disabled in the embedded launcher.
- Existing Mink arcade-badge and task artwork remains in place. Only games new to 2.0.0 adopt
  their upstream icons and art.
- The collection remains named **Tilt Games** in OpenMink.
- OpenMink's Android 26-compatible system-bar adapter remains in `sable-design`.
- The Scaffold lifecycle observer uses OpenMink's existing Activity Compose compatibility path rather
  than raising the dependency level for the entire launcher.

## Notices

The retained Sable, LuaJ, Phosphor, rustmix-wave, racing-car, and track-tile notices remain intact.
The JBox2D BSD-2-Clause dependency and the ownership of the new games' art are added to both the
source notice and the in-app notice asset.

## Automated verification

- Sable runtime unit tests: 178 passed.
- Sable console unit tests: 41 passed.
- OpenMink app unit tests: 578 passed.
- Runtime and console Android lint: completed with no errors.
- OpenMink debug APK assembly: completed.
- The merged debug manifest contains distinct Bitter Melons and Gravel & Gears activities and task
  affinities.

The user accepted general real-device gameplay on 2026-11-29. That acceptance does not separately
claim exhaustive Recents, split-screen, hardware-keyboard, tilt, or compact-screen coverage.
