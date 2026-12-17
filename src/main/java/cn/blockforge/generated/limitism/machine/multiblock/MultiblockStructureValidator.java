package cn.blockforge.generated.limitism.machine.multiblock;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Server-authoritative, loaded-area-only validator for fixed blueprints. */
public final class MultiblockStructureValidator {
    private MultiblockStructureValidator() {}

    public enum Facing {
        NORTH, EAST, SOUTH, WEST
    }

    public enum Status {
        FORMED,
        INVALID,
        UNLOADED
    }

    public enum Failure {
        NONE,
        UNLOADED,
        WRONG_BLOCK,
        WRONG_HATCH_ROLE,
        WRONG_HATCH_STAGE,
        TOO_FEW_CASINGS
    }

    public record CellState(String blockId, Optional<MultiblockHatchRole> hatchRole) {
        public CellState {
            Objects.requireNonNull(blockId);
            Objects.requireNonNull(hatchRole);
        }
        public static CellState block(String blockId) { return new CellState(blockId, Optional.empty()); }
        public static CellState hatch(String blockId, MultiblockHatchRole role) {
            return new CellState(blockId, Optional.of(role));
        }
    }

    public interface Access {
        boolean isLoaded(GridPos position);
        CellState cellAt(GridPos position);
    }

    public record HatchAt(GridPos position, MultiblockHatchRole role) {}

    public record Result(Status status, Failure failure, List<HatchAt> hatches, int casingCount) {
        public Result { hatches = List.copyOf(hatches); }
        public boolean formed() { return status == Status.FORMED; }
    }

    public static Result validate(MultiblockBlueprint blueprint, Access access, GridPos controller,
                                  Facing facing) {
        Objects.requireNonNull(blueprint);
        Objects.requireNonNull(access);
        Objects.requireNonNull(controller);
        Objects.requireNonNull(facing);

        var positions = new ArrayList<GridPos>(blueprint.cells().size());
        for (var cell : blueprint.cells()) positions.add(controller.add(cell.offset().rotate(facing)));
        for (GridPos position : positions) {
            if (!access.isLoaded(position)) return new Result(Status.UNLOADED, Failure.UNLOADED, List.of(), 0);
        }

        var hatches = new ArrayList<HatchAt>();
        int casings = 0;
        for (int index = 0; index < blueprint.cells().size(); index++) {
            var definition = blueprint.cells().get(index);
            var state = access.cellAt(positions.get(index));
            if (definition.kind() == MultiblockBlueprint.CellKind.FIXED) {
                if (state.hatchRole().isPresent() || !definition.blockId().equals(state.blockId())) {
                    return new Result(Status.INVALID, Failure.WRONG_BLOCK, List.of(), casings);
                }
            } else if ((definition.kind() == MultiblockBlueprint.CellKind.CASING
                    || definition.kind() == MultiblockBlueprint.CellKind.CASING_OR_HATCH)
                && state.blockId().equals(blueprint.casingBlockId()) && state.hatchRole().isEmpty()) {
                casings++;
            } else if (definition.kind() == MultiblockBlueprint.CellKind.CASING_OR_HATCH
                && state.hatchRole().isPresent() && definition.acceptedRoles().contains(state.hatchRole().orElseThrow())) {
                hatches.add(new HatchAt(positions.get(index), state.hatchRole().orElseThrow()));
            } else {
                Failure failure = state.hatchRole().isPresent() ? Failure.WRONG_HATCH_ROLE : Failure.WRONG_BLOCK;
                return new Result(Status.INVALID, failure, List.of(), casings);
            }
        }
        if (casings < blueprint.minimumCasings()) {
            return new Result(Status.INVALID, Failure.TOO_FEW_CASINGS, List.of(), casings);
        }
        return new Result(Status.FORMED, Failure.NONE, hatches, casings);
    }
}
