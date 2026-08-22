# Missile Program 0.1.1 verification (unreleased)

Built from the working tree on 2026-08-22; not yet tagged, released or in the manifest.

- Change: the missile is the LGM-30G Minuteman III mesh (the artist's OBJ + MTL, 6,480 triangles,
  24 parts, real scale at 18 blocks) in place of the cube model, plus three fixes the real model
  exposed: a mirrored heading (every shot off the ±z axis flew tail-first), the view entity left
  lying in every crater, and vanilla's 64-block render cutoff sized from the 0.6-block hitbox.
- `./gradlew build runGametest`: PASS on Java 25, four consecutive runs; all 26 screenshots read
  after each.
- Model board: five frames — elevations 90/40/0/−60 flying +z, and elevation 0 flying east from a
  north-facing camera — the nose leads in every one, and the battery asserts the mesh (not the
  cube fallback) is what it photographed.
- Guided Mini/rail integration shot: 260-block commanded range; impact miss 3.3 blocks commanded
  and 1.7 from the dispersed aim point, identical in all four runs (nothing in the flight changed).
- Flight frames, photographed from the side: the Minuteman climbing east in profile with the nose
  leading and the trail behind it; the impact frame shows the crater with no missile lying in it.
- Warhead ladder re-anchored to ten TNT blocks at the lowest tier (Hornet 285 hearts / 12 / 6,
  rungs above keep their ratios). Falloff re-measured for all five tiers on the headless dev
  server through `DamageProbe`; every tier reaches zero at its stated radius. Crater profiles for
  the two tiers whose radius changed are not re-measured.
- Blast cover bug found and fixed: a Hornet detonated with its centre one block inside stone
  measured 0 hearts at every distance (rays cast from inside the ground). Now: full centre damage
  with no cover check inside the crater radius, rays cast from the first open block above the
  impact, and the buried shot measures identically to the open-air one. Falloff re-measured for
  all five tiers with the crater plateau.
- Silo/pad structure messages reworded to name a direction; build requirement added to the item
  tooltips; `tools/devserver.sh` now waits for the server's "Done" line instead of a fixed sleep.
- Not released: no tag, no manifest change, `tools/postship-check.sh` not run.

# Missile Program 0.1.0 verification

Verified from release commit `fda2d32b562fef54d42198b85caa1c36689156f4` on 2026-08-18.

- `./gradlew clean test build runGametest`: PASS on Java 25.
- Guided Mini/rail integration shot: 260-block commanded range to the real superflat surface;
  impact miss 3.3 blocks commanded and 1.7 blocks from the dispersed aim point. The client test
  fails if no impact is recorded or the commanded miss exceeds 10 blocks.
- Visual inspection: the missile model, powered smoke/flame trail, launch-pad screen, centrifuge
  screen, content board, and receiving-end crater all rendered correctly.
- Dedicated Fabric server: booted with Kinetics 0.1.5, executed `missileprogram content`, stopped
  cleanly, and logged no errors.
- Release: <https://github.com/lilkuzco-dev/missile-program/releases/tag/v0.1.0>
- Release asset SHA-512:
  `291b71b58a026cf9448ac243043cc4ac2bf090c6723fb436011b0a1e921aa769e9f0b2cfc327f24f8392cb6a45e25eb0e1ca1dd2eb2da54882b58ef0a655c060`
- The downloaded GitHub asset was byte-for-byte identical to the clean local build.
- Root manifest commit: `a3d939a`.
- `tools/postship-check.sh`: PASS; 55 client mods plus 107 bundled dependencies, exact direct-URL
  hashes, dependency compatibility, and zero-change convergence.
- Client mods backup:
  `/Users/jessehagy/Library/Application Support/minecraft/mods-backup-20260818-193903`

No live dedicated server was deployed.
