package com.pockyl.handson_vanilla.client.hands;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.stream.Stream;

import com.pockyl.diegesis.api.client.SceneBuffers;
import com.pockyl.diegesis.api.client.motion.HandMotion;
import com.pockyl.diegesis.api.client.motion.MotionThing;
import com.pockyl.diegesis.api.client.motion.WorldHooks;
import com.pockyl.handson_vanilla.Clamp;
import com.pockyl.handson_vanilla.client.hands.MotionConfig.Kind;
import com.pockyl.handson_vanilla.mixin.ArmorStandInvoker;

/**
 * Item frames and armour stands by hand: a thing is hung in its frame and turned there, armour is put on a stand and taken off it.
 * Both are entities, whose new look only the server tells: it waits for the hand ({@link EntityAnswers}). Own clicks only, as nothing
 * says whose hand another change was. Game thread only.
 */
public final class FrameHands {
    private static final String TOUCH = BlockHands.TOUCH;
    /** An item in a frame turns by an eighth, a map by a quarter; ms the thing takes to it under the hand. */
    private static final float STEP = 45.0F;
    private static final float MAP_STEP = 90.0F;
    private static final long TURN = 260L;
    private static final SoundEvent[] FRAME = {SoundEvents.ITEM_FRAME_ADD_ITEM, SoundEvents.ITEM_FRAME_ROTATE_ITEM,
            SoundEvents.GLOW_ITEM_FRAME_ADD_ITEM, SoundEvents.GLOW_ITEM_FRAME_ROTATE_ITEM};
    private static final SoundEvent[] ARMOR = Stream.of(SoundEvents.ARMOR_EQUIP_GENERIC, SoundEvents.ARMOR_EQUIP_LEATHER,
            SoundEvents.ARMOR_EQUIP_CHAIN, SoundEvents.ARMOR_EQUIP_IRON, SoundEvents.ARMOR_EQUIP_GOLD, SoundEvents.ARMOR_EQUIP_DIAMOND,
            SoundEvents.ARMOR_EQUIP_NETHERITE, SoundEvents.ARMOR_EQUIP_TURTLE, SoundEvents.ARMOR_EQUIP_ELYTRA).map(Holder::value)
            .toArray(SoundEvent[]::new);
    /** Frames whose thing is being turned, by entity: when the hand took it. */
    private static final Map<Integer, Long> TURNED = new HashMap<>();
    /** The frames of {@link #TURNED} as they are drawn in this frame. */
    private static final Map<EntityRenderState, Integer> DRAWN = new WeakHashMap<>();

    /** A thing as a frame or a stand holds it: half its size, its front out of the wall. */
    private record Hung(ItemStack stack) implements MotionThing {
        @Override
        public void draw(PoseStack pose, SceneBuffers buffers, View view) {
            Minecraft minecraft = Minecraft.getInstance();
            pose.pushPose();
            pose.rotate(Axis.YP.rotationDegrees(180.0F));
            pose.scale(8.0F, 8.0F, 8.0F);
            ItemStackRenderState state = new ItemStackRenderState();
            minecraft.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.FIXED, minecraft.level, null, 0);
            state.submit(pose, buffers.submits(), view.light(), OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
    }

    private FrameHands() {
    }

    static void init() {
        WorldHooks.holdSounds(() -> MotionConfig.isOn(Kind.ITEM_FRAMES), FRAME);
        WorldHooks.holdSounds(() -> MotionConfig.isOn(Kind.ARMOR_STANDS), ARMOR);
    }

    /** The own click on an entity, taken by the game and sent to the server. */
    public static void used(AbstractClientPlayer player, Entity entity, InteractionHand hand) {
        if (entity instanceof ItemFrame frame && !EntityAnswers.isHeld(frame)) {
            frame(player, frame, hand);
        }
    }

