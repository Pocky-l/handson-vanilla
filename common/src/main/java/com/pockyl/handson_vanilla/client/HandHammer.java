package com.pockyl.handson_vanilla.client;

import com.pockyl.handson_vanilla.Clamp;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.pockyl.diegesis.api.client.HandFeel;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.client.TrackedHand;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;

/**
 * The smithing hammer (its {@code smithing_hammer} model, the grip end at the node's origin, the handle along +x, the head's
 * face down) in a tracked hand (VR): drawn in the fist along the hand, its face turned to the ground, and its head brought down
 * hard onto the work is a blow, as strong as it was fast. A hand at rest or a slow touch is none; the head must be raised off
 * the work before the next.
 */
final class HandHammer {
    /** From the palm back to the end of the handle, and from that end to the middle of the head's face, in pixels. */
    private static final float GRIP = 1.5F;
    private static final float HEAD_ALONG = 5.5F;
    private static final float HEAD_BELOW = 2.5F;
    /** The face this near over the work's top, or lower, meets it; it must have been this far over it before. */
    private static final float TOUCH = 0.6F;
    private static final float ARM = 2.5F;
    /** How fast the face must come down for a blow, and how fast for a full one, in pixels a second (16 are a block). */
    private static final float SLOWEST = 16.0F;
    private static final float FULL = 56.0F;
    /** The weakest blow that counts, as a share of a full one. */
    private static final float WEAKEST = 0.3F;
    /** The other hand holds the work this far beyond the blow's reach and this far over it at most, in pixels. */
    private static final float HOLD_BESIDE = 2.5F;
    private static final float HOLD_ABOVE = 3.5F;
    /** What the holding hand feels of a blow, as a share of what the hammer hand feels. */
    private static final float HOLDING_FEEL = 0.5F;
    /** Two frames nearer than this (seconds) are the two eyes of one. */
    private static final float MIN_STEP = 0.004F;

    private final String node;
    private final Vector3f face = new Vector3f();
    private final Vector3f down = new Vector3f(0.0F, 0.0F, 1.0F);
    private float faceY = Float.NaN;
    /** Whether the other hand held the work at the last blow. */
    private boolean held;
    private float speed;
    private boolean armed;
    private boolean drawn;

    /** {@code node} is the station's hammer. */
    HandHammer(String node) {
        this.node = node;
    }

    /** Whether the hammer was drawn in the hand last frame. */
    boolean inHand() {
        return drawn;
    }

    /**
     * Every frame while the hammer is in {@code hand}: it is drawn there, and a blow onto the work (its top's middle at
     * {@code work}, within {@code reach} pixels round it) gives its strength, 0.3 to 1; 0 for none this frame.
     */
    float frame(StationView view, TrackedHand hand, Vector3fc work, float reach, float dt) {
        Vector3fc direction = hand.direction();
        // The face is turned to the ground, square to the handle; pointing straight down, it keeps the way it had.
        Vector3f ground = new Vector3f(0.0F, -1.0F, 0.0F).sub(new Vector3f(direction).mul(-direction.y()));
        if (ground.lengthSquared() > 1.0e-4F) {
            down.set(ground).normalize();
        }
        Vector3f grip = new Vector3f(direction).mul(-GRIP).add(hand.position());
        face.set(direction).mul(HEAD_ALONG).add(grip).fma(HEAD_BELOW, down);
        place(view, grip, direction);
        drawn = true;
        if (dt < MIN_STEP) {
            return 0.0F;
        }
        float before = faceY;
        faceY = face.y;
        speed = Float.isNaN(before) ? 0.0F : (before - face.y) / dt;
        float over = face.y - work.y();
        if (over > ARM) {
            armed = true;
            return 0.0F;
        }
        float aside = Mth.sqrt((face.x - work.x()) * (face.x - work.x()) + (face.z - work.z()) * (face.z - work.z()));
        if (!armed || over > TOUCH || aside > reach || speed < SLOWEST) {
            return 0.0F;
        }
        armed = false;
        float strength = Clamp.clamp(speed / FULL, WEAKEST, 1.0F);
        view.feelHand(HandFeel.KNOCK, strength);
        // The other hand on the work holds it for the blow, and feels it too.
        held = view.trackedHand(InteractionHand.OFF_HAND).map(other -> holds(other, work, reach)).orElse(false);
        if (held) {
            view.feelHand(InteractionHand.OFF_HAND, HandFeel.KNOCK, strength * HOLDING_FEEL);
        }
        return strength;
    }

    /** Whether the other hand held the work at the last blow: left alone, the piece jumps more under it. */
    boolean held() {
        return held;
    }

    /** The palm on the work: beside it within the blow's reach and a little more, from its top up to a little over it. */
    private static boolean holds(TrackedHand other, Vector3fc work, float reach) {
        float x = other.position().x() - work.x();
        float z = other.position().z() - work.z();
        float over = other.position().y() - work.y();
        return Mth.sqrt(x * x + z * z) <= reach + HOLD_BESIDE && over > -0.5F && over < HOLD_ABOVE;
    }

    /**
     * The hammer is out of the hand: true when it was in it last frame, for the station to put it where it keeps it. The next
     * blow must be raised for again.
     */
    boolean drop() {
        boolean was = drawn;
        drawn = false;
        armed = false;
        faceY = Float.NaN;
        return was;
    }

    /** The node's grip end at {@code grip}, the handle along {@code direction}, the face to {@link #down}. */
    private void place(StationView view, Vector3f grip, Vector3fc direction) {
        Vector3f up = new Vector3f(down).negate();
        Vector3f side = new Vector3f(direction).cross(up);
        Matrix3f turn = new Matrix3f(direction.x(), direction.y(), direction.z(), up.x, up.y, up.z, side.x, side.y, side.z);
        Vector3f euler = new Quaternionf().setFromNormalized(turn).getEulerAnglesYXZ(new Vector3f());
        view.node(node).ifPresent(hammer -> {
            Vector3fc rest = hammer.definition().transform().pos();
            hammer.setVisible(true);
            hammer.moveTo(grip.x - rest.x(), grip.y - rest.y(), grip.z - rest.z(), 0.0F);
            hammer.rotateTo(euler.x * Mth.RAD_TO_DEG, euler.y * Mth.RAD_TO_DEG, euler.z * Mth.RAD_TO_DEG, 0.0F);
        });
    }
}
