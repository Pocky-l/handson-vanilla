package com.pockyl.handson_vanilla.client.petting;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;

import com.pockyl.diegesis.api.client.WorldHands;
import com.pockyl.diegesis.api.client.motion.FirstPersonHands;
import com.pockyl.diegesis.api.client.motion.OtherAnimationMods;
import com.pockyl.handson_vanilla.HandsOnVanilla;
import com.pockyl.handson_vanilla.client.hands.MotionConfig;

/**
 * What Diegesis knows of other mods' hands: whether one animates the player or draws the player's own hand (Punchy!) now, as its
 * own hand motions give way the same, and whether the player is in VR.
 */
final class OtherHands {
    private OtherHands() {
    }

    /** In VR the arm is the player's own: none of ours is drawn, and nothing is petted by the key. */
    static boolean inVr() {
        return WorldHands.isVr();
    }

    static boolean haveBody(AbstractClientPlayer player) {
        return MotionConfig.givesWay() && OtherAnimationMods.animates(player);
    }

    /** Whether another mod draws the hand that pets, and petting gives way to it. */
    static boolean haveOwnHand() {
        return MotionConfig.givesWay() && FirstPersonHands.drawnElsewhere(InteractionHand.MAIN_HAND);
    }

    /** Petting keeps the hand for as long as it lasts; with "give way" off it takes it from the mod that draws it. */
    static void take() {
        FirstPersonHands.take(HandsOnVanilla.MOD_ID + "/petting", hand -> hand == InteractionHand.MAIN_HAND && Petting.takesHand());
    }

    /** Whether the petting hand may be drawn in this frame: never beside another mod's. */
    static boolean mayDraw() {
        return MotionConfig.givesWay() || FirstPersonHands.mayDraw(InteractionHand.MAIN_HAND);
    }
}
