package cn.blockforge.generated.limitism.machine.multiblock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static cn.blockforge.generated.limitism.machine.multiblock.MultiblockHatchRole.*;
import static cn.blockforge.generated.limitism.machine.multiblock.MultiblockStructureValidator.*;

public final class MultiblockStructureValidatorTest {
    private static final GridPos ORIGIN = new GridPos(20, 70, -4);
    private static final MultiblockBlueprint BLUEPRINT = new MultiblockBlueprint("fixture", "limitism:casing", 2, List.of(
        MultiblockBlueprint.Cell.fixed(0, 0, 0, "limitism:controller"),
        MultiblockBlueprint.Cell.fixed(0, 1, 0, "limitism:coil"),
        MultiblockBlueprint.Cell.casingOrHatch(1, 0, 0, Set.of(ITEM_INPUT)),
        MultiblockBlueprint.Cell.casingOrHatch(-1, 0, 0, Set.of(FLUID_OUTPUT)),
        MultiblockBlueprint.Cell.casingOrHatch(0, 0, 1, Set.of(FLUID_INPUT)),
        MultiblockBlueprint.Cell.casingOrHatch(0, 0, -1, Set.of(FLUID_OUTPUT)),
        MultiblockBlueprint.Cell.casingOrHatch(0, 0, -2, Set.of(ENERGY_INPUT)),
        MultiblockBlueprint.Cell.casing(1, 0, 1),
        MultiblockBlueprint.Cell.casing(-1, 0, 1)));

    public static void main(String[] args) {
        acceptsCasingAndDeclaredHatchRoles();
        rejectsMissingFixedPartsAndWrongHatchRoles();
        enforcesMinimumCasingCount();
        stopsBeforeReadingAnyUnloadedCell();
        rotatesEveryOffsetAroundController();
        rejectsAmbiguousBlueprintCells();
        System.out.println("Multiblock structure: fixed cells, hatch slots, casing minimum, unloaded safety and rotation OK");
    }

    private static void acceptsCasingAndDeclaredHatchRoles() {
        var world = formedWorld(Facing.NORTH);
        var result = MultiblockStructureValidator.validate(BLUEPRINT, world, ORIGIN, Facing.NORTH);
        check(result.status() == Status.FORMED, "Valid fixed blueprint did not form: " + result);
        check(result.hatches().equals(List.of(
            new HatchAt(new GridPos(21, 70, -4), ITEM_INPUT),
            new HatchAt(new GridPos(19, 70, -4), FLUID_OUTPUT))),
            "Validated hatch positions/roles were not retained");
    }

    private static void rejectsMissingFixedPartsAndWrongHatchRoles() {
        var missingFixed = formedWorld(Facing.NORTH);
        missingFixed.cells.put(new GridPos(20, 71, -4), CellState.block("minecraft:air"));
        check(validate(BLUEPRINT, missingFixed, ORIGIN, Facing.NORTH).failure() == Failure.WRONG_BLOCK,
            "Missing fixed function block was accepted");

        var wrongRole = formedWorld(Facing.NORTH);
        wrongRole.cells.put(new GridPos(21, 70, -4), CellState.hatch("limitism:item_output_hatch", ITEM_OUTPUT));
        check(validate(BLUEPRINT, wrongRole, ORIGIN, Facing.NORTH).failure() == Failure.WRONG_HATCH_ROLE,
            "A hatch with an unlisted role was accepted at this position");
    }

    private static void enforcesMinimumCasingCount() {
        var world = formedWorld(Facing.NORTH);
        for (var cell : BLUEPRINT.cells()) if (cell.kind() == MultiblockBlueprint.CellKind.CASING_OR_HATCH) {
            var position = ORIGIN.add(cell.offset());
            if (world.cells.get(position).blockId().equals("limitism:casing")) {
                var role = cell.acceptedRoles().iterator().next();
                world.cells.put(position, CellState.hatch("limitism:" + role.name().toLowerCase() + "_hatch", role));
            }
        }
        var strictMinimum = new MultiblockBlueprint("fixture_strict", "limitism:casing", 3, BLUEPRINT.cells());
        check(validate(strictMinimum, world, ORIGIN, Facing.NORTH).failure() == Failure.TOO_FEW_CASINGS,
            "Hatches incorrectly counted toward the minimum casing count");
    }

