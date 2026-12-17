# Development Demonstration

## Blueprint

The demonstration has ID `demo_3x3x3_dp`. Its controller block is `limitism:test_multiblock_demo_controller_dp`.

| Part | Count | Constraint |
| --- | ---: | --- |
| DP controller | 1 | Fixed at the center of the front face |
| Core | 1 | Fixed at the internal center |
| Replaceable cells | 25 | Every cell except controller and core |
| Actual casings | At least 20 | Hatches do not count |
| Hatches | At most 5 | DP stage only |

The default example has one hatch of every role. The demonstration blueprint does not enforce a minimum count for each role: replacing a hatch with a casing can still form a structure. Structural validity alone does not establish that a particular recipe has every required port.

## Coordinates and Layers

For a north-facing controller, the controller is `(0, 0, 0)`, positive X points east, positive Y points up, and positive Z points south. Bounds are X `-1..1`, Y `-1..1`, Z `0..2`.

```text
Top layer: Y = +1                Bottom layer: Y = -1
North                           North

Casing  Casing  Casing           Casing  Casing  Casing
Casing  Casing  Casing           Casing  Casing  Casing
Casing  Casing  Casing           Casing  Casing  Casing

South                           South

Middle layer: Y = 0
North

Item output   Controller    Item input      Z = 0
Fluid output  Core          Fluid input     Z = 1
Casing        Energy input  Casing          Z = 2

X = -1        X = 0         X = +1
South
```

| Part | Default offset |
| --- | --- |
| Core | `(0, 0, 1)` |
| Item input | `(1, 0, 0)` |
| Item output | `(-1, 0, 0)` |
| Fluid input | `(1, 0, 1)` |
| Fluid output | `(-1, 0, 1)` |
| Energy input | `(0, 0, 2)` |

Hatches may move to another replaceable cell, including top and bottom faces. Fill the previous location with casing and retain at least twenty casings.

## Commands in the Original Host

The host development client must load its GameTest source set. Permission level 2 is required. Use a separate creative test world.

```mcfunction
/limitism_multiblock_demo build <x> <y> <z>
/limitism_multiblock_demo give
/limitism_multiblock_demo check <x> <y> <z>
```

`build` uses the controller position and always constructs the north-facing layout. It preflights all 27 positions for loaded chunks, world bounds, world border, and air before writing any blocks. It refuses occupied areas rather than replacing buildings.

`give` supplies one demo controller, one core, 25 casings, and one of each DP hatch. The default five-hatch layout uses twenty of those casings, leaving five for replacement experiments.

Empty-hand right-click requests a fresh server validation. The formed controller has a green panel and emits light; an incomplete controller has a red panel. The default valid result reports five hatches and twenty casings. Client rendering has not yet been verified.

## Intended Checks

1. Generate the example and confirm five hatches and twenty casings.
2. Move a hatch to another allowed cell and fill its old position.
3. Remove a core or casing; confirm automatic invalidation after the validation interval.
4. Restore it; confirm automatic recovery.
5. Add a sixth hatch; confirm the casing-minimum rejection.
6. Substitute a ZMP hatch; confirm the stage mismatch rejection.
7. Manually build the rotated layout for the other three horizontal orientations.

The first six behaviors have relevant server-test coverage; this checklist does not claim that owner personal testing or client visual inspection has happened.

The fixture has no survival recipes, survival drops, hatch inventory GUI, blueprint item, or projection system. Its energy values are demonstration settings: DP 64,000 FE with 2,048 FE maximum per receive call, ZMP 128,000 FE with 8,192 FE per receive call. Those are not approved production-machine specifications or guaranteed aggregate FE/t limits.
