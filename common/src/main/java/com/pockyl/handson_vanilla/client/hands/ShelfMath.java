package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.function.IntBinaryOperator;

/**
 * Where the chiseled bookshelf's six slots are: by the game's own split of its front (columns at 6 and 11 pixels, seen from the
 * front) and the books of its texture, a pixel of wood between them. Pixels of the front count from its top left seen from the
 * front, as its texture's do.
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
        double along = along(facing, hit.x - pos.getX(), hit.z - pos.getZ());
        int column = along < 6.0 ? 0 : along < 11.0 ? 1 : 2;
        return column + (hit.y - pos.getY() >= 0.5 ? 0 : 3);
    }

    /**
     * Whether a point of the front lies where mods split it otherwise than the game: Carved Wood moves vanilla's second column edge
     * from 11 to 12 pixels, so there only the server's answer tells the slot.
     */
    public static boolean doubtful(BlockPos pos, Direction facing, Vec3 hit) {
        double along = along(facing, hit.x - pos.getX(), hit.z - pos.getZ());
        return along >= 11.0 && along < 12.0;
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
        return on(pos, facing, left(slot) + width() / 2.0, (top(slot) + bottom(slot)) / 2.0);
    }

    /** The point of the shelf's front {@code along} pixels from its left and {@code down} from its top. */
    public static Vec3 on(BlockPos pos, Direction facing, double along, double down) {
        Direction right = facing.getCounterClockWise();
        double across = along / 16.0 - 0.5;
        return new Vec3(pos.getX() + 0.5 + facing.getStepX() * 0.5 + right.getStepX() * across, pos.getY() + 1.0 - down / 16.0,
                pos.getZ() + 0.5 + facing.getStepZ() * 0.5 + right.getStepZ() * across);
    }

    /** How many pixels from the front's left a point of the block is; {@code x} and {@code z} in the block, 0 to 1. */
    public static double along(Direction facing, double x, double z) {
        Direction right = facing.getCounterClockWise();
        return ((x - 0.5) * right.getStepX() + (z - 0.5) * right.getStepZ() + 0.5) * 16.0;
    }

    /**
     * Where a part of the front lies, {left, top, right, bottom} in pixels, when its texture is laid on it as it sits: every corner
     * shows the texture's pixel of its own place on the front, as the front of vanilla's shelf and those of other mods' own splits
     * do. Null for a texture turned, mirrored, stretched or moved. {@code corners}: per corner x, y, z in the block and u, v in the
     * texture's pixels.
     */
    public static float[] plain(Direction facing, float[] corners) {
        float[] box = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int i = 0; i + 4 < corners.length; i += 5) {
            float along = (float) along(facing, corners[i], corners[i + 2]);
            float down = (1.0F - corners[i + 1]) * 16.0F;
            // A quarter pixel's leeway: the game draws a texture a hair inside its quad's edges.
            if (Math.abs(corners[i + 3] - along) > 0.25F || Math.abs(corners[i + 4] - down) > 0.25F) {
                return null;
            }
            box[0] = Math.min(box[0], along);
            box[1] = Math.min(box[1], down);
            box[2] = Math.max(box[2], along);
            box[3] = Math.max(box[3], down);
        }
        return box[2] > box[0] && box[3] > box[1] ? box : null;
    }

    /**
     * Of the pixels from {@code left}, {@code top} up to {@code right}, {@code bottom}, the smallest box ({left, top, right,
     * bottom}) holding every one where two pictures differ: where a book shows up in a slot. Null when they are the same there.
     * Two clear pixels are the same, whatever their colour.
     */
    public static int[] differs(int left, int top, int right, int bottom, IntBinaryOperator one, IntBinaryOperator other) {
        int[] box = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        for (int y = top; y < bottom; y++) {
            for (int x = left; x < right; x++) {
                int a = one.applyAsInt(x, y);
                int b = other.applyAsInt(x, y);
                if (a != b && (a >>> 24 != 0 || b >>> 24 != 0)) {
                    box[0] = Math.min(box[0], x);
                    box[1] = Math.min(box[1], y);
                    box[2] = Math.max(box[2], x + 1);
                    box[3] = Math.max(box[3], y + 1);
                }
            }
        }
        return box[2] > box[0] ? box : null;
    }
}
