package com.pockyl.handson_vanilla.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.NonNullList;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Whether a stack can do anything in a crafting grid: an ingredient of a crafting recipe the client knows, or something the
 * special recipes take (a tool to repair, leather to dye, a map or a book to copy, a firework, a banner, a shield, a shulker
 * box, a lingering potion for arrows, an empty map or a book and quill to copy onto, a firework star's shape and fade, a decorated
 * pot's sherds), or what another mod's special recipe takes, alone or with one other stack the player carries (Aquaculture's fish
 * and fillet knife: such recipes list no ingredients). Stacks that can do nothing stay out of the rows over the hotbar.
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

    /** Reads the client's crafting recipes again; once each time a table opens, as a server may send others. */
    static void refresh() {
        INGREDIENTS.clear();
        MODDED_SPECIAL.clear();
        SPECIAL_USE.clear();
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        for (CraftingRecipe recipe : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (recipe.getIngredients().isEmpty() && !"minecraft".equals(recipe.getId().getNamespace())) {
                MODDED_SPECIAL.add(recipe);
            }
            for (Ingredient ingredient : recipe.getIngredients()) {
                for (ItemStack option : ingredient.getItems()) {
                    INGREDIENTS.add(option.getItem());
                }
            }
        }
    }

    static boolean usable(ItemStack stack) {
        if (INGREDIENTS.isEmpty()) {
            refresh();
        }
        Item item = stack.getItem();
        return INGREDIENTS.contains(item) || SPECIAL.contains(item) || stack.is(ItemTags.DECORATED_POT_INGREDIENTS)
                || stack.isDamageableItem() || item instanceof DyeableLeatherItem
                || item instanceof BannerItem || item instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock
                || moddedSpecial(stack);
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
        Inventory inventory = player.getInventory();
        List<ItemStack> others = new ArrayList<>();
        others.add(ItemStack.EMPTY);
        for (ItemStack other : inventory.items) {
            if (!other.isEmpty() && other != stack) {
                others.add(other);
            }
        }
        for (ItemStack other : inventory.offhand) {
            if (!other.isEmpty() && other != stack) {
                others.add(other);
            }
        }
        boolean use = false;
        Grid grid = new Grid();
        search:
        for (CraftingRecipe recipe : MODDED_SPECIAL) {
            for (ItemStack other : others) {
                grid.set(stack, other);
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

    /** A 3 x 3 grid holding one or two single items, to ask a recipe whether it takes them. */
    private static final class Grid implements CraftingContainer {
        private final NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);

        void set(ItemStack first, ItemStack second) {
            items.clear();
            items.set(0, first.copyWithCount(1));
            items.set(1, second.isEmpty() ? ItemStack.EMPTY : second.copyWithCount(1));
        }

        @Override
        public int getWidth() {
            return 3;
        }

        @Override
        public int getHeight() {
            return 3;
        }

        @Override
        public List<ItemStack> getItems() {
            return List.copyOf(items);
        }

        @Override
        public int getContainerSize() {
            return items.size();
        }

        @Override
        public boolean isEmpty() {
            return items.stream().allMatch(ItemStack::isEmpty);
        }

        @Override
        public ItemStack getItem(int slot) {
            return items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            return ContainerHelper.removeItem(items, slot, amount);
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return ContainerHelper.takeItem(items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            items.set(slot, stack);
        }

        @Override
        public void setChanged() {
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }

        @Override
        public void clearContent() {
            items.clear();
        }

        @Override
        public void fillStackedContents(StackedContents contents) {
            for (ItemStack stack : items) {
                contents.accountSimpleStack(stack);
            }
        }
    }
}
