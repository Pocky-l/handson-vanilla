package com.pockyl.handson_vanilla.client.petting;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.animal.Animal;
import org.joml.Matrix4f;

import com.pockyl.handson_vanilla.PettingRules;
import com.pockyl.handson_vanilla.client.DrawnEntity;

/**
 * How a petted animal answers, besides turning its head ({@link PetLook}): its body gives a little under each press and settles
 * back, and when the hand has left it answers with its voice and hearts, standing where it stands. Applied around the feet as the game draws the
 * animal; the petting player's model turns to it the same way. Nothing of it moves the animal itself.
 */
public final class PetReaction {
    /** Heads are read off animals this near the camera (blocks). */
    private static final double READ_WITHIN = 6.0;

    /** The answer to come: whose, when, and after how many strokes. */
    private static Answer answer;
    /** From the animal's feet to the camera, taken as the animal being drawn begins: what its head is measured from. */
    private static Matrix4f fromFeet;

    private PetReaction() {
    }

    /** The hand has left after {@code strokes} strokes: the animal answers at {@code at}. */
    static void answer(Animal animal, float at, float strokes) {
        answer = new Answer(animal.getId(), at, strokes);
    }

    /** The hand came back first: no answer yet. */
    static void cancelAnswer() {
        answer = null;
    }

    static void tick(LocalPlayer player, float now) {
        if (answer == null || now < answer.at) {
            return;
        }
        if (player.level().getEntity(answer.id) instanceof Animal animal && PettingRules.canBePetted(animal)) {
            PetEffects.answer(animal, answer.strokes);
        }
        answer = null;
    }

    /** Called with the pose at the entity's feet, before the living-entity renderer poses its model. */
    public static void apply(LivingEntityRenderState state, PoseStack poseStack) {
        fromFeet = null;
        Entity entity = DrawnEntity.of(state);
        if (entity == null) {
            return;
        }
        float partialTick = Petting.partialTick();
        if (entity == Minecraft.getInstance().player) {
            turn((LocalPlayer) entity, partialTick, poseStack);
            return;
        }
        if (!(entity instanceof Animal animal) || !Petting.isOn()) {
            return;
        }
        float now = Petting.now(partialTick);
        PetGesture gesture = Petting.current();
        if (gesture != null && gesture.targetId == animal.getId()) {
            poseStack.mulPose(PetFrame.give(gesture, animal, now));
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.distanceToSqr(animal) < READ_WITHIN * READ_WITHIN && PettingRules.canBePetted(animal)) {
            fromFeet = new Matrix4f(poseStack.last().pose()).invert();
        }
    }

    /** Called with the pose the animal's model is drawn with; the model poses itself later, so it is posed here to be read. */
    @SuppressWarnings("unchecked")
    public static <S extends EntityRenderState> void posed(S state, EntityModel<?> model, PoseStack poseStack) {
        if (fromFeet != null && DrawnEntity.of(state) instanceof Animal animal) {
            ((EntityModel<S>) model).setupAnim(state);
            PetHead.read(animal, model, fromFeet.mul(poseStack.last().pose()), Petting.now(Petting.partialTick()));
        }
        fromFeet = null;
    }

    /** The petting player faces the animal while settled: the whole model turns about its feet, as {@link PetBody} solved it. */
    private static void turn(LocalPlayer player, float partialTick, PoseStack poseStack) {
        PetGesture gesture = Petting.current();
        if (gesture == null || !Petting.bodyShown() || !(player.level().getEntity(gesture.targetId) instanceof Animal animal)) {
            return;
        }
        float now = Petting.now(partialTick);
        float settled = gesture.settled(now);
        PetFrame frame = settled <= 0.0F ? null : PetFrame.of(gesture, animal, now, partialTick);
        if (frame == null) {
            return;
        }
        PetBody body = PetBody.pose(player, partialTick, frame.rest, player.getMainArm() == HumanoidArm.RIGHT, gesture.stance, settled);
        if (player.isCrouching()) {
            // The game lowers a sneaking model; settled into its stance, the player stands on its own feet.
            poseStack.translate(0.0F, 2.0F / 16.0F * settled, 0.0F);
        }
        poseStack.translate(body.forward.x * body.scoot, 0.0, body.forward.z * body.scoot);
        poseStack.mulPose(Axis.YP.rotationDegrees(-body.turn * settled));
    }

    private record Answer(int id, float at, float strokes) {
    }
}
