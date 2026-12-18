package com.pockyl.handson_vanilla.client;

import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Another mod's furnace, smoker or blast furnace in the world, open as vanilla's is with this mod (the block stays a block
 * and always looks open): the model this mod gives vanilla's block of its kind (the built-in pack's hollows, grate, doors, or none
 * with {@code furnace_doors=false}) with its walls in the other furnace's own sprites, the look the station gives its copy. So the
 * block looks the same in the world and at the station.
 *
 * <p>Decided as the models bake, on the furnace's own model: only a plain one (read from a file: no connected textures, random
 * variants or parts by state, which change with the place) that is a full cube. Any other keeps its own model in the world, and the
 * station leaves it to its own screen ({@link FurnaceKind#worksAt}), so the two still agree. Its walls are the sprites of its
 * unlit model's faces, as the station's copy wears them.
 */
public class OpenFurnaceModel implements BakedModel {
    /** The model as it is, for a loader that needs nothing more of it. */
    public static final Factory PLAIN = OpenFurnaceModel::new;
    /** The furnaces of the last model bake. */
    private static volatile Bake current = new Bake();

    private final BakedModel own;
    private final BlockState state;
    private final FurnaceKind kind;
    /** Vanilla's open model, looked up when first drawn: a loader may not have it at hand while it wraps. */
    private final Supplier<BakedModel> open;
    private final Bake bake;
    /** The quads per side (six, then those of no side), made at the first draw, once every furnace of the bake is known. */
    private volatile List<BakedQuad>[] quads;

    protected OpenFurnaceModel(BakedModel own, BlockState state, FurnaceKind kind, Supplier<BakedModel> open, Bake bake) {
        this.own = own;
        this.state = state;
        this.kind = kind;
        this.open = open;
        this.bake = bake;
    }

    /** The model a loader wraps a furnace in: its own kind of this one. */
    @FunctionalInterface
    public interface Factory {
        OpenFurnaceModel make(BakedModel own, BlockState state, FurnaceKind kind, Supplier<BakedModel> open, Bake bake);
    }

    /** The furnaces of one model bake: their own plain models, and the sprites of their faces. */
    public static final class Bake {
        private final Map<BlockState, BakedModel> plain = new ConcurrentHashMap<>();
        private final Map<BlockState, FurnaceKind> kinds = new ConcurrentHashMap<>();
        private final Map<BlockState, Map<Direction, TextureAtlasSprite>> faces = new ConcurrentHashMap<>();
    }

    /** A new bake: what the station reads from now on. */
    public static Bake newBake() {
        Bake bake = new Bake();
        current = bake;
        return bake;
    }

    /**
     * The block states of other mods' furnaces the world may show open, by the id of their model: those the furnace stations take
     * by class or by the player's list (tags are the server's and come later), with the facing and the light vanilla's have, and
     * only while their station is on.
     */
    public static Map<ModelResourceLocation, BlockState> candidates() {
        Map<ModelResourceLocation, BlockState> all = new LinkedHashMap<>();
        for (FurnaceKind kind : FurnaceKind.values()) {
            if (!kind.on()) {
                continue;
            }
            for (Block block : kind.blocks().found()) {
                if (!block.defaultBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                        || !block.defaultBlockState().hasProperty(BlockStateProperties.LIT)) {
                    continue;
                }
                for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                    all.put(BlockModelShaper.stateToModelLocation(state), state);
                }
            }
        }
        return all;
    }

    /** The blocks of {@link #candidates()}. */
    public static List<Block> candidateBlocks() {
        return candidates().values().stream().map(BlockState::getBlock).distinct().toList();
    }

    /** Vanilla's block of the furnace's kind, facing and lit as it is: the model to open it as; null for no furnace. */
    public static BlockState vanilla(BlockState state) {
        FurnaceKind kind = kindOf(state);
        return kind == null ? null : kind.block().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, state.getValue(BlockStateProperties.HORIZONTAL_FACING))
                .setValue(BlockStateProperties.LIT, state.getValue(BlockStateProperties.LIT));
    }

    /**
     * The model {@code state} is drawn with: {@code own} (what the loader has for it, another mod's wrapper around it included), or
     * the open one when {@code plain}, the furnace's model as its file makes it, is a plain full cube. {@code open}: the model of
     * {@link #vanilla(BlockState)} in the same bake, asked for at the first draw.
     */
    public static BakedModel wrap(Bake bake, BlockState state, BakedModel own, BakedModel plain, Supplier<BakedModel> open,
            Factory factory) {
        FurnaceKind kind = kindOf(state);
        if (kind == null || own == null || open == null || !(plain instanceof SimpleBakedModel)) {
            return own;
        }
        Map<Direction, TextureAtlasSprite> faces = faces(plain, state);
        if (faces == null) {
            return own;
        }
        bake.plain.put(state, plain);
        bake.kinds.put(state, kind);
        bake.faces.put(state, faces);
        return factory.make(own, state, kind, open, bake);
    }

    private static FurnaceKind kindOf(BlockState state) {
        for (FurnaceKind kind : FurnaceKind.values()) {
            if (kind.on() && kind.blocks().found().contains(state.getBlock())) {
                return kind;
            }
        }
        return null;
    }

    /** The furnace's model as its mod made it, when the world shows it open; null otherwise. */
    static BakedModel own(BlockState state) {
        return current.plain.get(state);
    }

    /** The kind whose open model another mod's furnace shows in the world; null when it shows its own. */
    static FurnaceKind shown(BlockState state) {
        return current.kinds.get(state);
    }

    /**
     * The sprites of a full cube's faces, turned to the furnace's front: north its front, east the side on its right as the station
     * reads a north-facing furnace, up and down; null when a face is missing.
     */
    private static Map<Direction, TextureAtlasSprite> faces(BakedModel model, BlockState state) {
        if (!BlockMaterial.isCube(model, state)) {
            return null;
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Map<Direction, Direction> sides = Map.of(Direction.NORTH, facing, Direction.EAST, facing.getClockWise(), Direction.UP, Direction.UP,
                Direction.DOWN, Direction.DOWN);
        Map<Direction, TextureAtlasSprite> faces = new EnumMap<>(Direction.class);
        for (Map.Entry<Direction, Direction> side : sides.entrySet()) {
            for (Direction from : new Direction[] {side.getValue(), null}) {
                for (BakedQuad quad : model.getQuads(state, from, RandomSource.create(42L))) {
                    if (quad.getDirection() == side.getValue() && !faces.containsKey(side.getKey())) {
                        faces.put(side.getKey(), quad.getSprite());
                    }
                }
            }
        }
        return faces.size() == sides.size() ? faces : null;
    }

    /** The furnace's model as its mod made it, or as another mod wraps it. */
    public BakedModel own() {
        return own;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random) {
        List<BakedQuad>[] made = quads;
        if (made == null) {
            made = make();
            quads = made;
        }
        return made[side == null ? 6 : side.get3DDataValue()];
    }

    /** Vanilla's open model, its walls in the furnace's sprites: those of its unlit model, as the station's copy wears them. */
    private List<BakedQuad>[] make() {
        Map<Direction, TextureAtlasSprite> faces = new EnumMap<>(bake.faces.get(state));
        Map<Direction, TextureAtlasSprite> unlit = bake.faces.get(state.setValue(BlockStateProperties.LIT, false));
        if (unlit != null) {
            faces.putAll(unlit);
        }
        Map<ResourceLocation, TextureAtlasSprite> swap = new HashMap<>();
        kind.walls().forEach((wall, side) -> swap.put(wall, faces.get(side)));
        BlockState vanilla = vanilla(state);
        @SuppressWarnings("unchecked")
        List<BakedQuad>[] sides = new List[7];
        for (int i = 0; i < sides.length; i++) {
            Direction side = i < 6 ? Direction.from3DDataValue(i) : null;
            List<BakedQuad> made = new ArrayList<>();
            for (BakedQuad quad : open.get().getQuads(vanilla, side, RandomSource.create(42L))) {
                TextureAtlasSprite to = swap.get(quad.getSprite().contents().name());
                made.add(to == null ? quad : retextured(quad, to));
            }
            sides[i] = List.copyOf(made);
        }
        return sides;
    }

    /** The quad with {@code to} in place of its sprite, each corner on the same spot of the new sprite. */
    private static BakedQuad retextured(BakedQuad quad, TextureAtlasSprite to) {
        TextureAtlasSprite from = quad.getSprite();
        int[] data = quad.getVertices().clone();
        int step = data.length / 4;
        for (int i = 0; i < 4; i++) {
            int at = i * step + 4;
            float u = (Float.intBitsToFloat(data[at]) - from.getU0()) / (from.getU1() - from.getU0());
            float v = (Float.intBitsToFloat(data[at + 1]) - from.getV0()) / (from.getV1() - from.getV0());
            data[at] = Float.floatToRawIntBits(to.getU0() + u * (to.getU1() - to.getU0()));
            data[at + 1] = Float.floatToRawIntBits(to.getV0() + v * (to.getV1() - to.getV0()));
        }
        return new BakedQuad(data, quad.getTintIndex(), quad.getDirection(), to, quad.isShade());
    }

    @Override
    public boolean useAmbientOcclusion() {
        return open.get().useAmbientOcclusion();
    }

    @Override
    public boolean isGui3d() {
        return own.isGui3d();
    }

    @Override
    public boolean usesBlockLight() {
        return own.usesBlockLight();
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    @SuppressWarnings("deprecation")
    public TextureAtlasSprite getParticleIcon() {
        return own.getParticleIcon();
    }

    @Override
    @SuppressWarnings("deprecation")
    public ItemTransforms getTransforms() {
        return own.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return own.getOverrides();
    }
}
