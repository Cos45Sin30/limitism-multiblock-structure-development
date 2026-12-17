# Architecture

## Construction Rules

`MultiblockBlueprint` is an immutable list of relative cells and a minimum casing count. Each cell is one of:

- `FIXED`: a required block identifier, such as a controller or core.
- `CASING`: the blueprint's required casing block.
- `CASING_OR_HATCH`: the casing block or one of the explicitly accepted hatch roles.

Duplicate relative positions and invalid cell definitions are rejected. There is no variable-size or mirrored structure rule. `GridPos.rotate` maps the blueprint to north, east, south, or west around the controller.

`MultiblockStructureValidator` first checks every required position through `Access.isLoaded`. If any position is unavailable, it returns `UNLOADED` without reading block states. It then checks fixed blocks, hatch roles, and casing counts. The Minecraft controller performs an additional real block-entity and hatch-stage check.

## Components

| Class | Responsibility |
| --- | --- |
| `GridPos` | Integer coordinates and horizontal rotation |
| `MultiblockBlueprint` | Fixed cells, replaceable positions, role restrictions, casing minimum |
| `MultiblockHatchRole` | Item/fluid input/output and energy input roles |
| `MultiblockStructureValidator` | Dependency-free structural validation |
| `MultiblockControllerDefinition` | Host controller stage, kind, and blueprint contract |
| `MultiblockControllerBlockEntity` | Server validation and current hatch reference snapshot |
| `MultiblockHatchDefinition` | Hatch stage, role, and energy parameters |
| `MultiblockHatchBlockEntity` | Local storage owner and standard capability registration |
| `MultiblockHatchStorage` | Role-restricted storage, revision tracking, and serialization |
| `MultiblockRecipeProcessor` | Cross-hatch matching, resource allocation, and output preview |
| `MultiblockResourcePlan` | One-use revision-checked resource commit |

The first four classes have no Minecraft, NeoForge, or private host dependencies. Other classes are source extracts that require the original host APIs.

## Structure Lifecycle

The controller revalidates every ten game ticks, approximately 0.5 seconds at 20 TPS. An invalid or unloaded result clears the controller's membership snapshot. Hatch inventories remain owned by their own block entities. The demo also offers immediate validation through a command or empty-hand interaction.

`hatchStorages()` returns an immutable list of mutable server storage objects. It is not a deep read-only data view. A production integration must keep all mutation on the server thread and recheck structure validity at the appropriate processing boundaries.

There is no exclusive controller-to-hatch ownership registry. The framework does not yet resolve overlapping structures or two controllers referencing the same storage.

## Resource Processing

`MultiblockRecipeProcessor.prepare`:

1. Rejects unsupported recipe features and checks `required_power`.
2. Groups matching item/component and fluid/component identities across input hatches.
3. Assigns requirements to real storage sources while preserving unrelated inventory.
4. Calls the existing recipe matcher for the chosen inputs.
5. Previews all outputs and checks the requested finishing energy.
6. Produces a resource plan only when all checks pass.

`MultiblockResourcePlan.commit` rejects reuse and stale storage revisions, checks inputs and energy again, then performs server-thread resource writes. Output blockage is detected before spending resources.

This is an in-memory resource operation, not a disk transaction or crash-recovery protocol. The plan does not independently rescan the structure. A future machine must not retain and execute a plan after structure membership becomes invalid.

The controller currently does not drive recipe search, timed progress, whole-cycle FE consumption, or completion scheduling. The prepare/commit layer is infrastructure for that future integration.

## Storage and Persistence

Capacity is per independent hatch. Item identity includes all data components. Normal per-stack limits still apply. Item input accepts insertion; item output permits extraction. Fluid input accepts fill; fluid output permits drain. Energy input cannot export FE. Capabilities are currently available without per-side configuration.

Hatches serialize a version, stage, role, and their corresponding inventory, tank, or energy state. The current data version is 1. Identity/version mismatches throw rather than silently rewriting data. A complete corruption quarantine or migration tool is not included.

Controller reload discards membership and revalidates the loaded world. Serialization interfaces exist, but full independent-server restart and chunk lifecycle verification remain incomplete.
