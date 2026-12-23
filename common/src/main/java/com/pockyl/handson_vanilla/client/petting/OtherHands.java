package com.pockyl.handson_vanilla.client.petting;

import net.minecraft.client.player.AbstractClientPlayer;

import com.pockyl.diegesis.api.client.WorldHands;
import com.pockyl.diegesis.impl.client.body.OtherAnimations;
import com.pockyl.handson_vanilla.client.hands.MotionConfig;

/**
 * What Diegesis knows of other mods' hands: whether one animates the player now, as its own hand motions give way the same, and
 * whether the player is in VR. An older or newer Diegesis without these answers no.
 */
final class OtherHands {
    private OtherHands() {
    }

    /** In VR the arm is the player's own: none of ours is drawn, and nothing is petted by the key. */
    static boolean inVr() {
        try {
            return WorldHands.isVr();
        } catch (LinkageError older) {
            return false;
        }
    }

    static boolean haveBody(AbstractClientPlayer player) {
        try {
            return MotionConfig.givesWay() && OtherAnimations.takesFromMotion(player);
        } catch (LinkageError changed) {
            return false;
        }
    }

    static boolean haveOwnHand() {
        try {
            return MotionConfig.givesWay() && OtherAnimations.drawsOwnHands();
        } catch (LinkageError changed) {
            return false;
        }
    }
}
