# MISSILE_PROGRAM.md

A ballistic missile program for Fabric / Minecraft 26.2. Uranium and plutonium refining, five
warhead tiers, three launchers, and flight integrated entirely by `lilkuzco_kinetics`.

**Every number in the tables below was measured on a running server, not taken from the design.**
Where a measurement disagrees with intent, the measurement is what is printed, and the disagreement
is stated.

---

## What this mod is, and is not

It is a **game-balance system**. Warhead power is expressed as blast radius, damage falloff,
terrain destruction and a lingering debuff field — tuned numbers, chosen because they felt right in
a playtest. There is no yield, no assembly, no enrichment and no staging logic anywhere in it, and
the crafting chain is readable end to end as "combine refined materials, a casing, and time".

The contrast with kinetics is deliberate and worth stating. Kinetics is scrupulously real: it
audits every constant against its published value, because it decides whether a thing flies.
This mod decides how much fun a thing is when it lands, and it should be honest about being tuned.

**It is sub-orbital by construction.** Orbital weapons are sealed by ruling in
`aerospace/lilkuzco_cosmos/ORBITAL-ARMS.md` — no platform, no impactor, not even the event
contract. Nothing here uses `Mission.LAUNCH`, nothing touches the orbital registry, and the tallest
profile in the ladder apogees below the Kármán line. A missile here goes up and comes down.

---

## File map

```
src/main/java/dev/lilkuzco/missileprogram/
├── MissileProgram.java              entrypoint; refuses to start on a kinetics missing constants
├── MissileProgramBlocks/Items/…     registration, one file each
├── MissileProgramTab.java           single source of truth for "everything you can hold"
├── material/
│   ├── CentrifugeBlock/BlockEntity  uranium -> plutonium + depleted uranium, epoch-recomputed
│   └── CentrifugeMenu.java
├── warhead/
│   ├── Warhead.java                 THE TUNING TABLE. Five tiers, nothing but numbers
│   ├── WarheadItem.java             tooltips printed from the record, so they cannot drift
│   ├── AreaStrike.java              the blast: entities first, denial zone, then the crater
│   ├── BlastQueue.java              craters dug over many ticks on END_SERVER_TICK
│   ├── FalloutState.java            zones as SavedData with absolute expiry times
│   └── FalloutManager.java          applies and expires them on the server tick
├── missile/
│   ├── LauncherClass.java           PAD / RAIL / SILO: boosters, tier gates, guidance
│   ├── MissileSpec.java             builds the kinetics Profile; fuels for the shot
│   ├── FiringSolver.java            asks kinetics' own integrator how to throw it
│   ├── LaunchTracker.java           owns every missile in the air. Server tick only
│   └── MissileEntity.java           a VIEW. No trajectory, no impact, no decisions
├── launcher/
│   ├── LauncherCore.java            arm/evaluate/fire, shared by block and vehicle
│   ├── LauncherHost.java            the three things a launcher must be
│   ├── LauncherBlock/BlockEntity    pad and silo
│   ├── LauncherStructure.java       the apron and the shaft
│   ├── RailLauncherEntity.java      the mobile launcher, same LauncherCore
│   └── MissileProgramNet.java       server-authoritative control payloads
├── worldgen/ MissileProgramWorldgen.java
├── command/  MissileProgramCommands.java   the verification harness
└── datagen/  recipes, loot, tags, lang, ore worldgen

src/client/java/…/client/     screens, the renderer, the render battery
src/client/java/…/client/mesh/ the OBJ/MTL loader that draws the Minuteman
tools/gen-textures.py         every texture, computed; --check verifies the tree matches
tools/devserver.sh            scripted headless server runs
```

---

## Warhead stat table — measured

**The anchor (ruled 2026-08-22): the lowest tier is ten times the damage of a TNT block.** A TNT
block (explosion power 4) does 28.5 hearts at the centre in 26.2's `ServerExplosion`, falls to
zero at 8 blocks and digs about a 4-block crater. The Hornet does 285 hearts, reaches 12 and digs
6 — past TNT on every axis, so the weakest missile is never a smaller hole than the block it is
measured against — and every rung above keeps the ratio it had before the anchor moved (×2, ×3.5,
×5.5, ×8 on the centre figure). Nothing else about a tier changed: fire, fallout, launcher class
and payload mass are as they were.

