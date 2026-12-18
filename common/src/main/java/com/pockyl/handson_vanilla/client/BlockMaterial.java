package com.pockyl.handson_vanilla.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What another mod's block of a station's kind is made of, as its model draws it: a furnace of deepslate is a cube like vanilla's
 * furnace with other sprites. For a block whose model is a full cube, the sprite of each of its six faces, with the block standing
 * as vanilla's does at the station (facing north, unlit...): the station's copy of the block is drawn with them, so the block keeps
 * its look while its parts open. A block of another shape has none. Read from the models as they are now (resource packs
 * included); vanilla's own block is never asked, since this mod gives the furnaces a model of its own.
 */
final class BlockMaterial {
    private static final int STRIDE = DefaultVertexFormat.BLOCK.getVertexSize() / 4;
    /** How far a corner may be off the block's edge and still count, in blocks (a sixty-fourth of a pixel). */
    private static final float EDGE = 1.0F / 1024.0F;
    /**
     * What was read, per block state and question; a station asks every time it matches a block. Kept while the models are the
     * same (the missing model is made anew with every reload).
     */
    private static final Map<String, Object> READ = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Object NONE = new Object();
    private static volatile Object models;

    private BlockMaterial() {
    }

    /**
     * The sprite of each face of {@code other}'s model, set as {@code like} is in every property the two share (facing, lit...);
     * null when its model is no full cube (a face of the six is missing or smaller than the block), or cannot be read.
     */
    @SuppressWarnings("unchecked")
    static Map<Direction, ResourceLocation> cube(BlockState other, BlockState like) {
        Object read = read("cube", other, like, () -> {
            Map<Direction, ResourceLocation> faces = readCube(other, like);
            return faces == null ? NONE : faces;
        });
        return read == NONE ? null : (Map<Direction, ResourceLocation>) read;
    }

    private static Map<Direction, ResourceLocation> readCube(BlockState other, BlockState like) {
        BlockState state = alike(other, like);
        return faces(model(state), state);
    }

    /** Whether {@code model}, drawn for {@code state}, is a full cube: a whole face of one sprite on each of the six sides. */
    static boolean isCube(BakedModel model, BlockState state) {
        return faces(model, state) != null;
    }

    /** The sprite of each whole face of the model; null when one of the six is missing. */
    private static Map<Direction, ResourceLocation> faces(BakedModel model, BlockState state) {
        try {
            Map<Direction, ResourceLocation> faces = new EnumMap<>(Direction.class);
            for (Direction side : Direction.values()) {
                ResourceLocation sprite = whole(model.getQuads(state, side, RandomSource.create(42L)), side);
                if (sprite == null) {
                    sprite = whole(model.getQuads(state, null, RandomSource.create(42L)), side);
                }
                if (sprite == null) {
                    return null;
                }
                faces.put(side, sprite);
            }
            return faces;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The sprite of the first face among {@code quads} that covers the whole side {@code side} of the block; null for none. */
    private static ResourceLocation whole(List<BakedQuad> quads, Direction side) {
        for (BakedQuad quad : quads) {
            if (quad.getDirection() == side && covers(quad, side)) {
                return quad.getSprite().contents().name();
            }
        }
        return null;
    }

    /** Whether the face lies in the block's side and reaches its four edges. */
    private static boolean covers(BakedQuad quad, Direction side) {
        int[] data = quad.getVertices();
        int axis = side.getAxis().ordinal();
        float plane = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0F : 0.0F;
        float[] low = {1.0F, 1.0F, 1.0F};
        float[] high = {0.0F, 0.0F, 0.0F};
        for (int vertex = 0; vertex < data.length / STRIDE; vertex++) {
            for (int i = 0; i < 3; i++) {
                float at = Float.intBitsToFloat(data[vertex * STRIDE + i]);
                if (i == axis && Math.abs(at - plane) > EDGE) {
                    return false;
                }
                low[i] = Math.min(low[i], at);
                high[i] = Math.max(high[i], at);
            }
        }
        for (int i = 0; i < 3; i++) {
            if (i != axis && (low[i] > EDGE || high[i] < 1.0F - EDGE)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether {@code other}'s model draws what vanilla's {@code like} does: the same faces in the same places with the same sprites,
     * set as {@code like} is; true for vanilla's own block. A block made from vanilla's that keeps its model (a mod's own copy of
     * the grindstone) is worked at a station that shows vanilla's copy of the block; another look is not.
     */
    static boolean sameLook(BlockState other, BlockState like) {
        if (other.is(like.getBlock())) {
            return true;
        }
        return (Boolean) read("look", other, like, () -> readLook(other, like));
    }

    private static boolean readLook(BlockState other, BlockState like) {
        BlockState state = alike(other, like);
        try {
            java.util.Set<String> theirs = new java.util.HashSet<>();
            for (BakedQuad quad : quads(state)) {
                theirs.add(face(quad));
            }
            List<BakedQuad> own = quads(like);
            if (own.isEmpty()) {
                return false;
            }
            for (BakedQuad quad : own) {
                if (!theirs.contains(face(quad))) {
                    return false;
                }
            }
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    /** The block's own model: another mod's furnace shown open in the world is read as its mod made it. */
    private static BakedModel model(BlockState state) {
        BakedModel own = OpenFurnaceModel.own(state);
        return own != null ? own : Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
    }

    /** The faces of the block's model, every side; a random model's pick the same every time. */
    private static List<BakedQuad> quads(BlockState state) {
        BakedModel model = model(state);
        List<BakedQuad> all = new java.util.ArrayList<>();
        for (Direction side : Direction.values()) {
            all.addAll(model.getQuads(state, side, RandomSource.create(42L)));
        }
        all.addAll(model.getQuads(state, null, RandomSource.create(42L)));
        return all;
    }

    /** A face as drawn: its sprite and its corners, in 1/64 pixels, in a fixed order. */
    private static String face(BakedQuad quad) {
        int[] data = quad.getVertices();
        List<String> corners = new java.util.ArrayList<>(4);
        for (int vertex = 0; vertex < data.length / STRIDE; vertex++) {
            int at = vertex * STRIDE;
            corners.add(Math.round(Float.intBitsToFloat(data[at]) * 1024.0F) + "," + Math.round(Float.intBitsToFloat(data[at + 1]) * 1024.0F)
                    + "," + Math.round(Float.intBitsToFloat(data[at + 2]) * 1024.0F));
        }
        corners.sort(null);
        return quad.getSprite().contents().name() + "@" + String.join(";", corners);
    }

    /** The answer to {@code question} for the two states, read once while the models stay the same. */
    private static Object read(String question, BlockState other, BlockState like, java.util.function.Supplier<Object> reader) {
        Object now = Minecraft.getInstance().getModelManager().getMissingModel();
        if (models != now) {
            READ.clear();
            models = now;
        }
        String key = question + other + like;
        Object known = READ.get(key);
        if (known == null) {
            known = reader.get();
            READ.put(key, known);
        }
        return known;
    }

    /** {@code other} set as {@code like} is in every property the two share. */
    private static BlockState alike(BlockState other, BlockState like) {
        BlockState state = other;
        for (Property<?> property : like.getProperties()) {
            state = copy(state, like, property);
        }
        return state;
    }

    private static <T extends Comparable<T>> BlockState copy(BlockState state, BlockState like, Property<T> property) {
        return state.hasProperty(property) ? state.setValue(property, like.getValue(property)) : state;
    }
}
