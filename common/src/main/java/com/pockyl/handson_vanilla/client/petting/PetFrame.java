package com.pockyl.handson_vanilla.client.petting;

import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.pockyl.handson_vanilla.Clamp;

/**
 * One moment of a gesture in the world: where the palm is and which way the touched surface faces. The head is where the animal was
 * drawn ({@link PetHead}), its nuzzling included ({@link PetLook}), so the palm stays on it. Once the hand goes back it leaves from
 * where it was ({@link PetGesture#leave}): an animal that walks on is not followed by a hand on its way back.
 */
final class PetFrame {
    /** The palm sinks into the fur on a press and is lifted clear of it on the way back (blocks). */
    private static final double PRESS_DEPTH = 0.012;
    private static final double LIFT = 0.04;
    /** How far the body sinks under a full press, as a part of its height; it only ever yields and settles back, never rises. */
    private static final float SQUASH = 0.04F;
    /**
     * The body follows the stroking hand only this much (0 to 1): it settles where the middle of the stroke is and rocks gently
     * with it, the shoulder takes the rest.
     */
    private static final double BODY_FOLLOWS = 0.3;

    final float contact;
    final float strokes;
    final Vec3 palm;
    /** Where the player's body settles to reach: the palm with most of the stroke's own movement taken out. */
    final Vec3 rest;
    final Vec3 normal;
    final Vec3 stroke;

    private PetFrame(float contact, float strokes, Vec3 palm, Vec3 rest, Vec3 normal, Vec3 stroke) {
        this.contact = contact;
        this.strokes = strokes;
        this.palm = palm;
        this.rest = rest;
        this.normal = normal;
        this.stroke = stroke;
    }

    /** Null when nothing tells where the head is. */
    static PetFrame of(PetGesture gesture, Animal animal, float now, float partialTick) {
        float strokes = gesture.strokes(now);
        PetSpot.Surface surface = gesture.spot.surface(animal, partialTick);
        if (surface == null) {
            return null;
        }
        Vec3 feet = animal.getPosition(partialTick);
        Matrix4f body = give(gesture, animal, now);
        Vec3 touch = moved(body, feet, surface.point());
        Vec3 normal = moved(body, feet, surface.point().add(surface.normal())).subtract(touch).normalize();
        Vec3 stroke = moved(body, feet, surface.point().add(surface.stroke())).subtract(touch).normalize();
        double slid = surface.start() + PetGesture.slide(strokes) * surface.length();
        Vec3 palm = touch.add(stroke.scale(slid))
                .add(normal.scale(LIFT * PetGesture.lift(strokes) - PRESS_DEPTH * PetGesture.press(strokes)));
        Vec3 middle = touch.add(stroke.scale(surface.start() + 0.5 * surface.length()));
        Vec3 still = middle.subtract(palm).scale(1.0 - BODY_FOLLOWS);
        Vec3[] at = gesture.comeBack(palm, normal, now);
        if (!gesture.isReaching()) {
            at = gesture.leave(at[0], at[1]);
        }
        return new PetFrame(gesture.contact(now), strokes, at[0], at[0].add(still), at[1], stroke);
    }

    /** How the animal's body gives under the hand, about its feet, in world axes. */
    static Matrix4f give(PetGesture gesture, Animal animal, float now) {
        float strokes = gesture.strokes(now);
        float give = SQUASH * gesture.contact(now) * size(animal) * PetGesture.press(strokes);
        return new Matrix4f().scale(1.0F + give * 0.5F, 1.0F - give, 1.0F + give * 0.5F);
    }

    /** A point of the animal moved by its give about the feet. */
    private static Vec3 moved(Matrix4f body, Vec3 feet, Vec3 point) {
        Vector3f moved = body.transformPosition(new Vector3f((float) (point.x - feet.x), (float) (point.y - feet.y),
                (float) (point.z - feet.z)));
        return feet.add(moved.x, moved.y, moved.z);
    }

    /** 1 for an animal up to about a block tall, less for bigger ones: how much the body answers a hand. */
    static float size(Animal animal) {
        return Clamp.clamp(1.2F / Math.max(animal.getBbHeight(), 0.3F), 0.3F, 1.0F);
    }
}
