package com.pockyl.handson_vanilla.client.hands;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.joml.Vector3fc;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What a shelf's model shows of a slot's book, asked of the shelf empty and with only that slot filled: the front's parts the
 * filled one has and the empty one has not. Vanilla's split takes the texture its books are cut from; a shelf of its own split
 * (Carved Wood's, Woodworks') takes the book's place on the front too, so the hand goes to the very slot the book shows up in.
 */
final class ShelfSlots {
    /** Shelves whose model does not tell where a slot's book is, logged once each. */
    private static final Set<Block> UNTOLD = new HashSet<>();

    private ShelfSlots() {
    }

    /**
     * The texture the shelf's model shows a book in the slot with (vanilla's, a resource pack's, another mod's shelf's own): of the
     * front's parts, the one its model has with a book there and not without. Null when the model does not tell. Asked of an
     * empty shelf: a book in another slot already shows that texture, and most shelves draw every slot's book from one.
     */
    static TextureAtlasSprite books(BlockState state, int slot, Direction facing) {
        BlockState bare = bare(state);
        BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        Set<TextureAtlasSprite> empty = new LinkedHashSet<>();
        for (BakedQuad quad : front(models, bare, facing)) {
            empty.add(quad.materialInfo().sprite());
        }
        for (BakedQuad quad : front(models, filled(bare, slot), facing)) {
            if (!empty.contains(quad.materialInfo().sprite())) {
                return quad.materialInfo().sprite();
            }
        }
        return null;
    }

    /**
     * The slot's book on a shelf of its own split: the part of the front drawn when only that slot is filled, its texture laid on
     * it as it sits, and in it the pixels where its texture differs from what the empty shelf shows there. Null, the slot left to
     * the game, when the model does not tell: no such part, or one with its texture turned or stretched.
     */
    static ShelfSpine spine(BlockState state, int slot, Direction facing) {
        BlockState bare = bare(state);
        BlockStateModelSet models = Minecraft.getInstance().getModelManager().getBlockStateModelSet();
        List<Part> empty = parts(front(models, bare, facing), facing);
        float[] box = null;
        TextureAtlasSprite books = null;
        for (Part part : parts(front(models, filled(bare, slot), facing), facing)) {
            if (empty.contains(part)) {
                continue;
            }
            if (part.left() >= part.right() || books != null && books != part.sprite()) {
                return untold(state, slot);
            }
            books = part.sprite();
            box = box == null ? new float[] {part.left(), part.top(), part.right(), part.bottom()}
                    : new float[] {Math.min(box[0], part.left()), Math.min(box[1], part.top()), Math.max(box[2], part.right()),
                    Math.max(box[3], part.bottom())};
        }
        if (books == null) {
            return untold(state, slot);
        }
        TextureAtlasSprite under = null;
        for (Part part : empty) {
            if (part.left() <= box[0] && part.top() <= box[1] && part.right() >= box[2] && part.bottom() >= box[3]) {
                under = part.sprite();
            }
        }
        float[] book = under == null ? box : changed(books, under, box);
        if (book == null) {
            return untold(state, slot);
        }
        return new ShelfSpine(books, book[0], book[1], book[2] - book[0], book[3] - book[1]);
    }

    /**
     * Of {@code box}, in pixels of the front, the pixels where {@code books} differs from {@code under}: the book. Null when they do
     * not differ, or a texture cannot be read.
     */
    private static float[] changed(TextureAtlasSprite books, TextureAtlasSprite under, float[] box) {
        try (NativeImage filled = image(books); NativeImage empty = image(under)) {
            if (filled == null || empty == null) {
                return null;
            }
            // Pixels of the texture per pixel of the front: a pack's may be finer.
            float scale = filled.getWidth() / 16.0F;
            int width = filled.getWidth();
            int other = empty.getWidth();
            int[] found = ShelfMath.differs(Math.round(box[0] * scale), Math.round(box[1] * scale),
                    Math.min(width, Math.round(box[2] * scale)), Math.min(width, Math.round(box[3] * scale)), filled::getPixel,
                    (x, y) -> empty.getPixel(x * other / width, y * other / width));
            return found == null ? null
                    : new float[] {found[0] / scale, found[1] / scale, found[2] / scale, found[3] / scale};
        } catch (IOException | RuntimeException e) {
            HandsOnVanilla.LOGGER.debug("Could not read the shelf's books {}: {}", books.contents().name(), e.toString());
            return null;
        }
    }

    /** The texture's picture as its file holds it (its first frame on top), or null without a file. */
    private static NativeImage image(TextureAtlasSprite sprite) throws IOException {
        Identifier file = sprite.contents().name().withPath(path -> "textures/" + path + ".png");
        Optional<Resource> resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        try (InputStream in = resource.get().open()) {
            return NativeImage.read(in);
        }
    }

    private static ShelfSpine untold(BlockState state, int slot) {
        if (UNTOLD.add(state.getBlock())) {
            HandsOnVanilla.LOGGER.info("The shelf {} does not show in its model where slot {} is: its books are left to the game",
                    BuiltInRegistries.BLOCK.getKey(state.getBlock()), slot);
        }
        return null;
    }

    /** The shelf with no book in it. */
    private static BlockState bare(BlockState state) {
        BlockState bare = state;
        for (BooleanProperty slot : ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES) {
            bare = bare.setValue(slot, false);
        }
        return bare;
    }

    private static BlockState filled(BlockState bare, int slot) {
        return bare.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot), true);
    }

    /** The quads of the model's front, in the order they are drawn. */
    private static List<BakedQuad> front(BlockStateModelSet models, BlockState state, Direction facing) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        models.get(state).collectParts(RandomSource.create(42L), parts);
        List<BakedQuad> all = new ArrayList<>();
        for (BlockStateModelPart part : parts) {
            for (Direction side : new Direction[] {facing, null}) {
                for (BakedQuad quad : part.getQuads(side)) {
                    if (side != null || quad.direction() == facing) {
                        all.add(quad);
                    }
                }
            }
        }
        return all;
    }

    /** The quads' places on the front; one with its texture not laid on as it sits gets an empty place. */
    private static List<Part> parts(List<BakedQuad> quads, Direction facing) {
        List<Part> all = new ArrayList<>();
        for (BakedQuad quad : quads) {
            TextureAtlasSprite sprite = quad.materialInfo().sprite();
            float[] corners = new float[20];
            for (int i = 0; i < 4; i++) {
                Vector3fc at = quad.position(i);
                long uv = quad.packedUV(i);
                corners[i * 5] = at.x();
                corners[i * 5 + 1] = at.y();
                corners[i * 5 + 2] = at.z();
                corners[i * 5 + 3] = (UVPair.unpackU(uv) - sprite.getU0()) / (sprite.getU1() - sprite.getU0()) * 16.0F;
                corners[i * 5 + 4] = (UVPair.unpackV(uv) - sprite.getV0()) / (sprite.getV1() - sprite.getV0()) * 16.0F;
            }
            float[] box = ShelfMath.plain(facing, corners);
            all.add(box == null ? new Part(sprite, 0.0F, 0.0F, 0.0F, 0.0F) : new Part(sprite, box[0], box[1], box[2], box[3]));
        }
        return all;
    }

    /** A part of the front: its texture and its place, in pixels seen from the front. */
    private record Part(TextureAtlasSprite sprite, float left, float top, float right, float bottom) {
    }
}
