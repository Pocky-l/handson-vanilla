package com.pockyl.handson_vanilla.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BlastFurnaceBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.EnchantmentTableBlock;
import net.minecraft.world.level.block.FletchingTableBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.SmithingTableBlock;
import net.minecraft.world.level.block.SmokerBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.state.BlockState;

import com.pockyl.diegesis.api.station.StationType;
import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Which blocks open a station besides vanilla's own: other mods' blocks of the same kind (a crafting table of another wood, a
 * furnace of another stone). The mod is client-side only and block tags come from the server, so three ways are joined:
 * <ul>
 * <li>Block tags, where the server has them: the station's own {@code handson_vanilla:stations/<station>}, which a datapack
 * fills, and the tags mods put their blocks in on 1.20.1 ({@code c:} and {@code forge:}, by the names they use).</li>
 * <li>The block's class, which needs nothing from the server: a block made from vanilla's (a {@code CraftingTableBlock}, a
 * {@code FurnaceBlock}...) is that station's. One that opens a menu of its own is answered by that menu: the station steps aside
 * and the mod's screen opens (Diegesis' {@code OTHER_MENU}).</li>
 * <li>The player's list in the config ({@code <station>_blocks}): ids to add, or with {@code !} to leave to their own screen.</li>
 * </ul>
 * A block the player listed goes where they said; otherwise its class wins over a tag that names it for another station, so a
 * smoker in a mod's {@code furnaces} tag is still worked as a smoker.
 */
public enum StationBlocks {
    CRAFTING_TABLE("crafting_table", Blocks.CRAFTING_TABLE,
            // The smithing and fletching tables are crafting tables to the game's code, with other uses.
            block -> block instanceof CraftingTableBlock && !(block instanceof SmithingTableBlock) && !(block instanceof FletchingTableBlock),
            "crafting_tables", "workbench", "workbenches", "player_workstations/crafting_tables"),
    FURNACE("furnace", Blocks.FURNACE, block -> block instanceof FurnaceBlock, "furnaces", "player_workstations/furnaces"),
    SMOKER("smoker", Blocks.SMOKER, block -> block instanceof SmokerBlock, "smokers"),
    BLAST_FURNACE("blast_furnace", Blocks.BLAST_FURNACE, block -> block instanceof BlastFurnaceBlock, "blast_furnaces"),
    STONECUTTER("stonecutter", Blocks.STONECUTTER, block -> block instanceof StonecutterBlock, "stonecutters"),
    SMITHING_TABLE("smithing_table", Blocks.SMITHING_TABLE, block -> block instanceof SmithingTableBlock, "smithing_tables"),
    GRINDSTONE("grindstone", Blocks.GRINDSTONE, block -> block instanceof GrindstoneBlock, "grindstones"),
    BREWING_STAND("brewing_stand", Blocks.BREWING_STAND, block -> block instanceof BrewingStandBlock, "brewing_stands"),
    ANVIL("anvil", Blocks.ANVIL, block -> block instanceof AnvilBlock, "anvils"),
    ENCHANTING_TABLE("enchanting_table", Blocks.ENCHANTING_TABLE, block -> block instanceof EnchantmentTableBlock, "enchanting_tables"),
    LECTERN("lectern", Blocks.LECTERN, block -> block instanceof LecternBlock, "lecterns"),
    LOOM("loom", Blocks.LOOM, block -> block instanceof LoomBlock, "looms"),
    CARTOGRAPHY_TABLE("cartography_table", Blocks.CARTOGRAPHY_TABLE, block -> block instanceof CartographyTableBlock,
            "cartography_tables");

    private final String id;
    private final Block vanilla;
    private final Predicate<Block> kind;
    private final List<TagKey<Block>> tags;
    private volatile Set<Block> found;

    StationBlocks(String id, Block vanilla, Predicate<Block> kind, String... common) {
        this.id = id;
        this.vanilla = vanilla;
        this.kind = kind;
        List<TagKey<Block>> all = new ArrayList<>();
        all.add(TagKey.create(Registries.BLOCK, new ResourceLocation(HandsOnVanilla.MOD_ID, "stations/" + id)));
        for (String name : common) {
            // The shared tags mods use on 1.20.1: Fabric's and Forge's.
            for (String namespace : new String[] {"c", "forge"}) {
                all.add(TagKey.create(Registries.BLOCK, new ResourceLocation(namespace, name)));
            }
        }
        this.tags = List.copyOf(all);
    }