Damage is measured as the amount reaching each subject — `DamageProbe`, on Fabric's `ALLOW_DAMAGE`
hook: after exposure, before armour — read in the same tick the blast resolved. It used to be read
as health lost and cannot be any more: vanilla caps `MAX_HEALTH` at 1,024, which is 512 hearts,
and every tier above the Hornet now kills a subject outright. (The first re-measurement asked for
100,000 HP, was silently clamped, and printed one constant at every distance of every tier.)
Craters are measured as the air fraction of each integer shell after detonating into solid
deepslate. Both commands ship: `/missileprogram damagetest` and `/missileprogram measure`.

| Tier | Blast r | Crater r | Centre dmg | Fallout | Payload |
|---|---|---|---|---|---|
| *vanilla TNT, for scale* | 8 | ~4 | 28.5 hearts | — | — |
| **Hornet** (Conventional I) | 12 | 6 | 285 hearts | — | 40 kg |
| **Breaker** (Conventional II) | 18 | 10 | 570 hearts | — | 90 kg |
| **Mini** (Heavy I) | 26 | 16 | 1,000 hearts | 8 blocks / 120 s | 160 kg |
| **Tactical** (Heavy II) | 40 | 26 | 1,570 hearts | 18 blocks / 300 s | 260 kg |
| **Mass Destruction** (Heavy III) | 60 | 40 | 2,280 hearts | 32 blocks / 600 s | 400 kg |

**Observed damage falloff**, hearts by distance (measured 2026-08-22, after the crater plateau):

| Tier | 0 m | 2 m | 5 m | 8 m | 12 m | 16 m | 20 m | 25 m | 30 m | 40 m | 50 m |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Hornet | 285 | 285 | 285 | 187 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| Breaker | 570 | 570 | 570 | 570 | 400 | 106 | 0 | 0 | 0 | 0 | 0 |
| Mini | 1,000 | 1,000 | 1,000 | 1,000 | 1,000 | 996 | 486 | 39 | 0 | 0 | 0 |
| Tactical | 1,570 | 1,570 | 1,570 | 1,570 | 1,570 | 1,570 | 1,570 | 1,570 | 946 | 0 | 0 |
| Mass Destruction | 2,280 | 2,280 | 2,280 | 2,280 | 2,280 | 2,280 | 2,280 | 2,280 | 2,280 | 2,278 | 0 |

Every tier reaches exactly zero at its stated blast radius, which is the point of the falloff
being `(1 − d/R)^k` rather than an inverse square: a player who reads "26 blocks" on a tooltip and
stands at 27 takes nothing.

**The crater is the full-damage core.** Ruled 2026-08-22 after NPCs walked out of Mass
Destruction strikes. Inside the crater radius the centre figure applies to everything, with no
cover check, because that cover is removed by the same strike; falloff runs from the crater's edge
to the blast radius. Outside the crater, three rays from the impact point decide exposure — and
they now start from the first open block *above* the impact point, not from inside the ground. A
kinetics impact is reported where the body met the terrain, which can be a block under the
surface, and rays cast from inside dirt hit the dirt. Measured the same day, before the fix: a
Hornet with its centre one block inside a stone slab did **0 hearts at every distance, including
the subject standing at the centre**. That is precisely what players saw as NPCs surviving direct
hits. After the fix the buried shot reads identically to the open-air one (285 / 285 / 285 / 187 /
0), and the old 2–3% centre loss to the exposure raycast is gone with it.

For a player: full netherite with Protection IV stops about 96% of blast damage, so the Hornet's
285 hearts at the centre is still 11 — lethal. Armour buys distance, not survival at the centre,
which is what "ten TNT blocks" was asked to mean.

**Observed crater profiles** (air fraction by shell, detonated into solid rock). Measured at the
0.1.0 radii; only the Mass Destruction crater is unchanged since. The Hornet (3.5 → 6) and Mini
(14 → 16) have **not** been re-profiled — the shape is the same `BlastQueue` code at a larger
radius, but the rows below are not measurements of the current numbers:

