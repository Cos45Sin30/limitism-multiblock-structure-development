# Integration Dependencies

This repository intentionally exports a subsystem, not its entire host. Adding the missing host classes recursively would reveal unrelated Limitism systems and violate the export scope.

## Independently Buildable Core

These four classes and the original structure rule test compile with JDK 21 alone:

- `GridPos`
- `MultiblockBlueprint`
- `MultiblockHatchRole`
- `MultiblockStructureValidator`
- `MultiblockStructureValidatorTest` (test entry point)

Use `tools/verify.ps1` to compile and run that subset. The original Java package names are retained for provenance.

## Host APIs Not Exported

| Host API | Used for |
| --- | --- |
| `GeneratedMod` | Host mod identifier and resource-location helper |
| `MachineStage`, `MachineKind`, `MachinePerformance` | Stage identity, machine kinds, and rated processing power |
| `MachineItemInventory`, `MachineLayout`, `MachineFluidTank` | Existing expandable inventory, layout, and tank rules |
| `MachineRecipe`, `MachineRecipeInput` | Host recipe format, matching, catalysts, and outputs |
| `DustMixingRecipe.CountedIngredient` | Host test recipe ingredients |
| `LimitismEnergyStorage` | Existing energy-storage implementation |
| `BoundArtifacts` | Existing artifact and catalyst consumption policy |
| `ElementContent.isLegacyPlasmaFluid` | Existing invalid legacy fluid filter |

`MachineCapacity` is the one directly related host helper included here. Its original reference to `MachineStage` is retained, so it and the original capacity test still require the host integration environment.

Minecraft 1.21.1 and NeoForge 21.1.244 APIs are also required for block entities, capabilities, commands, registries, NBT, recipes, and GameTest. No third-party binaries or private host JARs are included.

## GameTest Integration Requirements

The exported fixture expects the host to register the `limitism` mod and include its GameTest source set in the development run. The original host uses ModDevGradle 2.0.143 and Gradle Wrapper 8.14.3 with Java 21.

The tests refer to the host's generated `limitism:empty` structure template. The original build generates a 5 x 5 x 5 empty arena. That host generator and the full Gradle configuration are intentionally not exported. These GameTests are supplied as actual source references, not as independently runnable tests in this repository.

The demonstration has all of its own blockstate, model, texture, and English translation resources here. The only model parents outside those resources are standard Minecraft parents.

There are no fabricated host stubs, substitute registries, or claims that the exported integration has been built independently.
