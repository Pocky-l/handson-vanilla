package com.pockyl.handson_vanilla.client.hands;

import com.pockyl.handson_vanilla.Clamp;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * How the leaf of a door goes from where it was to where it is: round its hinge, or aside. Told from the two boxes, so a trapdoor and
 * another mod's door are as good as any.
 *
 * @param hinge a point of the hinge
 * @param axis  the hinge's way; none for a leaf that slides
 * @param turn  how far it turns round that, radians, or slides along {@code slide}, blocks
 */
public record DoorSwing(Vec3 hinge, Vec3 axis, double turn, Vec3 slide) {
    /** A leaf as thick as this is not one: nothing is known of how it goes. */
    private static final double THICKEST = 0.5;
    /** Where a gate's posts end, blocks from its middle. */
    private static final double GATE_HINGE = 0.4375;

    /** Between two boxes of a leaf; null when they tell nothing. */
    public static DoorSwing of(AABB before, AABB now) {
        if (!isLeaf(before) || !isLeaf(now)) {
            return null;
        }
        Vec3 way = now.getCenter().subtract(before.getCenter());
        if (way.length() < 0.1) {
            return null;
        }
        if (before.intersects(now)) {
            Vec3 hinge = before.intersect(now).getCenter();
            Vec3 from = before.getCenter().subtract(hinge);
            Vec3 to = now.getCenter().subtract(hinge);
            Vec3 axis = from.cross(to);
            if (axis.length() > 0.02) {
                return new DoorSwing(hinge, axis.normalize(), Math.acos(Clamp.clamp(from.normalize().dot(to.normalize()), -1.0, 1.0)), Vec3.ZERO);
            }
        }
        return new DoorSwing(Vec3.ZERO, Vec3.ZERO, way.length(), way.normalize());
    }

    /** Of a fence gate round {@code middle}, which opens to {@code facing}: the leaf touched at {@code point} turns on its own post. */
    public static DoorSwing ofGate(Vec3 middle, Direction facing, boolean opens, Vec3 point) {
        Vec3 right = Vec3.atLowerCornerOf(facing.getClockWise().getUnitVec3i());
        Vec3 out = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        double side = point.subtract(middle).dot(right) < 0.0 ? -1.0 : 1.0;
        Vec3 hinge = middle.add(right.scale(side * GATE_HINGE));
        Vec3 shut = right.scale(-side);
        return new DoorSwing(hinge, opens ? shut.cross(out) : out.cross(shut), Math.PI / 2.0, Vec3.ZERO);
    }

    private static boolean isLeaf(AABB box) {
        return Math.min(box.getXsize(), Math.min(box.getYsize(), box.getZsize())) <= THICKEST;
    }

    /** Where {@code point} of the leaf is when it has gone {@code share} of its way. */
    public Vec3 at(Vec3 point, double share) {
        if (axis.lengthSqr() == 0.0) {
            return point.add(slide.scale(turn * share));
        }
        Vec3 off = point.subtract(hinge);
        double cos = Math.cos(turn * share);
        double sin = Math.sin(turn * share);
        return hinge.add(off.scale(cos)).add(axis.cross(off).scale(sin)).add(axis.scale(axis.dot(off) * (1.0 - cos)));
    }

    /** Whether {@code point} of the leaf sets off towards {@code eyes}: it is pulled, not pushed. */
    public boolean comesTo(Vec3 eyes, Vec3 point) {
        return at(point, 0.05).distanceToSqr(eyes) < point.distanceToSqr(eyes);
    }
}