    /** The station's id, and the name of its config key ({@code <id>_blocks}) and its own tag ({@code stations/<id>}). */
    public String id() {
        return id;
    }

    /** Vanilla's block of the station. */
    public Block vanilla() {
        return vanilla;
    }

    /** The tags that bind blocks to the station: its own first, then the shared ones. */
    public List<TagKey<Block>> tags() {
        return tags;
    }

    /**
     * Binds the station's blocks: vanilla's, other mods' of its kind and the player's (looked up once every block is registered),
     * and its tags; only those {@link #belongs} lets through open it.
     */
    public StationType.Builder bind(StationType.Builder station) {
        return bind(station, state -> true);
    }

    /**
     * {@link #bind(StationType.Builder)} for a station that shows its own copy of the block: of the blocks it finds, only those
     * {@code shown} lets through open it (vanilla's look, or one the copy can wear); the others keep their own screen, or go to
     * another station.
     */
    public StationType.Builder bind(StationType.Builder station, Predicate<BlockState> shown) {
        station.blocks(vanilla).blocks(this::found);
        tags.forEach(station::tag);
        return station.when(state -> belongs(state) && shown.test(state));
    }

    /**
     * Other mods' blocks of this station's kind (by their class) and the blocks the player added to it, vanilla's own left out.
     * Looked up once, when the station first needs it, long after every block is registered.
     */
    Set<Block> found() {
        Set<Block> known = found;
        if (known == null) {
            Set<Block> some = new LinkedHashSet<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                if (block != vanilla && belongs(block) && (kind.test(block) || listed(this, block))) {
                    some.add(block);
                }
            }
            known = Set.copyOf(some);
            found = known;
            if (!known.isEmpty()) {
                HandsOnVanilla.LOGGER.info("The {} station also works at {}", id, known.stream()
                        .map(block -> BuiltInRegistries.BLOCK.getKey(block).toString()).sorted().toList());
            }
        }
        return known;
    }

    /** Whether a block named by one of the station's ways opens this station: see the class comment for who wins. */
    public boolean belongs(BlockState state) {
        return belongs(state.getBlock());
    }

    private boolean belongs(Block block) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
        Boolean said = VanillaConfig.stationBlock(id, key);
        if (said != null) {
            return said;
        }
        for (StationBlocks other : values()) {
            if (other != this && Boolean.TRUE.equals(VanillaConfig.stationBlock(other.id, key))) {
                return false;
            }
        }
        StationBlocks byClass = byClass(block);
        return byClass == null || byClass == this;
    }

    /** The station a block is of by its class, vanilla's own included; null for none. */
    public static StationBlocks byClass(Block block) {
        for (StationBlocks station : values()) {
            if (station.kind.test(block)) {
                return station;
            }
        }
        return null;
    }

    private static boolean listed(StationBlocks station, Block block) {
        return Boolean.TRUE.equals(VanillaConfig.stationBlock(station.id, BuiltInRegistries.BLOCK.getKey(block)));
    }

    /**
     * The player's list for one station as the config writes it: ids to add, {@code !}ids to leave out, separated by commas or
     * spaces. Lower case; what is no id is reported and left out.
     */
    public static Set<String> parse(String station, String value) {
        Set<String> ids = new HashSet<>();
        for (String part : value.split("[,\\s]+")) {
            String entry = part.trim().toLowerCase(Locale.ROOT);
            if (entry.isEmpty()) {
                continue;
            }
            String id = entry.startsWith("!") ? entry.substring(1) : entry;
            if (ResourceLocation.tryParse(id) == null || !id.contains(":")) {
                HandsOnVanilla.LOGGER.warn("{}_blocks: {} is no block id (namespace:path), left out", station, entry);
                continue;
            }
            ids.add(entry);
        }
        return Set.copyOf(ids);
    }
}
