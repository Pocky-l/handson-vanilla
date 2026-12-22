package com.pockyl.handson_vanilla.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import com.pockyl.handson_vanilla.BookMath;
import com.pockyl.handson_vanilla.RecipeMatches;
import com.pockyl.handson_vanilla.RecipeParts;
import com.pockyl.handson_vanilla.client.hands.DoorSwing;
import com.pockyl.handson_vanilla.client.hands.ShelfMath;

/**
 * The recipe book's arithmetic, checked on a server: the mod is client-side only, and what a server does with its clicks is
 * tested in Diegesis (MenuGameTests). Each loader registers these in its own way (Forge {@code ModGameTests}, Fabric
 * {@code FabricGameTests}).
 */
public final class BookTests {
    private BookTests() {
    }

    /** The book's arrows and wheel: kept within the list, round the ends only when asked, nothing to turn with one page. */
    public static void bookTurns(GameTestHelper helper) {
        helper.assertTrue(BookMath.turned(0, -1, 5, false) == 0, "back from the first page stays");
        helper.assertTrue(BookMath.turned(4, 1, 5, false) == 4, "on from the last page stays");
        helper.assertTrue(BookMath.turned(4, 1, 5, true) == 0, "a click on from the last page goes to the first");
        helper.assertTrue(BookMath.turned(0, -1, 5, true) == 4, "a click back from the first page goes to the last");
        helper.assertTrue(BookMath.turned(2, 1, 5, false) == 3, "a turn on");
        helper.assertTrue(BookMath.turned(0, 1, 1, true) == 0, "one page has nothing to turn");
        helper.succeed();
    }

    /** A held arrow: one page at once, a wait, then quicker and quicker. */
    public static void bookLeafing(GameTestHelper helper) {
        helper.assertTrue(BookMath.turnsDue(0.0F) == 1, "one page at once");
        helper.assertTrue(BookMath.turnsDue(0.3F) == 1, "then a wait");
        helper.assertTrue(BookMath.turnsDue(0.36F) == 2, "then it goes on");
        int atOneAndAHalf = BookMath.turnsDue(1.5F);
        helper.assertTrue(atOneAndAHalf >= 9 && atOneAndAHalf <= 12, "about ten pages in a second and a half: " + atOneAndAHalf);
        helper.assertTrue(BookMath.turnsDue(2.5F) - atOneAndAHalf >= 15, "faster after that");
        helper.assertTrue(BookMath.repeatDue(0.36F, 1) && !BookMath.repeatDue(0.36F, 2), "one turn per page due");
        helper.succeed();
    }

    /** The book's search: every word in the name or the id, case aside. */
    public static void bookSearch(GameTestHelper helper) {
        helper.assertTrue(BookMath.matches("oak st", "Oak Stairs", "minecraft:oak_stairs"), "words of the name");
        helper.assertTrue(BookMath.matches("create", "Shaft", "create:shaft"), "the mod of the id");
        helper.assertTrue(BookMath.matches("", "Stick", "minecraft:stick"), "nothing typed finds all");
        helper.assertTrue(!BookMath.matches("birch", "Oak Stairs", "minecraft:oak_stairs"), "another wood is not found");
        helper.assertTrue(BookMath.matches("STICK", "Sticky Piston", "minecraft:sticky_piston"), "case aside");
        helper.succeed();
    }

    /**
     * A gap in a shaped recipe's grid (no ingredient at all since Minecraft 1.21.2) reads as an ingredient of nothing: the crafting
     * table's book reads every place of its pages as it opens, and one that throws leaves it blank.
     */
    public static void bookGapReadsEmpty(GameTestHelper helper) {
        Ingredient gap = RecipeParts.NOTHING;
        helper.assertTrue(RecipeParts.items(gap).length == 0, "a gap lists no items");
        helper.assertTrue(gap.isEmpty(), "a gap is empty");
        helper.assertTrue(!gap.test(new ItemStack(Items.STONE)) && !gap.test(ItemStack.EMPTY), "a gap takes nothing");
        helper.succeed();
    }

