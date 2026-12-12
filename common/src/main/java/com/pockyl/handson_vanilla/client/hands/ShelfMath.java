package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * Where the chiseled bookshelf's six slots are: by the game's own split of its front (columns at 6 and 11 pixels, seen from the
 * front) and the books of its texture, a pixel of wood between them.
 */
public final class ShelfMath {
    public static final int SLOTS = 6;

    private ShelfMath() {
    }

    /** The slot of the shelf's front under a point of it; -1 off the front. */
    public static int slot(BlockPos pos, Direction facing, Direction side, Vec3 hit) {
        if (side != facing) {
            return -1;
        }
        Direction right = facing.getCounterClockWise();
        double x = hit.x - pos.getX() - 0.5;
        double z = hit.z - pos.getZ() - 0.5;
        double along = (x * right.getStepX() + z * right.getStepZ() + 0.5) * 16.0;
        int column = along < 6.0 ? 0 : along < 11.0 ? 1 : 2;
        return column + (hit.y - pos.getY() >= 0.5 ? 0 : 3);
    }

    /** The left edge of a slot's book on the front and in its texture, pixels. */
    public static int left(int slot) {
        return 1 + slot % 3 * 5;
    }

    /** The upper edge of a slot's book, pixels from the top: the first and the fifth are a pixel shorter. */
    public static int top(int slot) {
        return (slot < 3 ? 1 : 9) + (slot == 0 || slot == 4 ? 1 : 0);
    }

    public static int width() {
        return 4;
    }

    public static int bottom(int slot) {
        return slot < 3 ? 7 : 15;
    }

    /** The middle of a slot's book on the shelf's front. */
    public static Vec3 middle(BlockPos pos, Direction facing, int slot) {
        Direction right = facing.getCounterClockWise();
        double along = (left(slot) + width() / 2.0) / 16.0 - 0.5;
        double up = 1.0 - (top(slot) + bottom(slot)) / 32.0;
        return new Vec3(pos.getX() + 0.5 + facing.getStepX() * 0.5 + right.getStepX() * along, pos.getY() + up,
                pos.getZ() + 0.5 + facing.getStepZ() * 0.5 + right.getStepZ() * along);
    }
}
