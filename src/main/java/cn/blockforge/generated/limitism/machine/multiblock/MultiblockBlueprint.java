package cn.blockforge.generated.limitism.machine.multiblock;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import static cn.blockforge.generated.limitism.machine.multiblock.MultiblockHatchRole.*;

/** Immutable fixed-size pattern. Every relative cell has one explicit validation rule. */
public record MultiblockBlueprint(String id, String casingBlockId, int minimumCasings, List<Cell> cells) {
    public MultiblockBlueprint {
        Objects.requireNonNull(id);
        Objects.requireNonNull(casingBlockId);
        cells = List.copyOf(cells);
        if (id.isBlank() || casingBlockId.isBlank() || minimumCasings < 0 || cells.isEmpty()) {
            throw new IllegalArgumentException("Invalid multiblock blueprint header");
        }
        var offsets = new HashSet<GridPos>();
        for (var cell : cells) {
            if (!offsets.add(cell.offset())) throw new IllegalArgumentException("Duplicate blueprint position " + cell.offset());
        }
    }

    public enum CellKind {
        FIXED,
        CASING,
        CASING_OR_HATCH
    }

    public record Cell(GridPos offset, CellKind kind, String blockId, Set<MultiblockHatchRole> acceptedRoles) {
        public Cell {
            Objects.requireNonNull(offset);
            Objects.requireNonNull(kind);
            acceptedRoles = Set.copyOf(acceptedRoles);
            if (kind == CellKind.FIXED && (blockId == null || blockId.isBlank() || !acceptedRoles.isEmpty())) {
                throw new IllegalArgumentException("Fixed cells require a block ID and cannot accept hatches");
            }
            if (kind == CellKind.CASING && (blockId != null || !acceptedRoles.isEmpty())) {
                throw new IllegalArgumentException("Casing cells cannot accept hatches");
            }
            if (kind == CellKind.CASING_OR_HATCH && (blockId != null || acceptedRoles.isEmpty())) {
                throw new IllegalArgumentException("Replaceable cells require at least one hatch role");
            }
        }

        public static Cell fixed(int x, int y, int z, String blockId) {
            return new Cell(new GridPos(x, y, z), CellKind.FIXED, blockId, Set.of());
        }

        public static Cell casingOrHatch(int x, int y, int z, Set<MultiblockHatchRole> acceptedRoles) {
            return new Cell(new GridPos(x, y, z), CellKind.CASING_OR_HATCH, null, acceptedRoles);
        }

        public static Cell casing(int x, int y, int z) {
            return new Cell(new GridPos(x, y, z), CellKind.CASING, null, Set.of());
        }
    }

    public static MultiblockBlueprint testFixture() {
        return new MultiblockBlueprint("fixture", "limitism:test_casing", 2, List.of(
            Cell.fixed(0, 0, 0, "limitism:test_controller"),
            Cell.fixed(0, 1, 0, "limitism:test_core"),
            Cell.casingOrHatch(1, 0, 0, Set.of(ITEM_INPUT)),
            Cell.casingOrHatch(-1, 0, 0, Set.of(ITEM_OUTPUT)),
            Cell.casingOrHatch(0, 0, 1, Set.of(FLUID_INPUT)),
            Cell.casingOrHatch(0, 0, -1, Set.of(FLUID_OUTPUT)),
            Cell.casingOrHatch(0, 0, -2, Set.of(ENERGY_INPUT)),
            Cell.casing(1, 0, 1),
            Cell.casing(-1, 0, 1)));
    }
}