    /** A door's leaf goes round its hinge with the hand on it, and is pulled when it comes to the player. */
    public static void doorSwings(GameTestHelper helper) {
        AABB shut = new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 0.1875);
        AABB open = new AABB(0.0, 0.0, 0.0, 0.1875, 1.0, 1.0);
        Vec3 touched = new Vec3(0.9, 0.5, 0.09375);
        DoorSwing swing = DoorSwing.of(shut, open);
        helper.assertTrue(swing != null && swing.at(touched, 0.0).distanceTo(touched) < 1.0e-6, "it begins where it was touched");
        helper.assertTrue(swing.at(touched, 1.0).distanceTo(new Vec3(0.09375, 0.5, 0.9)) < 1.0e-6, "and ends on the open leaf");
        helper.assertTrue(swing.comesTo(new Vec3(0.5, 1.6, 2.0), touched), "pulled from the side it opens to");
        helper.assertTrue(!swing.comesTo(new Vec3(0.5, 1.6, -2.0), touched), "pushed from the other");
        AABB hatch = new AABB(0.0, 0.0, 0.0, 1.0, 0.1875, 1.0);
        AABB raised = new AABB(0.0, 0.0, 0.8125, 1.0, 1.0, 1.0);
        Vec3 up = DoorSwing.of(hatch, raised).at(new Vec3(0.5, 0.09375, 0.1), 1.0);
        helper.assertTrue(up.y > 0.8 && up.z > 0.8, "a trapdoor's edge goes up: " + up);
        helper.assertTrue(DoorSwing.of(shut, shut) == null, "a leaf that stays goes nowhere");
        Vec3 middle = new Vec3(0.5, 0.5, 0.5);
        Vec3 gate = DoorSwing.ofGate(middle, Direction.SOUTH, true, new Vec3(0.6, 0.6, 0.5)).at(new Vec3(0.6, 0.6, 0.5), 1.0);
        helper.assertTrue(gate.z > 0.8 && gate.x > 0.9, "a gate's leaf opens to where it faces, on its own post: " + gate);
        helper.succeed();
    }

    /** The chiseled bookshelf's slots: the middle of each slot's book lies in that slot, whichever way the shelf faces. */
    public static void shelfSlots(GameTestHelper helper) {
        BlockPos pos = new BlockPos(-3, 70, 12);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int slot = 0; slot < ShelfMath.SLOTS; slot++) {
                int found = ShelfMath.slot(pos, facing, facing, ShelfMath.middle(pos, facing, slot));
                helper.assertTrue(found == slot, "slot " + slot + " facing " + facing + " is found, not " + found);
            }
            helper.assertTrue(ShelfMath.slot(pos, facing, facing.getOpposite(), Vec3.atCenterOf(pos)) == -1, "no slot at the back");
            helper.assertTrue(ShelfMath.doubtful(pos, facing, ShelfMath.on(pos, facing, 11.5, 4.0))
                    && !ShelfMath.doubtful(pos, facing, ShelfMath.on(pos, facing, 10.5, 4.0)), "the pixel mods split otherwise is doubtful");
            // A slot of another mod's split, 8 by 5 pixels at the top right: its texture laid on as it sits, then mirrored.
            float[] plain = corners(facing, 8, 0, 16, 5, false);
            float[] box = ShelfMath.plain(facing, plain);
            helper.assertTrue(box != null && near(box[0], 8) && near(box[1], 0) && near(box[2], 16) && near(box[3], 5),
                    "a slot's part is found where it sits facing " + facing);
            helper.assertTrue(ShelfMath.plain(facing, corners(facing, 8, 0, 16, 5, true)) == null, "a mirrored texture tells nothing");
        }
        // The book: where the filled picture differs from the empty one; clear pixels of any colour are the same.
        int[] book = ShelfMath.differs(0, 0, 16, 16, (x, y) -> x >= 3 && x < 7 && y >= 2 && y < 6 ? 0xFF2040A0 : 0xFF000000,
                (x, y) -> 0xFF000000);
        helper.assertTrue(book != null && book[0] == 3 && book[1] == 2 && book[2] == 7 && book[3] == 6, "the book's pixels are found");
        helper.assertTrue(ShelfMath.differs(0, 0, 16, 16, (x, y) -> 0x00FFFFFF, (x, y) -> 0x00000000) == null, "clear is clear");
        helper.assertTrue(ShelfMath.differs(8, 0, 16, 5, (x, y) -> x < 8 ? 0xFFFFFFFF : 0xFF000000, (x, y) -> 0xFF000000) == null,
                "only the slot's own pixels count");
        helper.succeed();
    }

    /** What can be made, remembered while the inventory changes, is always what matching every recipe anew gives. */
    public static void bookMatches(GameTestHelper helper) {
        Random random = new Random(7L);
        Item[] items = {Items.STICK, Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.COBBLESTONE, Items.IRON_INGOT, Items.GOLD_INGOT,
                Items.STRING, Items.REDSTONE, Items.DIAMOND, Items.PAPER};
        List<List<Ingredient>> recipes = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            Item[] kinds = {items[random.nextInt(items.length)], items[random.nextInt(items.length)], items[random.nextInt(items.length)]};
            List<Ingredient> needs = new ArrayList<>();
            for (int need = 1 + random.nextInt(9); need > 0; need--) {
                // One thing, or a choice of two, as a tag of planks is.
                needs.add(random.nextBoolean() ? Ingredient.of(kinds[random.nextInt(3)]) : Ingredient.of(kinds[0], kinds[1]));
            }
            recipes.add(needs);
        }
        RecipeMatches<List<Ingredient>> matches = new RecipeMatches<>(needs -> needs);
        List<ItemStack> pool = List.of();
        for (int step = 0; step < 400; step++) {
            List<ItemStack> next = new ArrayList<>();
            pool.forEach(stack -> next.add(stack.copy()));
            Item item = items[random.nextInt(items.length)];
            ItemStack there = next.stream().filter(stack -> stack.is(item)).findFirst().orElse(null);
            switch (random.nextInt(4)) {
                case 0 -> Collections.shuffle(next, random);
                case 1 -> next.remove(there);
                default -> {
                    int count = 1 + random.nextInt(random.nextBoolean() ? 4 : 64);
                    if (there != null) {
                        there.setCount(count);
                    } else {
                        next.add(random.nextInt(next.size() + 1), new ItemStack(item, count));
                    }
                }
            }
            pool = next;
            matches.pool(pool);
            for (List<Ingredient> recipe : recipes) {
                RecipeMatches.Match kept = matches.of(recipe);
                RecipeMatches.Match anew = RecipeMatches.match(recipe, pool);
                helper.assertTrue(kept.missing() == anew.missing() && Arrays.equals(kept.found(), anew.found()),
                        "a recipe is matched as anew after change " + step);
            }
        }
        helper.succeed();
    }

    private static boolean near(float value, float to) {
        return Math.abs(value - to) < 1.0e-3F;
    }

    /** A quad of a shelf's front from {@code left}, {@code top} to {@code right}, {@code bottom} pixels, as {@link ShelfMath#plain} reads it. */
    private static float[] corners(Direction facing, float left, float top, float right, float bottom, boolean mirrored) {
        float[][] at = {{left, top}, {left, bottom}, {right, bottom}, {right, top}};
        float[] all = new float[20];
        for (int i = 0; i < 4; i++) {
            Vec3 point = ShelfMath.on(BlockPos.ZERO, facing, at[i][0], at[i][1]);
            all[i * 5] = (float) point.x;
            all[i * 5 + 1] = (float) point.y;
            all[i * 5 + 2] = (float) point.z;
            all[i * 5 + 3] = mirrored ? 16.0F - at[i][0] : at[i][0];
            all[i * 5 + 4] = at[i][1];
        }
        return all;
    }
}
