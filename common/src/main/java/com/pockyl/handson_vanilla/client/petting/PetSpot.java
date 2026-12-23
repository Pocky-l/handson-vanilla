package com.pockyl.handson_vanilla.client.petting;

import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.Vec3;

import com.pockyl.handson_vanilla.Clamp;

/**
 * Where on an animal the hand goes: always the head, wherever the click landed. Its crown, stroked to the back of the skull, or, for
 * a head held too high for the arm (a grown horse, a llama), its cheek on the player's side, stroked back.
 */
final class PetSpot {
    /** The palm lies this little over the surface (blocks). */
    private static final double OVER = 0.01;
    /** The stroke in shares of the skull's length, and its bounds (blocks). */
    private static final double STROKE = 0.55;
    private static final double SHORTEST = 0.06;
    private static final double LONGEST = 0.26;
    /** How far up a hanging face the crown is, in shares of half its length. */
    private static final double HANGING = 0.8;
    /** The cheek is touched this far below its middle, in shares of half its height: nearer to the hand from below. */
    private static final double CHEEK_LOW = 0.4;

    /**
     * The touched surface at one moment: the point, its outward normal, the way a stroke goes, and where along that way the
     * stroke runs (from {@code start}, {@code length} long; blocks).
     */
    record Surface(Vec3 point, Vec3 normal, Vec3 stroke, double start, double length) {
    }

    /** 0 the crown, else the cheek: which way along the head's right. */
    private final int side;

    private PetSpot(int side) {
        this.side = side;
    }

    static PetSpot crown() {
        return new PetSpot(0);
    }

    /** The cheek on the side of someone at {@code eye}. */
    static PetSpot cheek(Animal animal, PetHead head, Vec3 eye) {
        Vec3 from = eye.subtract(animal.position()).subtract(head.middle());
        return new PetSpot(from.dot(head.right()) >= 0.0 ? 1 : -1);
    }

    boolean isCrown() {
        return side == 0;
    }

    /** The touched point in the world, before the animal gives under the hand; null for a head not known. */
    Vec3 point(Animal animal, float partialTick) {
        Surface surface = surface(animal, partialTick);
        return surface == null ? null : surface.point;
    }

    Surface surface(Animal animal, float partialTick) {
        PetHead head = PetHead.of(animal);
        if (head == null) {
            return null;
        }
        Vec3 middle = animal.getPosition(partialTick).add(head.middle());
        Vec3 half = head.half();
        double length = Clamp.clamp(2.0 * half.z * STROKE, SHORTEST, LONGEST);
        Vec3 point;
        Vec3 normal;
        Vec3 stroke = head.back();
        if (side != 0) {
            normal = head.right().scale(side);
            point = middle.add(normal.scale(half.x + OVER)).subtract(head.up().scale(CHEEK_LOW * half.y));
        } else if (head.isLying()) {
            normal = new Vec3(0.0, 1.0, 0.0);
            stroke = new Vec3(stroke.x, 0.0, stroke.z);
            stroke = stroke.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : stroke.normalize();
            double high = half.x * Math.abs(head.right().y) + half.y * Math.abs(head.up().y) + half.z * Math.abs(head.back().y);
            point = middle.add(0.0, high + OVER, 0.0);
        } else {
            normal = head.up();
            point = middle.add(normal.scale(half.y + OVER));
            double hangs = head.hangs();
            if (hangs > 0.0) {
                // A long face held down (a goat): its crown is where the face ends at the top, not the middle of the forehead.
                point = point.add(stroke.scale(hangs * half.z * HANGING));
                normal = normal.add(0.0, hangs, 0.0).normalize();
                return new Surface(point, normal, stroke, -length, length);
            }
        }
        return new Surface(point, normal, stroke, -0.5 * length, length);
    }
}
