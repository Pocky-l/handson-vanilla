package com.pockyl.handson_vanilla.client;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Another mod's furnace, smoker or blast furnace in the world, open as vanilla's is with this mod (the block stays a block
 * and always looks open): the model this mod gives vanilla's block of its kind (the built-in pack's hollows, grate, doors, or none
 * with {@code furnace_doors=false}) with its walls in the other furnace's own sprites, the look the station gives its copy. So the
 * block looks the same in the world and at the station.
 *
 * <p>Decided as the models bake, on the furnace's own model: only a plain one (one part read from a file: no connected textures,
 * random variants or parts by state, which change with the place) that is a full cube. Any other keeps its own model in the world, and the
 * station leaves it to its own screen ({@link FurnaceKind#worksAt}), so the two still agree. Its walls are the sprites of its
 * unlit model's faces, as the station's copy wears them.
 */
public class OpenFurnaceModel implements BlockStateModel {
    /** The model as it is, for a loader that needs nothing more of it. */
    public static final Factory PLAIN = OpenFurnaceModel::new;
    /** The furnaces of the last model bake. */
    private static volatile Bake current = new Bake();

    private final BlockStateModel own;
    private final BlockState state;
    private final FurnaceKind kind;
    /** Vanilla's open model, looked up when first drawn: a loader may not have it at hand while it wraps. */
    private final Supplier<BlockStateModel> open;
    private final Bake bake;
    /** The parts, made at the first draw, once every furnace of the bake is known. */
    private volatile List<BlockStateModelPart> parts;

    protected OpenFurnaceModel(BlockStateModel own, BlockState state, FurnaceKind kind, Supplier<BlockStateModel> open, Bake bake) {
        this.own = own;
        this.state = state;
        this.kind = kind;
        this.open = open;
        this.bake = bake;
    }

    /** The model a loader wraps a furnace in: its own kind of this one. */
    @FunctionalInterface
    public interface Factory {
        OpenFurnaceModel make(BlockStateModel own, BlockState state, FurnaceKind kind, Supplier<BlockStateModel> open, Bake bake);
    }

    /** The furnaces of one model bake: their own plain models, and the sprites of their faces. */
    public static final class Bake {
        private final Map<BlockState, BlockStateModel> plain = new ConcurrentHashMap<>();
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
     * The block states of other mods' furnaces the world may show open: those the furnace stations take by class or by the player's
     * list (tags are the server's and come later), with the facing and the light vanilla's have, and only while their station is on.
     */
    public static Set<BlockState> candidates() {
        Set<BlockState> all = new LinkedHashSet<>();
        for (FurnaceKind kind : FurnaceKind.values()) {
            if (!kind.on()) {
                continue;
            }
            for (Block block : kind.blocks().found()) {
                if (!block.defaultBlockState().hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                        || !block.defaultBlockState().hasProperty(BlockStateProperties.LIT)) {
                    continue;
                }
                all.addAll(block.getStateDefinition().getPossibleStates());
            }
        }
        return all;
    }

    /** The blocks of {@link #candidates()}. */
    public static List<Block> candidateBlocks() {
        return candidates().stream().map(BlockState::getBlock).distinct().toList();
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
    public static BlockStateModel wrap(Bake bake, BlockState state, BlockStateModel own, BlockStateModel plain,
            Supplier<BlockStateModel> open, Factory factory) {
        FurnaceKind kind = kindOf(state);
        if (kind == null || own == null || open == null || !(plain instanceof SingleVariant)
                || !(parts(plain).getFirst() instanceof SimpleModelWrapper)) {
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
    static BlockStateModel own(BlockState state) {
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
    private static Map<Direction, TextureAtlasSprite> faces(BlockStateModel model, BlockState state) {
        if (!BlockMaterial.isCube(model, state)) {
            return null;
        }
        List<BlockStateModelPart> parts = parts(model);
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Map<Direction, Direction> sides = Map.of(Direction.NORTH, facing, Direction.EAST, facing.getClockWise(), Direction.UP, Direction.UP,
                Direction.DOWN, Direction.DOWN);
        Map<Direction, TextureAtlasSprite> faces = new EnumMap<>(Direction.class);
        for (Map.Entry<Direction, Direction> side : sides.entrySet()) {
            for (Direction from : new Direction[] {side.getValue(), null}) {
                for (BlockStateModelPart part : parts) {
                    for (BakedQuad quad : part.getQuads(from)) {
                        if (quad.direction() == side.getValue() && !faces.containsKey(side.getKey())) {
                            faces.put(side.getKey(), quad.materialInfo().sprite());
                        }
                    }
                }
            }
        }
        return faces.size() == sides.size() ? faces : null;
    }

    /** The parts of a model as the chunks pick them, with the same seed every time. */
    private static List<BlockStateModelPart> parts(BlockStateModel model) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), parts);
        return parts;
    }

    /** The furnace's model as its mod made it, or as another mod wraps it. */
    public BlockStateModel own() {
        return own;
    }

    @Override
    public void collectParts(RandomSource random, List<BlockStateModelPart> into) {
        into.addAll(made());
    }

    private List<BlockStateModelPart> made() {
        List<BlockStateModelPart> made = parts;
        if (made == null) {
            made = make();
            parts = made;
        }
        return made;
    }

    /** Vanilla's open model, its walls in the furnace's sprites: those of its unlit model, as the station's copy wears them. */
    private List<BlockStateModelPart> make() {
        Map<Direction, TextureAtlasSprite> faces = new EnumMap<>(bake.faces.get(state));
        Map<Direction, TextureAtlasSprite> unlit = bake.faces.get(state.setValue(BlockStateProperties.LIT, false));
        if (unlit != null) {
            faces.putAll(unlit);
        }
        Map<Identifier, TextureAtlasSprite> swap = new HashMap<>();
        kind.walls().forEach((wall, side) -> swap.put(wall, faces.get(side)));
        List<BlockStateModelPart> made = new ArrayList<>();
        for (BlockStateModelPart part : parts(open.get())) {
            QuadCollection.Builder quads = new QuadCollection.Builder();
            for (Direction side : Direction.values()) {
                for (BakedQuad quad : part.getQuads(side)) {
                    quads.addCulledFace(side, swapped(quad, swap));
                }
            }
            for (BakedQuad quad : part.getQuads(null)) {
                quads.addUnculledFace(swapped(quad, swap));
            }
            made.add(new SimpleModelWrapper(quads.build(), part.useAmbientOcclusion(), particleMaterial()));
        }
        return List.copyOf(made);
    }

    private BakedQuad swapped(BakedQuad quad, Map<Identifier, TextureAtlasSprite> swap) {
        TextureAtlasSprite to = swap.get(quad.materialInfo().sprite().contents().name());
        return to == null ? quad : retextured(quad, to, uvs(quad, to));
    }

    /** The quad's corners' texture coordinates moved from its sprite to {@code to}, each on the same spot. */
    private static long[] uvs(BakedQuad quad, TextureAtlasSprite to) {
        TextureAtlasSprite from = quad.materialInfo().sprite();
        long[] uvs = new long[4];
        for (int i = 0; i < 4; i++) {
            long uv = quad.packedUV(i);
            float u = (UVPair.unpackU(uv) - from.getU0()) / (from.getU1() - from.getU0());
            float v = (UVPair.unpackV(uv) - from.getV0()) / (from.getV1() - from.getV0());
            uvs[i] = UVPair.pack(to.getU0() + u * (to.getU1() - to.getU0()), to.getV0() + v * (to.getV1() - to.getV0()));
        }
        return uvs;
    }

    /**
     * The quad with {@code to} in place of its sprite and {@code uvs} as its corners' coordinates, drawn in the layer and the way it
     * was; a loader keeps its own data.
     */
    protected BakedQuad retextured(BakedQuad quad, TextureAtlasSprite to, long[] uvs) {
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), uvs[0], uvs[1], uvs[2], uvs[3],
                quad.direction(), material(quad.materialInfo(), to));
    }

    /** {@code info} with {@code to} as its sprite. */
    protected static BakedQuad.MaterialInfo material(BakedQuad.MaterialInfo info, TextureAtlasSprite to) {
        return new BakedQuad.MaterialInfo(to, info.layer(), info.itemRenderType(), info.itemGlintRenderType(),
                info.itemGlintSpecialRenderType(), info.tintIndex(), info.shadeDirectionOverride(), info.lightEmission());
    }

    @Override
    public Material.Baked particleMaterial() {
        return own.particleMaterial();
    }

    @Override
    public @BakedQuad.MaterialFlags int materialFlags() {
        int flags = 0;
        for (BlockStateModelPart part : made()) {
            flags |= part.materialFlags();
        }
        return flags;
    }
}