| Tier | Fully cleared to | Ragged edge | Zero at |
|---|---|---|---|
| Hornet *(at crater r 3.5)* | shell 2 | 3 | 4 |
| Mini *(at crater r 14)* | shell 9 | 12–13 | 14 |
| Mass Destruction | shell 17 | 33–39 | 40 |

Bedrock survives every tier — blast resistance ≥ 100 is skipped.

---

## Resource and time cost per tier

The heavy rungs **consume the rung below them**, so a Mass Destruction warhead contains a Tactical,
which contains a Mini. Its true cost is the whole chain and its true gate is centrifuge time.

One centrifuge cycle is **4 uranium ingots + 1 redstone → 1 plutonium + 2 depleted uranium, in 60
seconds**.

| Tier | Direct recipe | Total uranium ore | Centrifuge time |
|---|---|---|---|
| Hornet | 3 gunpowder, 2 sand, 1 iron, 1 casing | 0 | — |
| Breaker | 3 TNT, 3 gunpowder, 2 depleted, 1 casing | ~4 (for the depleted) | 1 min |
| Mini | 4 uranium, 4 depleted, 1 casing | 8 | 2 min |
| Tactical | 4 plutonium, 4 uranium, 1 Mini | **28** | **6 min** |
| Mass Destruction | 4 plutonium, 4 uranium, 1 Tactical | **48** | **10 min** |

Uranium ore drops 1 raw each and smelts 1:1, so "48 ore" is 48 blocks mined.

**Measured ore density: 0.90 blocks per chunk** across 210 generated chunks (y −63..13, 185 of 190
in deepslate). So a Mass Destruction warhead is on the order of **50 chunks of thorough deep
mining plus ten minutes of centrifuge**, before the missile body and the silo it has to be fired
from. The first tuning pass generated 7.95 per chunk, which is gold-tier abundance and made the top
tier an afternoon.

---

## Launchers

| | Launch Pad | Rail Launcher | Missile Silo |
|---|---|---|---|
| Structure | 3×3 reinforced concrete directly **under** the pad | none — rides rails | shaft straight **down** under the silo: 8 air blocks, each ringed by 8 reinforced concrete (64) |
| Booster | none | 120 kg | 340 kg |
| Max warhead | Mini | Tactical | **all** |
| Guidance slot | no | yes | yes |
| Countdown | 10 s, abortable | 10 s, abortable | 10 s, abortable |

Every launcher also needs 5 air blocks straight **up** from it. The silo's shaft is the thing
people miss: nothing beside the silo matters, it is the column *beneath* it — dig 8 down from the
block the silo sits on, and line every level of that hole with reinforced concrete on all eight
sides (64 blocks), leaving the centre open. The terminal says which of these is missing and in
which direction.

Both recipes are cheap and neither will fire without what has to be built around it. Pricing a
launcher by what you build rather than what you craft is what makes a silo an installation rather
than an item you happen to own.

The **boosters differ in total impulse, not thrust**. All three lift off in the same
thrust-to-weight band; what a bigger booster buys is a longer burn. This was not the first design —
see "the silo that could not shoot straight" below.

---

## Accuracy — measured

Miss distance from the **commanded** target (not the dispersed aim point).

| Shot | Range | Miss | Error |
|---|---|---|---|
| Pad, Hornet, guided | 300 | 13.2 | 4.4% |
| Rail, Hornet, guided | 800 | 12.6 | 1.6% |
| Silo, Hornet, guided | 800 | 9.1 | 1.1% |
| Silo, Hornet, guided | 1500 | 2.5 | 0.2% |
| Rail, Tactical, guided | 700 | 58.4 | 8.3% |
| Silo, Mass Destruction, guided | 600 | 39.5 | 6.6% |

**Guided against unguided**, five shots each, rail launcher at 800 blocks:

