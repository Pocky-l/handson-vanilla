package com.pockyl.handson_vanilla.client.petting;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.phys.Vec3;

import com.pockyl.handson_vanilla.Clamp;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * An animal turns its head to the player who pets or wants to pet it, and nuzzles into the palm. Only in the picture: the turn is put
 * on for the moment the animal is drawn and taken off again, so the animal itself stays as the server has it, and when the hand
 * is gone the picture eases back to it.
 */
public final class PetLook {
    /** How fast the head turns, the body after it, and the head tilts (degrees a tick). */
    private static final float HEAD_TURN = 11.0F;
    private static final float BODY_TURN = 7.0F;
    private static final float TILT_TURN = 4.0F;
    /** The body stays as it stands until the head would be turned farther than this from it (degrees). */
    private static final float NECK = 50.0F;
    /** How far the head looks up to the player and down (degrees). */
    private static final float LOOK_UP = 8.0F;
    private static final float LOOK_DOWN = 25.0F;
    /**
     * Under the hand the head nods down a little with each press and rubs from side to side; one whose crown is near the player's
     * eyes bows it to the hand first, or the hand would lie out of sight behind the forehead (degrees).
     */
    private static final float NOD = 5.0F;
    private static final float BOW = 16.0F;
    /** A crown this far below the player's eyes (blocks) is seen from above and needs no bow; a goat's face hangs already. */
    private static final double SEEN_FROM_ABOVE = 0.8;
    private static final float RUB = 7.0F;
    /** An animal moving this far in a tick (blocks) is walking: it faces where it goes. */
    private static final double WALKING = 0.02;

    private static final Map<Integer, PetLook> LOOKS = new HashMap<>();

    private float until;
    private float head;
    private float headBefore;
    private float body;
    private float bodyBefore;
    private float pitch;
    private float pitchBefore;
    private float bow;
    /** The animal's own angles while it is drawn with ours. */
    private final float[] own = new float[6];
    private boolean on;

    private PetLook(Animal animal) {
        head = headBefore = animal.yHeadRot;
        body = bodyBefore = animal.yBodyRot;
        pitch = pitchBefore = animal.getXRot();
    }

    /** The animal watches the player until {@code until}. */
    static void at(Animal animal, float until) {
        PetLook look = LOOKS.computeIfAbsent(animal.getId(), id -> new PetLook(animal));
        look.until = Math.max(look.until, until);
    }

    static void clear() {
        LOOKS.clear();
    }

    static void tick(LocalPlayer player, float now) {
        Iterator<Map.Entry<Integer, PetLook>> looks = LOOKS.entrySet().iterator();
        while (looks.hasNext()) {
            Map.Entry<Integer, PetLook> entry = looks.next();
            if (!(player.level().getEntity(entry.getKey()) instanceof Animal animal) || entry.getValue().turned(animal, player, now)) {
                looks.remove();
            }
        }
    }

    static boolean walks(Animal animal) {
        double dx = animal.getX() - animal.xo;
        double dz = animal.getZ() - animal.zo;
        return dx * dx + dz * dz > WALKING * WALKING;
    }

    /** One tick on; true once the picture is the animal's own again. */
    private boolean turned(Animal animal, LocalPlayer player, float now) {
        headBefore = head;
        bodyBefore = body;
        pitchBefore = pitch;
        float toHead = animal.yHeadRot;
        float toBody = animal.yBodyRot;
        float toPitch = animal.getXRot();
        PetGesture gesture = Petting.current();
        // Stroked on the cheek, it holds still: turned to the player, it would take the cheek away from the hand.
        boolean cheek = gesture != null && gesture.targetId == animal.getId() && !gesture.spot.isCrown();
        boolean watches = now <= until && !cheek && !walks(animal) && !animal.isSleeping();
        Vec3 way = player.getEyePosition().subtract(animal.getEyePosition());
        double flat = way.horizontalDistance();
        if (watches && flat > 0.05) {
            toHead = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
            toPitch = Clamp.clamp((float) (-Mth.atan2(way.y, flat) * Mth.RAD_TO_DEG), -LOOK_UP, LOOK_DOWN);
            // The body comes after the head only as far as the neck asks for it.
            float neck = Mth.degreesDifference(toBody, toHead);
            toBody += neck - Clamp.clamp(neck, -NECK, NECK);
        }
        PetHead crown = PetHead.of(animal);
        double below = crown == null ? SEEN_FROM_ABOVE : player.getEyeY() - animal.getY() - crown.middle().y - crown.half().y;
        bow = Mth.approach(bow, (animal instanceof Goat ? 0.0F : BOW) * (float) Clamp.clamp(1.0 - below / SEEN_FROM_ABOVE, 0.0, 1.0), 2.0F);
        head = Mth.approachDegrees(head, toHead, HEAD_TURN);
        body = Mth.approachDegrees(body, toBody, BODY_TURN);
        pitch = Mth.approach(pitch, toPitch, TILT_TURN);
        return !watches && now > until && Math.abs(Mth.degreesDifference(head, toHead)) < 0.5F
                && Math.abs(Mth.degreesDifference(body, toBody)) < 0.5F && Math.abs(pitch - toPitch) < 0.5F;
    }

    /** The animal is about to be drawn. */
    public static void putOn(Animal animal, float partialTick) {
        PetLook look = LOOKS.isEmpty() ? null : LOOKS.get(animal.getId());
        if (look == null || look.on) {
            return;
        }
        look.on = true;
        float[] own = look.own;
        own[0] = animal.yHeadRot;
        own[1] = animal.yHeadRotO;
        own[2] = animal.yBodyRot;
        own[3] = animal.yBodyRotO;
        own[4] = animal.getXRot();
        own[5] = animal.xRotO;
        float rub = 0.0F;
        float tip = 0.0F;
        PetGesture gesture = Petting.current();
        if (gesture != null && gesture.targetId == animal.getId()) {
            float now = Petting.now(partialTick);
            float strokes = gesture.strokes(now);
            float much = gesture.contact(now) * PetFrame.size(animal);
            tip = gesture.contact(now) * look.bow + much * NOD * PetGesture.press(strokes);
            rub = strokes > 0.0F ? much * RUB * Mth.sin(Mth.PI * strokes) : 0.0F;
        }
        float head = Mth.rotLerp(partialTick, look.headBefore, look.head) + rub;
        float body = Mth.rotLerp(partialTick, look.bodyBefore, look.body);
        float pitch = Mth.lerp(partialTick, look.pitchBefore, look.pitch) + tip;
        animal.yHeadRot = animal.yHeadRotO = head;
        animal.yBodyRot = animal.yBodyRotO = body;
        animal.setXRot(pitch);
        animal.xRotO = pitch;
    }

    /** The animal has been drawn: it gets its own angles back. */
    public static void takeOff(Animal animal) {
        PetLook look = LOOKS.isEmpty() ? null : LOOKS.get(animal.getId());
        if (look == null || !look.on) {
            return;
        }
        look.on = false;
        float[] own = look.own;
        animal.yHeadRot = own[0];
        animal.yHeadRotO = own[1];
        animal.yBodyRot = own[2];
        animal.yBodyRotO = own[3];
        animal.setXRot(own[4]);
        animal.xRotO = own[5];
    }
}
