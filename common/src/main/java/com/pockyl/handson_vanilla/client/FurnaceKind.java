package com.pockyl.handson_vanilla.client;

import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * What sets the furnaces worked by hand apart: the block, its menu and recipes, the station's switch, the door leaves of its scene
 * and how they sound, the grate that heats as the cooking goes. Everything else (slots, the fire's numbers, what flies in) is the
 * same station,
 * {@link FurnaceBehavior}. The models and scenes are named after {@link #id()}: {@code diegesis/<id>_body(_on)} and
 * {@code diegesis/scenes/<id>.json}; the world model replaces {@code minecraft:block/<id>(_on)}.
 */
public enum FurnaceKind {
    /** Two pairs of grille doors (mouth and firebox) that swing open along the front. */
    FURNACE("furnace", Blocks.FURNACE, MenuType.FURNACE, RecipeType.SMELTING, VanillaConfig::furnace,
            new Leaf[] {Leaf.side("mouth_door_right", 170.0F), Leaf.side("mouth_door_left", -170.0F),
                    Leaf.side("firebox_door_right", 170.0F), Leaf.side("firebox_door_left", -170.0F)},
            SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE, 1.2F, new Grate("furnace_grate_hot", 9.0F, 3.0F, 13.0F, 0.0F, 6.0F)),
    /** One iron-framed door over the smoking chamber, hinged on the viewer's left, swung out towards them like an oven's. */
    SMOKER("smoker", Blocks.SMOKER, MenuType.SMOKER, RecipeType.SMOKING, VanillaConfig::smoker,
            new Leaf[] {Leaf.side("door", -115.0F)},
            SoundEvents.IRON_DOOR_OPEN, SoundEvents.IRON_DOOR_CLOSE, 1.35F, new Grate("smoker_rack_hot", 8.0F, 3.0F, 13.0F, 0.0F, 6.0F)),
    /**
     * The iron hatch of vanilla's front, hinged at its foot, let down like an oven's door: lifted, it would turn its underside to
     * the camera, which the game shades dark.
     */
    BLAST_FURNACE("blast_furnace", Blocks.BLAST_FURNACE, MenuType.BLAST_FURNACE, RecipeType.BLASTING, VanillaConfig::blastFurnace,
            new Leaf[] {Leaf.foot("hatch", -95.0F)},
            SoundEvents.IRON_TRAPDOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE, 0.85F,
            new Grate("furnace_grate_hot", 7.0F, 4.0F, 13.0F, 1.0F, 6.0F));

    private final String id;
    private final Block block;
    private final MenuType<?> menu;
    private final RecipeType<? extends AbstractCookingRecipe> recipes;
    private final BooleanSupplier on;
    private final Leaf[] leaves;
    private final SoundEvent open;
    private final SoundEvent close;
    private final float pitch;
    private final Grate grate;

    FurnaceKind(String id, Block block, MenuType<?> menu, RecipeType<? extends AbstractCookingRecipe> recipes, BooleanSupplier on,
            Leaf[] leaves, SoundEvent open, SoundEvent close, float pitch, Grate grate) {
        this.id = id;
        this.block = block;
        this.menu = menu;
        this.recipes = recipes;
        this.on = on;
        this.leaves = leaves;
        this.open = open;
        this.close = close;
        this.pitch = pitch;
        this.grate = grate;
    }

    /**
     * The grate (the smoker's rack) things cook on, in the block model's pixels (front at z 0): its top, the part of it seen in the
     * hollow from x {@code left} to {@code right} and z {@code front} to {@code back}, and the sprite of its bars red-hot, laid out
     * as the grate's own texture is on its top (u along x, v along z), with the gaps clear.
     */
    record Grate(ResourceLocation texture, float top, float left, float right, float front, float back) {
        Grate(String texture, float top, float left, float right, float front, float back) {
            this(new ResourceLocation("handson_vanilla", "block/" + texture), top, left, right, front, back);
        }
    }

    /**
     * A door leaf of the scene: its node and how far it swings open, degrees about its hinge (the sign is the way it turns), about
     * the node's x axis (a hatch hinged at its foot) or y axis (a door hinged at its side).
     */
    record Leaf(String node, float openX, float openY) {
        static Leaf side(String node, float open) {
            return new Leaf(node, 0.0F, open);
        }

        static Leaf foot(String node, float open) {
            return new Leaf(node, open, 0.0F);
        }
    }

    /** The station's id, and the name of its block, models and scene. */
    public String id() {
        return id;
    }

    public Block block() {
        return block;
    }

    /** Which blocks are this kind's besides vanilla's: other mods' furnaces of other stone, by class, tags or the player's list. */
    StationBlocks blocks() {
        return switch (this) {
            case FURNACE -> StationBlocks.FURNACE;
            case SMOKER -> StationBlocks.SMOKER;
            case BLAST_FURNACE -> StationBlocks.BLAST_FURNACE;
        };
    }

    /**
     * The walls of the scene's copy of the block, one node and model ({@code <id>_<node>}) per texture of vanilla's block, and the
     * side of the block each is drawn from: another mod's furnace has its own sprites on them.
     */
    Map<String, Direction> shells() {
        Map<String, Direction> shells = new LinkedHashMap<>();
        shells.put("shell_front", Direction.NORTH);
        shells.put("shell_side", Direction.EAST);
        shells.put("shell_top", Direction.UP);
        if (this == SMOKER) {
            shells.put("shell_bottom", Direction.DOWN);
        }
        return shells;
    }

    /**
     * The sprites of vanilla's block that this mod's world model wears on its walls ({@code minecraft:block/furnace_front}...), each
     * with the side another mod's furnace gives its own from ({@link #shells}).
     */
    @SuppressWarnings("removal")
    public Map<ResourceLocation, Direction> walls() {
        Map<ResourceLocation, Direction> walls = new LinkedHashMap<>();
        shells().forEach((node, side) -> walls.put(new ResourceLocation(ResourceLocation.DEFAULT_NAMESPACE,
                "block/" + id + "_" + node.substring("shell_".length())), side));
        return walls;
    }

    /**
     * Whether the station works at {@code state}: vanilla's block, or another mod's that the world shows open in its own stone
     * ({@link OpenFurnaceModel}: a plain cube, as a furnace of another stone is), so that the scene's copy wears its sprites and the
     * block looks the same in the world and at the station. Any other keeps its own look and its own screen: the copy would show
     * vanilla's furnace in its place.
     */
    boolean worksAt(BlockState state) {
        return state.is(block) || material(state) != null;
    }

    /** The sprite of each side of {@code state}'s model, as it stands at the station; empty for vanilla's block; null for none. */
    Map<Direction, ResourceLocation> material(BlockState state) {
        if (state.is(block)) {
            return Map.of();
        }
        return OpenFurnaceModel.shown(state) == this ? BlockMaterial.cube(state, block.defaultBlockState()) : null;
    }

    MenuType<?> menu() {
        return menu;
    }

    RecipeType<? extends AbstractCookingRecipe> recipes() {
        return recipes;
    }

    /** Whether the station is on: off, the block is vanilla's (or a resource pack's) again and opens its vanilla screen. */
    public boolean on() {
        return on.getAsBoolean();
    }

    /** Whether it opens as a station: on since the game started, and not turned off since ({@link StationScreen}). */
    public boolean opens() {
        return on() && VanillaConfig.Switch.valueOf(name()).isOn();
    }

    Grate grate() {
        return grate;
    }

    Leaf[] leaves() {
        return leaves;
    }

    /** The scene nodes of its door leaves, named as the world model's door elements. */
    public java.util.List<String> doorNodes() {
        return java.util.Arrays.stream(leaves).map(Leaf::node).toList();
    }

    SoundEvent openSound() {
        return open;
    }

    SoundEvent closeSound() {
        return close;
    }

    /**
     * The doors' pitch: the furnace's small grille leaves sound higher than a trapdoor, the smoker's door a little higher still, the
     * blast furnace's heavy hatch lower.
     */
    float pitch() {
        return pitch;
    }

    /**
     * The furnace whose model this mod gives the block in {@code state}, or null: the vanilla block itself, and another mod's furnace
     * shown open in its own stone ({@link OpenFurnaceModel}, a plain cube like Quark's); only while its station is on.
     */
    public static FurnaceKind remodelled(BlockState state) {
        for (FurnaceKind kind : values()) {
            if (state.is(kind.block) && kind.on()) {
                return kind;
            }
        }
        return OpenFurnaceModel.shown(state);
    }

    /** The kind a block is of by its class (vanilla's furnace, smoker or blast furnace, or another mod's made from one); null for none. */
    static FurnaceKind ofClass(BlockState state) {
        StationBlocks station = StationBlocks.byClass(state.getBlock());
        for (FurnaceKind kind : values()) {
            if (kind.blocks() == station) {
                return kind;
            }
        }
        return null;
    }

    /** Whether any furnace station is on, so the built-in pack with their block states and models is needed. */
    public static boolean anyOn() {
        for (FurnaceKind kind : values()) {
            if (kind.on()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a file of the built-in pack ({@code blockstates/smoker.json}, {@code models/block/smoker_on.json}) is served: only those
     * of furnaces whose station is on.
     */
    public static boolean served(String path) {
        String name = path.substring(path.lastIndexOf('/') + 1);
        if (name.endsWith(".json")) {
            name = name.substring(0, name.length() - ".json".length());
        }
        for (FurnaceKind kind : values()) {
            if (name.equals(kind.id) || name.equals(kind.id + "_on")) {
                return kind.on();
            }
        }
        return false;
    }
}
