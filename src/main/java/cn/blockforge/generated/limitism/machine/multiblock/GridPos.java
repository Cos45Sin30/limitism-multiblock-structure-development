package cn.blockforge.generated.limitism.machine.multiblock;

/** Small immutable integer position used by blueprint-relative and world coordinates. */
public record GridPos(int x, int y, int z) {
    public GridPos add(GridPos other) { return new GridPos(x + other.x, y + other.y, z + other.z); }

    /** Blueprint +X is east when facing north; +Z is south when facing north. */
    public GridPos rotate(MultiblockStructureValidator.Facing facing) {
        return switch (facing) {
            case NORTH -> this;
            case EAST -> new GridPos(-z, y, x);
            case SOUTH -> new GridPos(-x, y, -z);
            case WEST -> new GridPos(z, y, -x);
        };
    }
}