    private static void stopsBeforeReadingAnyUnloadedCell() {
        var world = formedWorld(Facing.NORTH);
        GridPos unloaded = new GridPos(20, 71, -4);
        world.loaded.remove(unloaded);
        world.rejectReads = true;
        var result = validate(BLUEPRINT, world, ORIGIN, Facing.NORTH);
        check(result.status() == Status.UNLOADED && result.failure() == Failure.UNLOADED,
            "An unloaded structure position did not produce the pending state");
        check(world.stateReads == 0, "Validator read block state before confirming every position is loaded");
    }

    private static void rotatesEveryOffsetAroundController() {
        var expectedByFacing = Map.of(
            Facing.NORTH, new GridPos(21, 70, -4),
            Facing.EAST, new GridPos(20, 70, -3),
            Facing.SOUTH, new GridPos(19, 70, -4),
            Facing.WEST, new GridPos(20, 70, -5));
        expectedByFacing.forEach((facing, expected) -> {
            var world = formedWorld(facing);
            world.cells.put(expected, CellState.hatch("limitism:item_input_hatch", ITEM_INPUT));
            var result = validate(BLUEPRINT, world, ORIGIN, facing);
            check(result.status() == Status.FORMED, "Blueprint failed for horizontal facing " + facing);
            check(result.hatches().stream().anyMatch(hatch -> hatch.position().equals(expected)),
                "Rotated hatch offset was incorrect for " + facing);
        });
    }

    private static void rejectsAmbiguousBlueprintCells() {
        expectInvalid(() -> new MultiblockBlueprint("duplicate", "limitism:casing", 0, List.of(
            MultiblockBlueprint.Cell.fixed(0, 0, 0, "limitism:a"),
            MultiblockBlueprint.Cell.fixed(0, 0, 0, "limitism:b"))));
        expectInvalid(() -> MultiblockBlueprint.Cell.casingOrHatch(0, 0, 0, Set.of()));
    }

    private static FixtureWorld formedWorld(Facing facing) {
        var world = new FixtureWorld();
        for (var cell : BLUEPRINT.cells()) {
            GridPos position = ORIGIN.add(cell.offset().rotate(facing));
            world.loaded.add(position);
            if (cell.kind() == MultiblockBlueprint.CellKind.FIXED) {
                world.cells.put(position, CellState.block(cell.blockId()));
            } else if (cell.offset().equals(new GridPos(1, 0, 0))) {
                world.cells.put(position, CellState.hatch("limitism:item_input_hatch", ITEM_INPUT));
            } else if (cell.offset().equals(new GridPos(-1, 0, 0))) {
                world.cells.put(position, CellState.hatch("limitism:fluid_output_hatch", FLUID_OUTPUT));
            } else {
                world.cells.put(position, CellState.block("limitism:casing"));
            }
        }
        return world;
    }

    private static Result validate(MultiblockBlueprint blueprint, FixtureWorld world, GridPos origin, Facing facing) {
        return MultiblockStructureValidator.validate(blueprint, world, origin, facing);
    }

    private static void expectInvalid(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Invalid blueprint was accepted");
    }

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static final class FixtureWorld implements Access {
        private final Map<GridPos, CellState> cells = new HashMap<>();
        private final Set<GridPos> loaded = new java.util.HashSet<>();
        private int stateReads;
        private boolean rejectReads;

        @Override public boolean isLoaded(GridPos position) { return loaded.contains(position); }
        @Override public CellState cellAt(GridPos position) {
            stateReads++;
            if (rejectReads) throw new AssertionError("Read a cell before loaded-state preflight");
            return cells.getOrDefault(position, CellState.block("minecraft:air"));
        }
    }
}
