# Limitism Multiblock Structure Development Approach

A focused source-study extract of Limitism's fixed-blueprint multiblock implementation for Minecraft 1.21.1, NeoForge 21.1.244, and Java 21.

This repository publishes the multiblock construction approach, the actual implementation files, and its demonstration and tests. It does not contain the complete Limitism source tree. The structural core can be tested independently; the game integration requires host APIs that are intentionally outside this export. This is not a standalone playable mod or a packaged SDK.

## Design

- Each machine has a fixed-size blueprint with explicit relative positions.
- Only designated casing positions accept hatches. Controllers and internal functional parts remain fixed.
- Blueprints specify a minimum number of real casings; hatches do not count as casings.
- Each item, fluid, or energy hatch owns its local storage. Controllers aggregate validated hatch references rather than moving inventories into a shared controller cache.
- Structure validation supports four horizontal orientations and checks loaded positions before reading block states. It does not request chunk loading.
- Recipe preparation keeps the existing power gate, previews outputs, and creates a one-use resource commit plan.

```mermaid
flowchart LR
    Blueprint[Fixed blueprint] --> Validator[Loaded-area validator]
    Validator --> Controller[Controller membership snapshot]
    Controller --> Hatches[Independent hatch storage]
    Hatches --> Plan[Recipe prepare and commit]
    Plan -. future integration .-> Runtime[Timed machine runtime]
```

The controller currently validates structure periodically. A complete timed production runtime, progress persistence, power-loss recovery, and a working chemical reactor are not implemented.

## Repository Scope

| Location | Content |
| --- | --- |
| `src/main/java/.../machine/multiblock/` | All 11 original multiblock implementation classes |
| `src/main/java/.../machine/runtime/MachineCapacity.java` | The directly related capacity policy helper |
| `src/test/java/.../machine/multiblock/` | Original structure and capacity rule tests |
| `src/gameTest/java/.../gametest/Multiblock*.java` | Demo commands, fixture registration, and nine GameTests |
| `src/gameTest/resources/assets/` | Only multiblock demonstration resources, with English localization |
| `docs/` | Architecture, blueprint, dependencies, verification, and limitations |
| `source-manifest.json` | Original paths and SHA-256 hashes for copied files |
| `tools/verify.ps1` | Independent core test and export/resource validation |

Copied Java files are unchanged. The source directory had no Git revision available; provenance is recorded as the 2026-12-17 Limitism 12.1.2-r14 development snapshot with per-file hashes. New documentation and repository metadata are in English. Chinese localization, unrelated systems, private plans, reference projects, raw logs, saves, dependency JARs, and the original build configuration are excluded.

## Run the Independent Core Test

Install JDK 21 and PowerShell 7, set `JAVA_HOME`, then run from the repository root:

```powershell
pwsh -File tools/verify.ps1
```

The script compiles the four dependency-free structural classes and the original `MultiblockStructureValidatorTest` with `javac --release 21`. It also validates the export hashes, English-only text policy, JSON files, model and texture references, and controller state variants.

It deliberately does not compile the complete `src/main` tree. The remaining integration classes use private host types and Minecraft/NeoForge APIs; see [Dependencies](docs/DEPENDENCIES.md). No substitute host implementations or fake stubs are included.

## Demonstration Blueprint

The development fixture is a fixed 3 x 3 x 3 structure: one front-center DP controller, one internal core, and 25 replaceable shell cells. At least 20 casings must remain, allowing up to five DP hatches.

```text
Middle layer, top-down; north at the top:

Item output   Controller    Item input
Fluid output  Core          Fluid input
Casing        Energy input  Casing
```

In the original host development client, the registered commands are:

```mcfunction
/limitism_multiblock_demo build <x> <y> <z>
/limitism_multiblock_demo give
/limitism_multiblock_demo check <x> <y> <z>
```

These commands require the host's GameTest source set and permission level 2. They cannot run from this repository alone. See [Demo](docs/DEMO.md) for layer diagrams, coordinates, placement restrictions, and expected feedback.

![Original demonstration texture sheet](docs/images/demo-texture-sheet.png)

This image is a texture contact sheet, not an in-game rendering or client acceptance screenshot.

## Capacity Rules

| Per independent hatch | DP | ZMP |
| --- | --- | --- |
| Item input | 256 normal stack slots per identical item and data components | 384 slots per identical item and data components |
| Item output | 256 slots per identical item and data components | 384 slots per identical item and data components |
| Fluid input | 64,000 mB | 128,000 mB |
| Fluid output | 64,000 mB | 128,000 mB |

Input and output are separate. Different data components have separate quotas. Individual stacks retain the item's normal maximum stack size. A fluid hatch has one tank and holds one fluid/component identity at a time. NP/BP multiblock hatch capacities are undefined in this version.

## Verification and Limits

The original host server run completed 138 tests: 137 passed, including all nine multiblock tests. One pre-existing villager workstation migration test failed. No client visual inspection or owner personal test was performed. These are historical host results, not a claim that all integration tests run independently here.

Core verification in this repository is separate from those host results. See [Status](docs/STATUS.md) for the exact boundaries, untested cases, and unresolved ownership, lifecycle, persistence, and production-runtime work.

## Documentation

- [Architecture and implementation](docs/ARCHITECTURE.md)
- [Demo blueprint and commands](docs/DEMO.md)
- [External host dependencies](docs/DEPENDENCIES.md)
- [Verification, known issues, and unfinished work](docs/STATUS.md)
- [Source manifest](source-manifest.json)
- [Third-party notices and research references](NOTICE.md)

## Rights

The original All Rights Reserved license is retained. Public source visibility does not grant permission to copy, modify, or redistribute the implementation or artwork. The limited existing permission for independently developed add-ons remains described in [ADDON_POLICY.md](ADDON_POLICY.md). This is not an MIT- or Apache-licensed SDK.
