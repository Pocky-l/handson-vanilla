package com.pockyl.handson_vanilla.client.petting;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.animal.bee.BeeModel;
import net.minecraft.client.model.animal.chicken.BabyChickenModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.monster.strider.StriderModel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * An animal's skull as it was last drawn, read off the posed model: a box from the animal's feet, in world axes. So it follows every
 * animation, a calf's bigger head and what other mods pose, and an animal whose model tells of no head has none.
 *
 * @param middle the box's middle
 * @param right  which way its right side, its top and its back face
 * @param half   half its size along those three (blocks)
 */
record PetHead(Vec3 middle, Vec3 right, Vec3 up, Vec3 back, Vec3 half) {
    /** A head's cubes this much smaller than its biggest (by volume) are ears, horns or a beak, not the skull. */
    private static final float SKULL_SHARE = 0.25F;
    /** Of two that could be the skull (a long neck and what sits on it) the one this much higher is (blocks). */
    private static final float HIGHER = 0.03F;
    /** A head turned over farther than this (its top's rise) is stroked from above, whatever side is up. */
    private static final double LYING = 0.2;
    /** The rise of a head's back from where its face hangs, and where it hangs in full (a goat's at rest: 0.82). */
    private static final double HANGS_FROM = 0.5;
    private static final double HANGS_FULL = 0.72;
    /** How far wool stands off a sheep's head (blocks). */
    private static final double WOOL = 0.0375;
    /** A head not drawn for this long is not known any more (ticks). */
    private static final float KNOWN = 10.0F;

    private static final Map<Entity, Seen> SEEN = new WeakHashMap<>();

    private record Seen(PetHead head, float at) {
    }

    private record Block(Matrix4f pose, ModelPart.Cube cube, float volume) {
        float top() {
            Vector3f top = pose.transformPosition(new Vector3f((cube.minX + cube.maxX) / 32.0F, cube.minY / 16.0F,
                    (cube.minZ + cube.maxZ) / 32.0F));
            return top.y;
        }
    }

    /** Where this animal's head is; null when it was not drawn of late or its model has none. */
    static PetHead of(Entity animal) {
        Seen seen = SEEN.get(animal);
        return seen == null || Math.abs(Petting.now(0.0F) - seen.at) > KNOWN ? null : seen.head;
    }

    static List<Animal> seen() {
        List<Animal> animals = new ArrayList<>();
        for (Entity entity : SEEN.keySet()) {
            if (entity instanceof Animal animal) {
                animals.add(animal);
            }
        }
        return animals;
    }

    static void forget() {
        SEEN.clear();
    }

    /** The model has just posed itself for this frame; {@code fromFeet} is the matrix it is drawn with, from the animal's feet. */
    static void read(Animal animal, EntityModel<?> model, Matrix4f fromFeet, float now) {
        PetHead head = read(model, fromFeet);
        if (head == null) {
            SEEN.remove(animal);
            return;
        }
        if (animal instanceof Sheep sheep && !sheep.isSheared()) {
            Vec3 half = head.half;
            head = new PetHead(head.middle, head.right, head.up, head.back, new Vec3(half.x + WOOL, half.y + WOOL, half.z));
        }
        SEEN.put(animal, new Seen(head, now));
    }

    private static PetHead read(EntityModel<?> model, Matrix4f fromFeet) {
        List<Block> blocks = new ArrayList<>();
        PoseStack pose = new PoseStack();
        pose.last().pose().set(fromFeet);
        // A bee is all head, and so are a strider and a chick; anything else without a part of that name has none.
        collect(model.root(), pose, !(model instanceof BeeModel || model instanceof StriderModel || model instanceof BabyChickenModel), blocks);
        Block skull = skull(blocks);
        return skull == null ? null : of(skull);
    }

    /** The cubes of a part; {@code named}: only those of a part called "head" somewhere below it. */
    private static void collect(ModelPart part, PoseStack pose, boolean named, List<Block> blocks) {
        part.visit(pose, (at, path, index, cube) -> {
            float volume = (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ);
            if (volume > 0.0F && (!named || path.endsWith("/head") || path.contains("/head/"))) {
                blocks.add(new Block(new Matrix4f(at.pose()), cube, volume));
            }
        });
    }

    private static Block skull(List<Block> blocks) {
        Block biggest = null;
        for (Block block : blocks) {
            if (biggest == null || block.volume > biggest.volume) {
                biggest = block;
            }
        }
        Block skull = biggest;
        for (Block block : blocks) {
            if (block.volume >= biggest.volume * SKULL_SHARE && block.top() > skull.top() + HIGHER) {
                skull = block;
            }
        }
        return skull;
    }

    private static PetHead of(Block skull) {
        ModelPart.Cube cube = skull.cube;
        Vector3f middle = skull.pose.transformPosition(new Vector3f((cube.minX + cube.maxX) / 32.0F, (cube.minY + cube.maxY) / 32.0F,
                (cube.minZ + cube.maxZ) / 32.0F));
        // The model's axes: x to its left once mirrored, y down, z to its back.
        Vector3f x = skull.pose.transformDirection(new Vector3f(1.0F, 0.0F, 0.0F));
        Vector3f y = skull.pose.transformDirection(new Vector3f(0.0F, -1.0F, 0.0F));
        Vector3f z = skull.pose.transformDirection(new Vector3f(0.0F, 0.0F, 1.0F));
        Vec3 half = new Vec3(x.length() * (cube.maxX - cube.minX) / 32.0, y.length() * (cube.maxY - cube.minY) / 32.0,
                z.length() * (cube.maxZ - cube.minZ) / 32.0);
        if (half.x < 1.0E-4 || half.y < 1.0E-4 || half.z < 1.0E-4) {
            return null;
        }
        return new PetHead(vec(middle), vec(x.normalize()), vec(y.normalize()), vec(z.normalize()), half);
    }

    private static Vec3 vec(Vector3f v) {
        return new Vec3(v.x, v.y, v.z);
    }

    /** Whether the head lies on its side or upside down (asleep, rolling). */
    boolean isLying() {
        return up.y < LYING;
    }

    /** How far the face hangs, 0 for a level one to 1 straight down: past what a look down or a bow makes of a level one. */
    double hangs() {
        return Math.max(0.0, Math.min(1.0, (back.y - HANGS_FROM) / (HANGS_FULL - HANGS_FROM)));
    }

    /** How far along a line the head is met, grown by {@code grown} blocks: negative when the line passes it. */
    double hit(Vec3 feet, Vec3 from, Vec3 direction, double grown) {
        Vec3 to = feet.add(middle).subtract(from);
        double near = 0.0;
        double far = Double.MAX_VALUE;
        Vec3[] axes = {right, up, back};
        double[] halves = {half.x + grown, half.y + grown, half.z + grown};
        for (int i = 0; i < 3; i++) {
            double along = to.dot(axes[i]);
            double speed = direction.dot(axes[i]);
            if (Math.abs(speed) < 1.0E-7) {
                if (Math.abs(along) > halves[i]) {
                    return -1.0;
                }
                continue;
            }
            double a = (along - halves[i]) / speed;
            double b = (along + halves[i]) / speed;
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near <= far ? near : -1.0;
    }
}