    private static void frame(AbstractClientPlayer player, ItemFrame frame, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean hang = frame.getItem().isEmpty();
        if (hang && held.isEmpty()) {
            return;
        }
        Direction face = frame.getDirection();
        // The middle of what it holds: a frame's place is that of its own middle, half a pixel off the wall.
        Vec3 middle = frame.position().add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(0.02));
        HandMotion motion = BlockHands.motion(Kind.ITEM_FRAMES, hang ? "frame_put" : "frame_turn", player,
                hang ? hand : BlockHands.free(player, hand), Blocks.AIR.defaultBlockState(), middle, face);
        if (motion == null) {
            return;
        }
        if (hang) {
            motion.thing(new Hung(held.copyWithCount(1)));
        }
        int id = frame.getId();
        play(frame, motion.sounds(TOUCH, FRAME).on(TOUCH, () -> {
            if (!hang) {
                TURNED.put(id, Util.getMillis());
            }
        }));
    }

    /** The own click at {@code at} (from the stand's feet) on an armour stand. */
    public static void used(AbstractClientPlayer player, ArmorStand stand, Vec3 at, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (stand.isMarker() || held.is(Items.NAME_TAG) || EntityAnswers.isHeld(stand)) {
            return;
        }
        EquipmentSlot slot = held.isEmpty() ? ((ArmorStandInvoker) stand).handson_vanilla$clickedSlot(at) : stand.getEquipmentSlotForItem(held);
        ItemStack worn = stand.getItemBySlot(slot);
        // As the server decides it: hands only where they are, nothing off a bare place, no stack for a single thing.
        if (slot.getType() == EquipmentSlot.Type.HAND && !stand.showArms() || held.isEmpty() && worn.isEmpty()
                || held.getCount() > 1 && !worn.isEmpty()) {
            return;
        }
        float size = stand.getScale() * (stand.isSmall() ? 0.5F : 1.0F);
        Vec3 to = player.position().subtract(stand.position());
        Direction face = Direction.getApproximateNearest(to.x, 0.0, to.z);
        Vec3 target = stand.position().add(0.0, size * height(slot), 0.0).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(size * 0.2));
        HandMotion motion = BlockHands.motion(Kind.ARMOR_STANDS, held.isEmpty() ? "stand_take" : "stand_put", player, hand,
                Blocks.AIR.defaultBlockState(), target, face);
        if (motion != null) {
            play(stand, motion.thing(new Hung((held.isEmpty() ? worn : held).copyWithCount(1))).sounds(TOUCH, ARMOR));
        }
    }

    /** Where on a stand a piece is put, blocks above its feet. */
    private static double height(EquipmentSlot slot) {
        return switch (slot) {
            case FEET -> 0.2;
            case LEGS -> 0.65;
            case HEAD -> 1.7;
            case CHEST -> 1.2;
            default -> 1.0;
        };
    }

    private static void play(Entity entity, HandMotion motion) {
        int id = entity.getId();
        EntityAnswers.hold(entity);
        if (!motion.on(TOUCH, () -> EntityAnswers.tell(id)).play()) {
            EntityAnswers.tell(id);
        }
    }

    /** An entity has been read for drawing into {@code state}. */
    public static void extracted(Entity entity, EntityRenderState state) {
        if (!TURNED.isEmpty() && state != null && TURNED.containsKey(entity.getId())) {
            DRAWN.put(state, entity.getId());
        }
    }

    /** How far back a frame's thing still is from the way it now hangs, degrees: it turns with the hand instead of jumping. */
    public static float turnLeft(EntityRenderState frame, boolean map) {
        Integer id = TURNED.isEmpty() ? null : DRAWN.get(frame);
        Long since = id == null ? null : TURNED.get(id);
        if (since == null) {
            return 0.0F;
        }
        float t = (Util.getMillis() - since) / (float) TURN;
        if (t >= 1.0F) {
            TURNED.remove(id);
            return 0.0F;
        }
        float left = 1.0F - t * t * (3.0F - 2.0F * t);
        return -Clamp.clamp(left, 0.0F, 1.0F) * (map ? MAP_STEP : STEP);
    }
}