| | Misses | Mean |
|---|---|---|
| Guided (guidance computer fitted) | 2.5, 1.6, 4.7, 4.8, 14.7 | **5.7** |
| Unguided | 13.4, 7.8, 22.8, 6.8, 19.8 | **14.1** |

Both fly `Mission.GUIDED`; the whole difference is how early the seeker can see anything — 500 m
against 150 m — and the CEP the aim point is dispersed by, 2 blocks against 22. The guided missile
has a third of a kilometre to correct. The unguided one is committed to whatever arc the boost gave
it and only begins correcting in the last second, by which point a bad arc cannot be fixed.

**Known limitation: heavy warheads land about 7% short.** The bias is consistent and is documented
rather than fitted — two data points with a 2-block CEP and variable terrain height under them do
not support a mass curve. Aim long with a Tactical or Mass Destruction warhead, or let the blast
radius cover it.

---

## How flight works, and four bugs that looked like other bugs

Nothing here computes a trajectory. `FiringSolver` binary-searches a launch speed against
`BallisticSolver.simulate` — kinetics flying the shot headlessly through the same atmosphere, drag
polar and compressibility model the live flight will use — and `MissileSpec` then fuels the missile
for exactly that speed. Everything after ignition belongs to the kinetics service.

Each of these was found by measuring, and each presented as something else:

1. **Twenty kilometres.** Full tanks buy 487 m/s, a vacuum ballistic range of ~24 km. A missile
   aimed 400 blocks away impacted at 20,602. Every symptom pointed at guidance; none of them were
   guidance. Fixed by fuelling for the shot.

2. **A fudge factor that could not work.** Estimating range as `v²/g` times a measured drag
   efficiency of 0.70 was accurate at 1,500 blocks and 155 short at 200. One constant cannot
   describe a loss that depends on how much of the flight happens in dense air, and kinetics'
   scale height is 55 m. Replaced by asking kinetics to fly it.

3. **The boresight limit.** `guidance.boresight_align_limit_deg` is 45, and a ground target sits at
   a line of sight of about zero — so launching at 45° put every shot exactly on the limit and
   triggered a velocity-to-be-gained alignment turn that thrust the vertical component straight
   back out of the arc. Launch elevation is now 40°.

4. **The silo that could not shoot straight.** With everything else fixed, the silo alone landed
   25% short while the pad and rail launcher were within 10%. Its 60 kN booster put it at a
   thrust-to-weight of 24 against the pad's 16: it reached burnout speed while still deep in dense
   air, and the firing solution models a gun that is already at speed. Attempting to model this as
   *gravity* loss made it worse, which is the tell — the silo had the shortest burn of the three.
   Fixed by sizing the boosters for equal thrust-to-weight, after which one measured
   `BOOST_EFFICIENCY` of 0.88 covers all three.

---

## Rules this mod is built around

**Nothing that must keep progressing hangs off an entity or block-entity tick** (CLAUDE.md rule 7).
The flight lives in `LaunchTracker` on `END_SERVER_TICK`; the missile entity is a view whose
`tick()` is empty. Craters are dug by `BlastQueue` on the server tick. Fallout zones are `SavedData`
holding **absolute expiry times**, so a zone expires correctly across restarts and unloaded chunks.
The centrifuge is **epoch-recomputed** rather than accumulated: it stores when the run started, so
an hour left alone is an hour of work done.

The two exceptions are deliberate. The launcher countdowns run on their own ticks, because a
countdown that pauses when nobody is nearby is a launcher waiting for its operator, not a bug.

**Nothing that draws ships unlooked-at** (rule 9). `./gradlew runGametest` writes 26 screenshots to
`build/run-gametest/screenshots/` — every block, every item, the missile model at four elevations
and flying east,
both screens, and a live launch photographed from ignition to impact. That last one is also the
client smoke test: a full launch-to-impact cycle with the renderer, the particle trail and the
blast all running on a real client. The command targets the actual superflat surface rather than a
point in the air, and the test reads the authoritative impact back from `LaunchTracker`: no impact
or a miss over 10 blocks fails the run.

Reading them found five things nothing headless could:

