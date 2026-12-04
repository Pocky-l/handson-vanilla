package com.pockyl.handson_vanilla.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.recipebook.RecipeCollection;
import net.minecraft.client.gui.screens.recipebook.SearchRecipeBookCategory;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.RecipeDisplayEntry;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Whether a stack can do anything in a crafting grid: an ingredient of a crafting recipe the client knows ({@link #refresh}), or
 * something the special recipes take (a tool to repair, leather to dye, a dye, a map or a book to copy, a firework, a banner, a
 * shield, a shulker box, a lingering potion for arrows, an empty map
 * or a book and quill to copy onto, a firework star's shape and fade, a decorated pot's sherds), or what another mod's special
 * recipe takes, alone or with one other stack the player carries (Aquaculture's fish and fillet knife; singleplayer only, as
 * a server sends no recipes). Stacks that can do nothing stay out of the rows over the hotbar.
 */
final class CraftingUse {
    private static final Set<Item> SPECIAL = Set.of(Items.FILLED_MAP, Items.WRITTEN_BOOK, Items.FIREWORK_STAR, Items.FIREWORK_ROCKET,
            Items.LINGERING_POTION, Items.SHIELD, Items.SUSPICIOUS_STEW, Items.MAP, Items.WRITABLE_BOOK, Items.FIRE_CHARGE,
            Items.SKELETON_SKULL, Items.WITHER_SKELETON_SKULL, Items.ZOMBIE_HEAD, Items.PLAYER_HEAD, Items.CREEPER_HEAD, Items.DRAGON_HEAD,
            Items.PIGLIN_HEAD);

    private static final Set<Item> INGREDIENTS = new HashSet<>();
    /** Other mods' special recipes (no ingredients listed): asked by trying the stack in a grid. */
    private static final List<CraftingRecipe> MODDED_SPECIAL = new ArrayList<>();
    /** What those recipes answered for an item since the table opened. */
    private static final Map<Item, Boolean> SPECIAL_USE = new HashMap<>();

    private CraftingUse() {
    }

    /**
     * Reads the crafting recipes again, once each time a table opens, as a server may send others: those of the player's recipe book
     * (since Minecraft 1.21.2 a client knows no others), or every one in a world played alone, from the game's own server.
     */
    static void refresh() {
        INGREDIENTS.clear();
        MODDED_SPECIAL.clear();
        SPECIAL_USE.clear();
        collectModdedSpecial();
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        var server = minecraft.getSingleplayerServer();
        if (server != null) {
            for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
                if (recipe.value() instanceof CraftingRecipe crafting && !crafting.placementInfo().isImpossibleToPlace()) {
                    crafting.placementInfo().ingredients().forEach(CraftingUse::add);
                }
            }
            return;
        }
        for (RecipeCollection collection : minecraft.player.getRecipeBook().getCollection(SearchRecipeBookCategory.CRAFTING)) {
            for (RecipeDisplayEntry entry : collection.getRecipes()) {
                entry.craftingRequirements().ifPresent(ingredients -> ingredients.forEach(CraftingUse::add));
            }
        }
    }

    private static void add(Ingredient ingredient) {
        ingredient.items().forEach(item -> INGREDIENTS.add(item.value()));
    }

    static boolean usable(ItemStack stack) {
        if (INGREDIENTS.isEmpty()) {
            refresh();
        }
        Item item = stack.getItem();
        // Leather to dye: the items a cauldron washes the dye off (Minecraft 1.21.1's dyeable tag).
        return INGREDIENTS.contains(item) || SPECIAL.contains(item) || stack.is(ItemTags.DECORATED_POT_INGREDIENTS)
                || stack.isDamageableItem()
                || stack.is(ItemTags.CAULDRON_CAN_REMOVE_DYE) || stack.is(ItemTags.DYES)
                || item instanceof BannerItem || item instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock
                || moddedSpecial(stack);
    }

    /**
     * Other mods' special recipes: they list no ingredients, so a stack is tried in a grid to know whether they take it. Only in
     * singleplayer, from the game's own server: since Minecraft 1.21.2 a server sends a client no recipes.
     */
    private static void collectModdedSpecial() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        if (server == null) {
            return;
        }
        for (RecipeHolder<?> recipe : server.getRecipeManager().getRecipes()) {
            if (recipe.value() instanceof CraftingRecipe crafting && crafting.placementInfo().isImpossibleToPlace()
                    && !"minecraft".equals(recipe.id().identifier().getNamespace())) {
                MODDED_SPECIAL.add(crafting);
            }
        }
    }

    /**
     * Whether another mod's special recipe takes {@code stack}, alone or with one other stack the player carries. Remembered per
     * item until the next table opens.
     */
    private static boolean moddedSpecial(ItemStack stack) {
        if (MODDED_SPECIAL.isEmpty() || stack.isEmpty()) {
            return false;
        }
        Boolean known = SPECIAL_USE.get(stack.getItem());
        if (known != null) {
            return known;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return false;
        }
        List<ItemStack> others = new ArrayList<>();
        others.add(ItemStack.EMPTY);
        for (ItemStack other : player.getInventory().getNonEquipmentItems()) {
            if (!other.isEmpty() && other != stack) {
                others.add(other);
            }
        }
        if (!player.getOffhandItem().isEmpty() && player.getOffhandItem() != stack) {
            others.add(player.getOffhandItem());
        }
        boolean use = false;
        search:
        for (CraftingRecipe recipe : MODDED_SPECIAL) {
            for (ItemStack other : others) {
                CraftingInput grid = CraftingInput.of(3, 3, List.of(stack.copyWithCount(1),
                        other.isEmpty() ? ItemStack.EMPTY : other.copyWithCount(1), ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY,
                        ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
                try {
                    if (recipe.matches(grid, minecraft.level)) {
                        use = true;
                        break search;
                    }
                } catch (RuntimeException e) {
                    // A recipe that cannot be asked this way takes nothing here.
                    break;
                }
            }
        }
        SPECIAL_USE.put(stack.getItem(), use);
        return use;
    }
}
