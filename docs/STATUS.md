# Verification and Known Issues

## Extracted Repository Checks

`tools/verify.ps1` is the reproducible JDK 21 check for this repository. It validates copied-file SHA-256 hashes, text language policy, local documentation links, JSON files, model/texture references, and controller state variants. It compiles and runs the original dependency-free structure test.

Passing this check does not establish that the private host integration compiles in isolation or that all Minecraft behavior is complete. The GitHub workflow runs this same focused check.

The exported repository's check was executed locally with JDK 21 on 2026-12-17 and passed: all 86 copied-file hashes, English-only text, local links, JSON/model/texture references, controller state variants, and the original structural core test. No host GameTests or client launch were performed during this source publication.

## Historical Host Results

The original host was tested on Minecraft 1.21.1, NeoForge 21.1.244, and Java 21 on 2026-12-17.

| Check | Recorded result |
| --- | --- |
| Main, test, and GameTest compilation | Passed |
| Structure rule and capacity policy tests | Passed |
| Latest dedicated-server GameTest run | 138 executed; 137 passed; one pre-existing unrelated failure |
| Multiblock GameTests within that run | All nine passed, including the three-test demo batch |
| Original bilingual resource check | Passed: 50 JSON files, 18 textures, 15 blockstates, 27 keys per language |
| Client visual inspection | Not performed |
| Owner personal testing | Not performed |
| Release packaging | Not performed |

The one host failure was `vanillabarrelupgradekeepsownerticketandcontentsandhonorscancelledplacement`: the old fisherman did not retain its workstation after migration. The host run therefore exited nonzero. Raw host logs are deliberately excluded because they contain unrelated systems and local environment details.

The export omits the Chinese language file, so its expected JSON count is 49 rather than the host's 50. The texture contact sheet is a separate documentation image, not an extra game texture.

## What the Nine Host Tests Cover

- Demo build/check command registration, five hatch roles, twenty casings, visible formed state, and occupied-space refusal.
- Moving a hatch to another allowed position, automatic invalidation after core removal, and automatic recovery after replacement.
- Rejection of the wrong hatch stage and a sixth hatch that violates the casing minimum.
- Basic fixture rotation in all four horizontal directions and casing removal/restoration.
- DP input per-kind slot limit, different component quotas, normal stack limit, input fluid capacity, capability role restrictions, item and energy serialization round trips.
- ZMP input slot allocation and exact 128,000 mB input fluid capacity.
- Cross-hatch item/fluid allocation, unrelated-inventory preservation, and rejection of repeated plan commit.
- Output-full preflight refusal without spending inputs or FE, followed by successful re-preparation after space is restored.
- Preservation of the `required_power` gate.

The unloaded-position preflight is directly covered by the independent structure test's fake world access. This does not amount to a real cross-chunk unload/reload test. The resource round trips use newly constructed storage objects, not independent server restarts.

## Unfinished Work and Risks

| Area | Boundary |
| --- | --- |
| Production runtime | No automatic recipe loop, timed progress, complete-cycle energy accounting, or power-loss resume |
| Actual equipment | No production chemical reactor, approved reactor blueprint, recipes, or acquisition progression |
| Port requirements | Demo formation has no per-role minimum; a formed structure may lack useful processing ports |
| Ownership | No exclusive hatch membership or overlap/conflict resolution |
| Stale structures | Resource commit checks storage revisions but does not rescan the world or verify current membership |
| Persistence | Full chunk lifecycle, independent-server restart, fluid restoration, and corruption recovery are not comprehensively tested |
| Survival handling | No fixture survival recipes, inventory-preserving drops, or packed transport lifecycle |
| UI and sides | No controller/hatch GUI, per-face configuration, missing-block projection, or coordinate highlighting |
| Test gaps | Full DP/ZMP output limits, explicit ZMP 385th-slot rejection, multi-energy-hatch payment, and stale-plan mutation cases need dedicated coverage |
| Scale | Many item identities, many controllers, and large hatch sets have not been performance-tested |
| Third-party transport | Standard capabilities exist; real AE/SFM/pipe combinations remain unverified |
| Placement variants | No mirrors, vertical orientations, variable-size blueprints, parallelism, or upgrade system |

The resource commit is a server-thread in-memory operation, not a crash-safe transaction across saved chunks. Never interpret the current tests as proof of complete production readiness.
