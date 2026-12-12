package com.pockyl.handson_vanilla.client.hands;

import com.mojang.math.Axis;
import net.minecraft.Util;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

import com.pockyl.diegesis.api.client.motion.HandMotion;
import com.pockyl.diegesis.api.client.motion.WorldHooks;
import com.pockyl.handson_vanilla.client.hands.MotionConfig.Kind;

/**
 * Campfires by hand: food is laid on the grill where it will cook, and a shovel scrapes the fire out. Lighting one is
 * {@code BlockHands.lighting}. Game thread only.
 */
public final class CampfireHands {
    private static final String TOUCH = BlockHands.TOUCH;
    /** How long (ms) a slot stays empty for the hand that has not reached it, at most. */
    private static final long HIDDEN = 2000L;
    /** Slots whose food the hand still carries: the server's answer shows it on the grill before the hand is there. */
    private static final Map<BlockPos, Map<Integer, Long>> CARRIED = new HashMap<>();
    /** The campfire the renderer draws now. */
    private static CampfireBlockEntity drawing;

    private CampfireHands() {
    }

    static void init() {
        BlockHands.onClick(state -> state.getBlock() instanceof CampfireBlock, (player, hand, hit, state) -> {
            BlockPos pos = hit.getBlockPos();
            if (player.level().getBlockEntity(pos) instanceof CampfireBlockEntity campfire && food(player, hand, pos, state, campfire)) {
                BlockHands.clicked(pos);
            }
        });
        // Scraped out before the hiss.
        WorldHooks.holdSounds(() -> MotionConfig.isOn(Kind.CAMPFIRE), SoundEvents.GENERIC_EXTINGUISH_FIRE);
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof CampfireBlock && now.getBlock() instanceof CampfireBlock
                && before.getValue(CampfireBlock.LIT) && !now.getValue(CampfireBlock.LIT), (player, hand, pos, before, now) -> {
            ItemStack shovel = player.getItemInHand(hand);
            if (shovel.getItem() instanceof ShovelItem) {
                scrape(player, hand, pos, before, shovel);
            }
        });
    }

    /** Lays the food in {@code hand} on the first free place of the grill, as the server will. */
    private static boolean food(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState state, CampfireBlockEntity campfire) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || campfire.getCookableRecipe(stack).isEmpty()) {
            return false;
        }
        NonNullList<ItemStack> items = campfire.getItems();
        int slot = -1;
        for (int i = 0; i < items.size() && slot < 0; i++) {
            if (items.get(i).isEmpty() && !isCarried(pos, i)) {
                slot = i;
            }
        }
        if (slot < 0) {
            return false;
        }
        HandMotion motion = BlockHands.motion(Kind.CAMPFIRE, "grill_put", player, hand, state, grill(pos, state, slot), Direction.UP);
        if (motion == null) {
            return false;
        }
        int taken = slot;
        BlockPos at = pos.immutable();
        CARRIED.computeIfAbsent(at, key -> new HashMap<>()).put(taken, Util.getMillis());
        boolean played = motion.thing(ItemThing.of(stack.copyWithCount(1))).sounds(TOUCH).on(TOUCH, () -> laid(at, taken)).play();
        if (!played) {
            laid(at, taken);
        }
        return played;
    }

    /** Where the campfire's renderer lays the food of {@code slot}. */
    private static Vec3 grill(BlockPos pos, BlockState state, int slot) {
        Direction facing = state.getValue(CampfireBlock.FACING);
        Direction side = Direction.from2DDataValue((slot + facing.get2DDataValue()) % 4);
        Vector3f off = new Vector3f(-0.3125F, -0.3125F, 0.0F);
        off.rotate(Axis.XP.rotationDegrees(90.0F));
        off.rotate(Axis.YP.rotationDegrees(-side.toYRot()));
        return Vec3.atLowerCornerOf(pos).add(0.5 + off.x, 0.44921875 + off.y + 0.03, 0.5 + off.z);
    }

    private static void scrape(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, ItemStack shovel) {
        Vec3 middle = Vec3.atLowerCornerOf(pos).add(0.5, 0.4375, 0.5);
        Direction toPlayer = player.getDirection().getOpposite();
        Vec3 near = middle.add(toPlayer.getStepX() * 0.3, 0.0, toPlayer.getStepZ() * 0.3);
        HandMotion motion = BlockHands.motion(Kind.CAMPFIRE, "scrape", player, hand, before, near, Direction.UP);
        if (motion != null) {
            motion.moves(share -> near.lerp(middle, share)).thing(ItemThing.of(shovel)).look(pos, state -> before, TOUCH).sounds(TOUCH)
                    .play();
        }
    }

    private static void laid(BlockPos pos, int slot) {
        Map<Integer, Long> slots = CARRIED.get(pos);
        if (slots != null) {
            slots.remove(slot);
            if (slots.isEmpty()) {
                CARRIED.remove(pos);
            }
        }
    }

    private static boolean isCarried(BlockPos pos, int slot) {
        Map<Integer, Long> slots = CARRIED.get(pos);
        Long since = slots == null ? null : slots.get(slot);
        if (since != null && Util.getMillis() - since > HIDDEN) {
            laid(pos, slot);
            return false;
        }
        return since != null;
    }

    /** Called as the renderer starts on {@code campfire}: the food it then reads is that campfire's. */
    public static void drawing(CampfireBlockEntity campfire) {
        drawing = campfire;
    }

    /** The food of the campfire the renderer draws now, as it is drawn. */
    public static NonNullList<ItemStack> drawn(NonNullList<ItemStack> items) {
        return drawing == null ? items : drawn(drawing, items);
    }

    /** The campfire's food as it is drawn: without what a hand still carries there. */
    public static NonNullList<ItemStack> drawn(CampfireBlockEntity campfire, NonNullList<ItemStack> items) {
        if (CARRIED.isEmpty()) {
            return items;
        }
        BlockPos pos = campfire.getBlockPos();
        if (!CARRIED.containsKey(pos)) {
            return items;
        }
        NonNullList<ItemStack> shown = NonNullList.withSize(items.size(), ItemStack.EMPTY);
        for (int i = 0; i < items.size(); i++) {
            shown.set(i, isCarried(pos, i) ? ItemStack.EMPTY : items.get(i));
        }
        return shown;
    }
}
