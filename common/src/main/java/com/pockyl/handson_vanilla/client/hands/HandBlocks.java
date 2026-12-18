package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;

import com.pockyl.handson_vanilla.HandsOnVanilla;
import com.pockyl.handson_vanilla.client.BlockLists;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * Which blocks get a hand animation of a kind besides vanilla's own: other mods' chests, barrels, bookshelves... of another wood,
 * when they work as vanilla's. The same ways as the stations' ({@code StationBlocks}), joined per kind:
 * <ul>
 * <li>The player's list in {@code handson_vanilla-animations.properties} ({@code <kind>_blocks}): ids to add, {@code !}ids to
 * leave to the game.</li>
 * <li>Our own tag {@code handson_vanilla:hands/<kind>}, which a datapack fills.</li>
 * <li>The block's class: one made from vanilla's is of the kind, unless it {@link #handlesUse handles the click its own way} where
 * the hand foretells what the click does (the bookshelf's slot). The class wins over the tags.</li>
 * <li>The tags mods share ({@code c:}), for a block of no kind's class.</li>
 * </ul>
 * Whatever names it, a block gets the animation only with the state the animation reads (a chest's facing, a composter's level...),
 * so a block that is something else in the same tag keeps the game's own use.
 */
public enum HandBlocks {
    CHEST("chest", block -> block instanceof ChestBlock || block instanceof EnderChestBlock, block -> false,
            List.of(BlockStateProperties.HORIZONTAL_FACING), List.of(), "chests", "chests/wooden", "chests/trapped", "chests/ender",
            "wooden_chests"),
    BARREL("barrel", block -> block instanceof BarrelBlock, block -> false, List.of(BlockStateProperties.FACING, BlockStateProperties.OPEN),
            List.of(), "barrels", "barrels/wooden", "wooden_barrels"),
    // The hand goes for the slot the click hits by vanilla's split of the front: a shelf of its own split keeps the game's use.
    CHISELED_BOOKSHELF("chiseled_bookshelf", block -> block instanceof ChiseledBookShelfBlock,
            block -> handlesUse(block.getClass(), ChiseledBookShelfBlock.class), shelfProperties(), List.of(), "chiseled_bookshelves", "bookshelves"),
    COMPOSTER("composter", block -> block instanceof ComposterBlock, block -> false, List.of(ComposterBlock.LEVEL), List.of(),
            "composters"),
    JUKEBOX("jukebox", block -> block instanceof JukeboxBlock, block -> false, List.of(JukeboxBlock.HAS_RECORD), List.of(), "jukeboxes"),
    // Bees go home by vanilla's tag, so every mod's hive is in it.
    BEEHIVE("beehive", block -> block instanceof BeehiveBlock, block -> false, List.of(BeehiveBlock.HONEY_LEVEL),
            List.of(BlockTags.BEEHIVES), "beehives"),
    // No shared tags: vanilla's and the mods' door tags hold doors of every kind, sliding and folding ones too.
    DOOR("door", block -> block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock, block -> false,
            List.of(BlockStateProperties.OPEN), List.of());

    /**
     * The parameters of the click on a block, {@code useWithoutItem} and {@code useItemOn} (by type: their names differ between the
     * loaders).
     */
    private static final Class<?>[] USE_WITHOUT_ITEM = {BlockState.class, Level.class, BlockPos.class, Player.class,
            BlockHitResult.class};
    private static final Class<?>[] USE_ITEM_ON = {ItemStack.class, BlockState.class, Level.class, BlockPos.class, Player.class,
            InteractionHand.class, BlockHitResult.class};

    private final String id;
    private final Predicate<Block> kind;
    private final Predicate<Block> differs;
    private final List<Property<?>> needs;
    private final List<TagKey<Block>> tags;
    private volatile Set<Block> found;

    HandBlocks(String id, Predicate<Block> kind, Predicate<Block> differs, List<Property<?>> needs, List<TagKey<Block>> vanillaTags,
            String... common) {
        this.id = id;
        this.kind = kind;
        this.differs = differs;
        this.needs = needs;
        List<TagKey<Block>> all = new ArrayList<>(common.length == 0
                ? List.of(BlockLists.tag(HandsOnVanilla.MOD_ID, "hands/" + id)) : BlockLists.tags("hands/" + id, common));
        all.addAll(vanillaTags);
        this.tags = List.copyOf(all);
    }

    /** The kind's id, and the name of its list ({@code <id>_blocks}) and its own tag ({@code hands/<id>}). */
    public String id() {
        return id;
    }

    /** The tags that name blocks of the kind: our own first, then the shared ones. */
    public List<TagKey<Block>> tags() {
        return tags;
    }

    /** Whether a block in this state gets the kind's animation. */
    public boolean is(BlockState state) {
        if (!fits(state)) {
            return false;
        }
        Block block = state.getBlock();
        Boolean said = BlockLists.said(MotionConfig.blocks(this), BuiltInRegistries.BLOCK.getKey(block));
        if (said != null) {
            return said;
        }
        if (state.is(tags.get(0))) {
            return true;
        }
        if (kind.test(block)) {
            return found().contains(block);
        }
        for (HandBlocks other : values()) {
            if (other.kind.test(block)) {
                return false;
            }
        }
        for (int i = 1; i < tags.size(); i++) {
            if (state.is(tags.get(i))) {
                return true;
            }
        }
        return false;
    }

    /** Whether the state has all the kind's animation reads. */
    private boolean fits(BlockState state) {
        for (Property<?> property : needs) {
            if (!state.hasProperty(property)) {
                return false;
            }
        }
        return true;
    }

    /**
     * The blocks of the kind's class that work as vanilla's, vanilla's own included; looked up once, when first needed, long after
     * every block is registered. Other mods' are logged by mod, and those left to the game by id.
     */
    private Set<Block> found() {
        Set<Block> known = found;
        if (known == null) {
            Set<Block> some = new LinkedHashSet<>();
            Set<String> mods = new TreeSet<>();
            Set<String> left = new TreeSet<>();
            for (Block block : BuiltInRegistries.BLOCK) {
                if (!kind.test(block)) {
                    continue;
                }
                ResourceLocation key = BuiltInRegistries.BLOCK.getKey(block);
                if (differs.test(block)) {
                    left.add(key.toString());
                    continue;
                }
                some.add(block);
                if (!key.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE)) {
                    mods.add(key.getNamespace());
                }
            }
            known = Set.copyOf(some);
            found = known;
            if (!mods.isEmpty()) {
                HandsOnVanilla.LOGGER.info("The {} animation also plays at blocks of {}", id, mods);
            }
            if (!left.isEmpty()) {
                HandsOnVanilla.LOGGER.info("The {} animation leaves {} to the game: they handle the click their own way", id, left);
            }
        }
        return known;
    }

    /**
     * Whether a block of a class made from {@code base} handles the click its own way: its class, or one between it and
     * {@code base}, has a {@code useWithoutItem} or a {@code useItemOn} of its own.
     */
    public static boolean handlesUse(Class<?> of, Class<? extends Block> base) {
        for (Class<?> type = of; type != null && type != base && base.isAssignableFrom(type); type = type.getSuperclass()) {
            for (Method method : type.getDeclaredMethods()) {
                Class<?>[] parameters = method.getParameterTypes();
                if (method.getReturnType() == InteractionResult.class && Arrays.equals(parameters, USE_WITHOUT_ITEM)
                        || method.getReturnType() == ItemInteractionResult.class && Arrays.equals(parameters, USE_ITEM_ON)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<Property<?>> shelfProperties() {
        List<Property<?>> all = new ArrayList<>(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES);
        all.add(BlockStateProperties.HORIZONTAL_FACING);
        return List.copyOf(all);
    }
}
