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
