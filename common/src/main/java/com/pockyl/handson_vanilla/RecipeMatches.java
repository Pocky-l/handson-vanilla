package com.pockyl.handson_vanilla;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

/**
 * Which ingredients of each recipe a pool of stacks holds, remembered from one pool to the next: when the pool changes, only the
 * recipes that take one of the stacks that changed are matched again. Recipes are told apart as objects.
 */
public final class RecipeMatches<R> {
    /** Which of a recipe's ingredients are there, one stack's item for each, and how many are not. */
    public record Match(boolean[] found, int missing) {
    }

    /** A stack that came, went, or changed its count or place; {@code least}: how many there were both before and after. */
    private record Change(ItemStack stack, int least) {
    }

    private final Function<R, List<Ingredient>> ingredients;
    private final Map<R, Match> known = new IdentityHashMap<>();
    private List<ItemStack> pool = List.of();

    public RecipeMatches(Function<R, List<Ingredient>> ingredients) {
        this.ingredients = ingredients;
    }

    /** The stacks to match with from now on, each kind once; they are kept, so nobody may change them afterwards. */
    public void pool(List<ItemStack> stacks) {
        List<Change> changes = changes(pool, stacks);
        pool = stacks;
        if (!changes.isEmpty()) {
            known.keySet().removeIf(recipe -> touched(ingredients.apply(recipe), changes));
        }
    }

    public Match of(R recipe) {
        return known.computeIfAbsent(recipe, it -> match(ingredients.apply(it), pool));
    }

    public static Match match(List<Ingredient> ingredients, List<ItemStack> pool) {
        int[] left = pool.stream().mapToInt(ItemStack::getCount).toArray();
        boolean[] found = new boolean[ingredients.size()];
        int missing = 0;
        for (int i = 0; i < found.length; i++) {
            if (ingredients.get(i).isEmpty()) {
                // A gap in a shaped recipe's grid needs nothing.
                found[i] = true;
                continue;
            }
            for (int stack = 0; stack < left.length && !found[i]; stack++) {
                if (left[stack] > 0 && ingredients.get(i).test(pool.get(stack))) {
                    left[stack]--;
                    found[i] = true;
                }
            }
            missing += found[i] ? 0 : 1;
        }
        return new Match(found, missing);
    }

    private static boolean touched(List<Ingredient> ingredients, List<Change> changes) {
        for (Change change : changes) {
            // As many as the recipe has ingredients never run out, however many more there are.
            if (change.least() >= ingredients.size()) {
                continue;
            }
            for (Ingredient ingredient : ingredients) {
                if (!ingredient.isEmpty() && ingredient.test(change.stack())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The stacks are taken in the pool's order, so those not told here must also stand in the same order as before. */
    private static List<Change> changes(List<ItemStack> before, List<ItemStack> now) {
        List<Change> changes = new ArrayList<>();
        boolean[] stayed = new boolean[before.size()];
        int last = -1;
        for (ItemStack stack : now) {
            int was = 0;
            while (was < stayed.length && !ItemStack.isSameItemSameComponents(before.get(was), stack)) {
                was++;
            }
            if (was == stayed.length) {
                changes.add(new Change(stack, 0));
                continue;
            }
            stayed[was] = true;
            int count = before.get(was).getCount();
            if (was < last) {
                changes.add(new Change(stack, 0));
            } else if (count != stack.getCount()) {
                changes.add(new Change(stack, Math.min(count, stack.getCount())));
            }
            last = Math.max(last, was);
        }
        for (int i = 0; i < stayed.length; i++) {
            if (!stayed[i]) {
                changes.add(new Change(before.get(i), 0));
            }
        }
        return changes;
    }
}
