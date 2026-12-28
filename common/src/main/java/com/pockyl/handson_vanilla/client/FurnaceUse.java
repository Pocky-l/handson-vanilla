package com.pockyl.handson_vanilla.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * What a furnace can do with a stack, from the client's own recipes of its kind (smelting, smoking) and the fuel list: cook it (and
 * into what) or burn it. Stacks that can do neither stay out of the rows over the hotbar.
 */
final class FurnaceUse {
    private static final Map<RecipeType<?>, Map<Kind, ItemStack>> RESULTS = new HashMap<>();
    /** The items some recipe failed on, each told in the log once. */
    private static final Set<Item> FAILED = new HashSet<>();
    private static Level readFor;

    /**
     * An item with its tag: recipes are asked with a copy of the real stack, as the server's furnace asks them, for mods read the
     * tag there (Thirst Was Taken the purity of water).
     */
    private record Kind(Item item, CompoundTag tag) {
    }

    private FurnaceUse() {
    }

    /** Forgets what was read, once each time a furnace opens, as a server may send other recipes. */
    static void refresh() {
        RESULTS.clear();
        readFor = Minecraft.getInstance().level;
    }

    static boolean usable(RecipeType<? extends AbstractCookingRecipe> type, ItemStack stack) {
        return !stack.isEmpty() && (cooks(type, stack) || burns(stack));
    }

    static boolean burns(ItemStack stack) {
        return AbstractFurnaceBlockEntity.isFuel(stack);
    }

    static boolean cooks(RecipeType<? extends AbstractCookingRecipe> type, ItemStack stack) {
        return !result(type, stack).isEmpty();
    }

    /** What cooking one of {@code stack} gives in a furnace of this recipe type; empty when it does not cook there. */
    static ItemStack result(RecipeType<? extends AbstractCookingRecipe> type, ItemStack stack) {
        Level level = Minecraft.getInstance().level;
        if (stack.isEmpty() || level == null) {
            return ItemStack.EMPTY;
        }
        if (level != readFor) {
            refresh();
        }
        Map<Kind, ItemStack> results = RESULTS.computeIfAbsent(type, any -> new HashMap<>());
        ItemStack known = results.get(new Kind(stack.getItem(), stack.getTag()));
        if (known != null) {
            return known;
        }
        ItemStack one = stack.copyWithCount(1);
        // Kept by the tag as it is now, which the stack in the inventory may change later.
        Kind kind = new Kind(one.getItem(), one.getTag() == null ? null : one.getTag().copy());
        Optional<? extends AbstractCookingRecipe> recipe = asked(one, () -> level.getRecipeManager().getRecipeFor(type, new SimpleContainer(one), level),
                Optional.empty());
        ItemStack result = recipe.map(found -> found.getResultItem(level.registryAccess()).copy()).orElse(ItemStack.EMPTY);
        results.put(kind, result);
        return result;
    }

    /**
     * What the recipes answer about {@code stack}, or {@code none} where another mod's part in them fails. Every stack the player
     * carries is asked about here, which the game's own furnace never does: Thirst Was Taken fails on water without a tag, such
     * as a plain water bucket, and carrying one must not end the game.
     */
    private static <T> T asked(ItemStack stack, Supplier<? extends T> recipes, T none) {
        try {
            return recipes.get();
        } catch (RuntimeException exception) {
            if (FAILED.add(stack.getItem())) {
                HandsOnVanilla.LOGGER.warn("Another mod's cooking recipe failed on {}: it is taken for a thing that does not cook", stack, exception);
            }
            return none;
        }
    }

    /**
     * Every recipe of this type that cooks {@code stack}, with what it makes, in the order of Polymorph's list: other mods' and
     * datapacks' recipes before vanilla's, then by what they make. The first is what the furnace cooks until another is chosen.
     */
    static List<RecipeChoice.Option> matches(RecipeType<? extends AbstractCookingRecipe> type, ItemStack stack) {
        Level level = Minecraft.getInstance().level;
        if (stack.isEmpty() || level == null) {
            return List.of();
        }
        SimpleContainer one = new SimpleContainer(stack.copyWithCount(1));
        List<RecipeChoice.Option> options = new ArrayList<>();
        List<? extends AbstractCookingRecipe> recipes = asked(stack, () -> level.getRecipeManager().getRecipesFor(type, one, level), List.of());
        for (AbstractCookingRecipe recipe : recipes) {
            options.add(new RecipeChoice.Option(recipe.getId(), recipe.assemble(one, level.registryAccess())));
        }
        options.sort(Comparator.comparing((RecipeChoice.Option option) -> option.recipe().getNamespace().equals("minecraft"))
                .thenComparing(option -> BuiltInRegistries.ITEM.getKey(option.output().getItem())));
        return options;
    }
}
