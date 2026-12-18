package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * A slot's book on a shelf's front: the box of its spine in pixels of the front, which are its pixels in the texture it is cut from
 * too, and that texture (vanilla's, or a pack's, when null).
 */
record ShelfSpine(TextureAtlasSprite books, float left, float top, float width, float height) {
    /** The book of a slot of vanilla's split, cut from {@code books}. */
    static ShelfSpine of(int slot, TextureAtlasSprite books) {
        return new ShelfSpine(books, ShelfMath.left(slot), ShelfMath.top(slot), ShelfMath.width(),
                ShelfMath.bottom(slot) - ShelfMath.top(slot));
    }

    /** The middle of the book on the front of the shelf at {@code pos}. */
    Vec3 middle(BlockPos pos, Direction facing) {
        return ShelfMath.on(pos, facing, left + width / 2.0, top + height / 2.0);
    }
}