- a model board that photographed the missile end-on and proved nothing about orientation;
- a terminal that clipped its own "Target" label to "Tar" under an edit box;
- two screens whose player-inventory slots were invisible outlines;
- an inventory label written on top of the guidance line;
- **three consecutive flight cameras that photographed empty sky.** Each run reported success and
  wrote its file; nothing but opening the image says otherwise. That is the whole argument for the
  rule in one bug.

---

## The model

Since 0.1.1 the missile is an LGM-30G Minuteman III: 6,480 triangles in 24 parts, shipped as the
artist's `.obj` and `.mtl` unmodified under `assets/missile_program/models/entity/`, with a sidecar
`missile.json` that says how to stand it in the world (`origin` at the base, `scale` 1.0). It is
built in metres and flown at real scale — 18 blocks base to nose — which is the same convention the
aircraft mod's airframes use.

The loader (`client/mesh/ObjLoader`) is deliberately strict. The `.mtl` is **required**: an OBJ's
colours live in a separate file that is easy to lose (this one arrived in a different folder from
its geometry), and a model drawn in flat white with nothing said is the failure that strictness
exists to prevent. `Kd` is read as linear and converted to sRGB, because the exporter that wrote it
also wrote the aircraft GLBs, which are linear by specification and rendered nearly black until
converted. Colour is per part, through a flat white texture, so it lives entirely in the vertex.

The old cube model is still the fallback if the file cannot be loaded, and the render battery
**fails the run** if that is what the model board photographed. The entity is still 0.6 blocks
square: the renderer culls against the mesh's own extent so the missile does not blink out when its
base leaves the frame.

The first battery with the real model found three things the cube had hidden, all fixed in 0.1.1:
the renderer turned the missile by `-heading` where the entity's `atan2(vx, vz)` heading wants
`+heading`, so every shot not along ±z **flew tail-first** — heading 0 is the one heading the sign
cannot touch, and it was the only one the board tested, so the board now also flies one east; the
view entity was never discarded at detonation and lay in every crater; and vanilla's render cutoff
is sized from the 0.6-block hitbox, so the missile blinked out 64 blocks from the camera while
still the size of a building.

---

## Verification commands

```
/missileprogram content                       audit the creative tab against the item registry
/missileprogram survey [chunk_radius]         count uranium ore in generated chunks
/missileprogram detonate <tier> [x y z]       fire a warhead effect with no missile
/missileprogram measure <radius>              air fraction per shell — measures a crater
/missileprogram damagetest <tier>             damage falloff against 1,000 HP subjects
/missileprogram launch <tier> <launcher> <guided|unguided> <x y z>
/missileprogram buildlauncher <pad|silo|rail> <tier> <guidance> <x y z>
/missileprogram showmissile <elevation> [heading]   the model board (heading: 0 is +z, 90 is east)
/missileprogram flights | fallout             what is in the air, what is still contaminated
```

`tools/devserver.sh "cmd" "cmd" …` drives a headless server through them.

---

## Phase 2 — not built

- **Command centre.** One console linking several remote launchers, with a strategic map. Flagged
  in the brief as possible phase 2 and left there.
- **Interception.** kinetics ships `point_defence_intercept` as a committed golden trajectory, and
  the missile is already a kinetics body with a real radar cross-section. A counter-battery
  launcher is genuinely close. The missile entity is deliberately invulnerable today so that
  interception arrives as a designed feature rather than as an accident of the view being shootable.
- **The heavy-warhead range bias.** ~7% short, consistently. Wants more data points across payload
  masses, then either a mass term in `BOOST_EFFICIENCY` or a closed-loop rehearsal of the powered
  ascent.
- **Missile body variants.** One airframe today. A long-range low-payload body and a heavy
  short-range one would give the warhead/range trade a second axis.
- **Rail launcher upgrades.** Rail-based reloading, a hardened variant, a launcher that can fire
  while moving.
- **Fallout that does something to the world**, not only to entities — killing crops, tinting
  grass. Currently the zone is a debuff field and a particle effect.
- **JEI integration for the centrifuge.** Plutonium has no crafting recipe by design, so a recipe
  viewer cannot currently show players where it comes from.
