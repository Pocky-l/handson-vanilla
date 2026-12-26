package com.pockyl.handson_vanilla.client.petting;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import com.pockyl.handson_vanilla.Clamp;
import com.pockyl.handson_vanilla.PettingRules;
import com.pockyl.handson_vanilla.client.hands.MotionConfig;

/**
 * Petting an animal: the use key with an empty main hand on it, when nothing else took the click. The click goes to the server
 * unchanged and first; petting starts only when the game did nothing with it ({@link PettingRules#isFree}), so a click that
 * mounts a horse stays that. Only a click on the player's own dog, cat or parrot is kept from the game, which would sit it down:
 * sneaking with the click does that. A click pats once, holding keeps stroking, more clicks keep the hand on.
 *
 * <p>Drawn on this client alone, on any server: nothing about the animal changes, nobody else sees it, and the animal goes where it
 * likes. The hand follows its head while the arm reaches it and goes back gently when it leaves. The player is never moved: no
 * step, no turn, and in first person the view stays where the mouse left it.
 */
public final class Petting {
    /**
     * The hand lets go when the player looks away: the spot this far from the middle of the view (cosine of 40 degrees) and the
     * animal itself this far from it too (cosine of 15 degrees).
     */
    private static final double LOSE_ANGLE_COS = 0.766;
    private static final double LOOK_AT_COS = 0.966;
    /** A head may be out of the arm's reach this long (ticks), if not farther than this (blocks): it swings round to the player. */
    private static final float SWINGS = 12.0F;
    private static final double SWINGS_WITHIN = 1.0;
    /** An animal that has walked this far (blocks) from where the hand got onto it is let go, within reach or not. */
    private static final double WALK_OFF = 0.8;
    /** A click out of reach: the animal looks at the player and the click waits this long (ticks) for its head to come round. */
    private static final float WAITS = 40.0F;
    /** A waiting click is answered only while the spot is this near the middle of the view (cosine of 32 degrees). */
    private static final double IN_VIEW_COS = 0.848;
    /** The game's own range for entities (blocks), kept for a head outside the box the game looks for. */
    private static final double RANGE = 3.0;
    /** A drawn head counts as clicked this far around it (blocks): ears, horns. */
    private static final double AROUND = 0.04;
    /** A crown more than this above the player's feet (blocks) that the arm does not reach gives way to the cheek. */
    private static final double HIGH = 1.6;
    /** The animal answers once the lifted hand is clear of the fur (ticks after letting go). */
    private static final float ANSWER_DELAY = 3.0F;
    /** The animal keeps watching the player this long after the hand is back (ticks). */
    private static final float LOOK_AFTER = 40.0F;
    /** A hand that was not on the animal for this much of a stroke gets no answer. */
    private static final float ANSWERED = 0.3F;

    private static PetGesture current;
    private static float clock;
    private static float partial;
    private static boolean ownHand;
    private static boolean body;

    private static Animal clicked;
    private static boolean aimed;
    private static boolean asked;
    private static boolean used;
    /** The click is on an own pet and not an order: the game is not to have it, and whether it was kept from the game. */
    private static boolean takes;
    private static boolean taken;
    /** Whether the use key was down at the end of the last tick: a click on a key already down is the key's repeat. */
    private static boolean useWasDown;
    /** An animal that slipped from the hand while the key was held: the held key does not reach for it again, a new press does. */
    private static int slippedFrom = -1;
    /** A click waiting to be answered: the animal, and until when. */
    private static Animal pending;
    private static float pendingUntil;

    private record Start(PetSpot spot, PetBody.Stance stance) {
    }

    private Petting() {
    }

    static boolean isOn() {
        return MotionConfig.isOn(MotionConfig.Kind.PETTING);
    }

    /** The animation clock: game ticks at the player's speed setting, so the gesture stops with the game when it pauses. */
    static float now(float partialTick) {
        return clock + partialTick * pace();
    }

    static float pace() {
        return MotionConfig.speed();
    }

    /** The share of a tick the last frame was drawn at. */
    static float partialTick() {
        return partial;
    }

    static PetGesture current() {
        return current;
    }

    public static void init() {
        OtherHands.take();
    }

    /** Whether the player's own arm shows it: the setting is on and no other mod draws the hand. */
    static boolean ownHandShown() {
        return ownHand && OtherHands.mayDraw();
    }

    /** Whether petting has the hand: from here on no other mod may draw it, nor a body of its own over it (First-person Model). */
    static boolean takesHand() {
        return current != null && ownHand;
    }

    /** Whether the player's model shows it, by the setting and with no other mod animating it. */
    static boolean bodyShown() {
        return body;
    }

    /** Before anything of a frame is drawn. */
    public static void frame(float partialTick) {
        partial = partialTick;
    }

    /** Start of the game's use click: remembers an animal that could be petted if the click goes unused. */
    public static void beforeUse(Minecraft minecraft) {
        clicked = null;
        takes = false;
        taken = false;
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.gui.screen() != null || !isOn() || !canPet(player) || OtherHands.inVr()) {
            return;
        }
        Animal animal = minecraft.hitResult instanceof EntityHitResult hit ? hit.getEntity() instanceof Animal at ? at : null
                : headUnderCrosshair(minecraft, player);
        if (animal == null || !PettingRules.canBePetted(animal) || !MotionConfig.allows(MotionConfig.Kind.PETTING, animal)) {
            return;
        }
        if (PettingRules.isOwnPet(animal, player)) {
            boolean petted = useWasDown && current != null && current.targetId == animal.getId();
            if (!PettingRules.takesClick(player.isShiftKeyDown(), petted)) {
                return;
            }
            takes = PetHead.of(animal) != null;
        }
        clicked = animal;
        aimed = minecraft.hitResult != null && minecraft.hitResult.getType() != HitResult.Type.MISS;
        asked = false;
        used = false;
    }

    /** The game is about to use the click on this entity: true keeps it from that, and from the server. */
    public static boolean takes(Entity entity) {
        if (!takes || entity != clicked) {
            return false;
        }
        taken = true;
        return true;
    }

    /** Every result the game gets for the click: one that did something means the click was not ours. */
    public static void answered(InteractionResult result) {
        asked = true;
        used |= result.consumesAction();
    }

    /** End of the use click: if nothing used it, the hand goes out to the animal. */
    public static void afterUse(Minecraft minecraft) {
        Animal animal = clicked;
        clicked = null;
        takes = false;
        LocalPlayer player = minecraft.player;
        if (animal == null || player == null) {
            return;
        }
        pending = null;
        if ((taken || PettingRules.isFree(aimed, asked, used)) && minecraft.gui.screen() == null && !player.isUsingItem() && canPet(player)) {
            start(player, animal, !useWasDown, false);
        }
    }

    /**
     * An animal's head as drawn under the crosshair, where the game found no entity: heads stick out of the boxes the game looks
     * for, so a click right on a cow's face goes to the grass behind it.
     */
    private static Animal headUnderCrosshair(Minecraft minecraft, LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 view = player.getViewVector(1.0F);
        double nearest = minecraft.hitResult == null || minecraft.hitResult.getType() == HitResult.Type.MISS ? RANGE
                : Math.min(RANGE, minecraft.hitResult.getLocation().distanceTo(eye));
        Animal found = null;
        for (Animal animal : PetHead.seen()) {
            PetHead head = animal.level() == player.level() ? PetHead.of(animal) : null;
            double at = head == null ? -1.0 : head.hit(animal.position(), eye, view, AROUND);
            if (at >= 0.0 && at < nearest) {
                nearest = at;
                found = animal;
            }
        }
        return found;
    }

    /** {@code fresh}: a new press, not the held key's repeat; {@code again}: a waiting click tried again. */
    private static void start(LocalPlayer player, Animal animal, boolean fresh, boolean again) {
        float now = now(0.0F);
        if (walks(player) || !fresh && !again && animal.getId() == slippedFrom || PetHead.of(animal) == null) {
            return;
        }
        if (current != null && current.targetId != animal.getId()) {
            // Another animal: this one is let go first and the click waits for that. The held key does not switch.
            if (again || fresh) {
                if (!again) {
                    current.quit(now);
                }
                pend(animal, now);
            }
            return;
        }
        if (current != null && current.isReaching()) {
            if (fresh) {
                current.extend(now);
            }
            return;
        }
        if (current != null) {
            // Pressed again while the hand goes back: it turns round from where it is, if it still can.
            if (outOfReach(current, player, animal)) {
                if (!again) {
                    current.quit(now);
                }
                pend(animal, now);
            } else {
                current.holdAgain(now);
                PetReaction.cancelAnswer();
            }
            return;
        }
        Start start = reach(player, animal);
        if (start == null || start.spot.isCrown()) {
            PetLook.at(animal, now + WAITS);
        }
        if (start == null || again && !inView(player, start.spot.point(animal, 1.0F), animal, IN_VIEW_COS)) {
            pend(animal, now);
            return;
        }
        ownHand = true;
        see(player);
        current = new PetGesture(animal.getId(), start.spot, start.stance, now);
        PetReaction.cancelAnswer();
    }

    /** The first spot on the head the arm reaches from where the player stands, or null. */
    private static Start reach(LocalPlayer player, Animal animal) {
        PetSpot crown = PetSpot.crown();
        Start start = assess(player, animal, crown);
        if (start != null) {
            return start;
        }
        Vec3 point = crown.point(animal, 1.0F);
        return point == null || point.y - player.getY() <= HIGH ? null
                : assess(player, animal, PetSpot.cheek(animal, PetHead.of(animal), player.getEyePosition()));
    }

    private static Start assess(LocalPlayer player, Animal animal, PetSpot spot) {
        Vec3 point = spot.point(animal, 1.0F);
        if (point == null) {
            return null;
        }
        boolean right = player.getMainArm() == HumanoidArm.RIGHT;
        PetBody.Stance stance = PetBody.stance(player.position(), player.getScale(), point, true);
        PetBody at = PetBody.solve(player, 1.0F, point, right, stance, 1.0F);
        if (stance == PetBody.Stance.SIT && !at.reached) {
            stance = PetBody.Stance.KNEEL;
            at = PetBody.solve(player, 1.0F, point, right, stance, 1.0F);
        }
        return at.shortBy <= PetBody.STARTS_SHORT * player.getScale() ? new Start(spot, stance) : null;
    }

    public static void tick(Minecraft minecraft) {
        if (minecraft.isPaused()) {
            return;
        }
        LocalPlayer player = minecraft.player;
        if (minecraft.level == null || player == null) {
            forget();
            return;
        }
        clock += pace();
        float now = now(0.0F);
        if (current != null) {
            see(player);
            gesture(minecraft, player, now);
        }
        if (pending != null) {
            retry(minecraft, player, now);
        }
        PetLook.tick(player, now);
        PetReaction.tick(player, now);
        useWasDown = minecraft.options.keyUse.isDown();
        if (!useWasDown) {
            slippedFrom = -1;
        }
    }

    private static void forget() {
        current = null;
        clicked = null;
        pending = null;
        useWasDown = false;
        slippedFrom = -1;
        clock = 0.0F;
        PetHead.forget();
        PetLook.clear();
        PetReaction.cancelAnswer();
        PetEffects.clear();
    }

    /** A hand once left to another mod stays its to the end of the gesture; the model is given back as soon as it is free. */
    private static void see(LocalPlayer player) {
        ownHand &= MotionConfig.ownHand() && !OtherHands.haveOwnHand();
        body = MotionConfig.ownBody() && !OtherHands.haveBody(player);
    }

    private static void gesture(Minecraft minecraft, LocalPlayer player, float now) {
        PetGesture gesture = current;
        if (!(minecraft.level.getEntity(gesture.targetId) instanceof Animal animal) || animal.isRemoved()) {
            current = null;
            return;
        }
        boolean wasReaching = gesture.isReaching();
        if (player.hurtTime > 0 || walks(player)) {
            gesture.quit(now);
        } else if (wasReaching && !PettingRules.canBePetted(animal)) {
            gesture.walkedOff = true;
            slip(minecraft, gesture, now);
        } else if (wasReaching && lost(gesture, player, animal, now)) {
            if (gesture.touched()) {
                gesture.walkedOff = PetLook.walks(animal);
                slip(minecraft, gesture, now);
            } else {
                // Lost before the hand got there: the hand comes back and the click is tried anew.
                gesture.quit(now);
                if (minecraft.options.keyUse.isDown()) {
                    pend(animal, now);
                }
            }
        } else if (wasReaching && (!canPet(player) || minecraft.gui.screen() != null)) {
            gesture.breakOff(now);
        } else if (!minecraft.options.keyUse.isDown()) {
            gesture.letGo(now);
        }
        if (gesture.isReaching()) {
            PetEffects.tick(gesture, animal, now);
        }
        gesture.tick(now);
        if (gesture.isReaching() && gesture.touched() && gesture.touchedFeet == null) {
            gesture.touchedFeet = animal.position();
        }
        if (wasReaching && !gesture.isReaching() && gesture.strokes(now) > ANSWERED && !gesture.walkedOff) {
            PetReaction.answer(animal, now + ANSWER_DELAY, gesture.strokes(now));
        }
        if (gesture.spot.isCrown()) {
            PetLook.at(animal, now + LOOK_AFTER);
        }
        if (gesture.isOver(now)) {
            current = null;
        }
    }

    /** The animal left the hand; with the key held, the held key does not reach for it again. */
    private static void slip(Minecraft minecraft, PetGesture gesture, float now) {
        if (minecraft.options.keyUse.isDown()) {
            slippedFrom = gesture.targetId;
        }
        gesture.slipOff(now);
    }

    /** Keeps a click that cannot be answered yet, or keeps its first deadline. */
    private static void pend(Animal animal, float now) {
        if (pending != animal) {
            pending = animal;
            pendingUntil = now + WAITS;
        }
    }

    private static void retry(Minecraft minecraft, LocalPlayer player, float now) {
        Animal animal = pending;
        if (now > pendingUntil || animal.isRemoved() || !canPet(player) || walks(player) || minecraft.gui.screen() != null
                || !PettingRules.canBePetted(animal)) {
            pending = null;
            return;
        }
        float until = pendingUntil;
        pending = null;
        start(player, animal, false, true);
        if (pending == animal) {
            pendingUntil = until;
        }
    }

    /** The player walks or jumps, by the movement keys: the stance ends, smoothly. */
    private static boolean walks(LocalPlayer player) {
        return player.input.getMoveVector().lengthSquared() > 0.0F || player.input.keyPresses.jump();
    }

    private static boolean canPet(LocalPlayer player) {
        return player.getMainHandItem().isEmpty() && player.isAlive() && !player.isSpectator() && !player.isPassenger()
                && !player.isSleeping() && !player.isFallFlying() && !player.isSwimming();
    }

    /** Whether the hand under way has to let go, and not only while the head swings by. */
    private static boolean lost(PetGesture gesture, LocalPlayer player, Animal animal, float now) {
        Vec3 spot = gesture.spot.point(animal, 1.0F);
        if (spot == null || !inView(player, spot, animal, LOSE_ANGLE_COS)) {
            return true;
        }
        Vec3 from = gesture.touchedFeet;
        if (from != null && animal.position().subtract(from).horizontalDistance() > WALK_OFF) {
            return true;
        }
        double shortBy = armShort(gesture, player, spot);
        if (shortBy <= PetBody.KEEPS_SHORT * player.getScale()) {
            gesture.outSince = -1.0F;
            return false;
        }
        if (gesture.outSince < 0.0F) {
            gesture.outSince = now;
        }
        return shortBy > SWINGS_WITHIN || PetLook.walks(animal) || now - gesture.outSince > SWINGS;
    }

    private static boolean outOfReach(PetGesture gesture, LocalPlayer player, Animal animal) {
        Vec3 spot = gesture.spot.point(animal, 1.0F);
        return spot == null || !inView(player, spot, animal, LOSE_ANGLE_COS)
                || armShort(gesture, player, spot) > PetBody.KEEPS_SHORT * player.getScale();
    }

    /** How far short of the spot the arm is in the gesture's stance (blocks). */
    private static double armShort(PetGesture gesture, LocalPlayer player, Vec3 spot) {
        return PetBody.solve(player, 1.0F, spot, player.getMainArm() == HumanoidArm.RIGHT, gesture.stance, 1.0F).shortBy;
    }

    /** Whether the spot is this near the middle of the player's view, or the player looks at the animal itself. */
    private static boolean inView(LocalPlayer player, Vec3 spot, Animal animal, double cos) {
        Vec3 eye = player.getEyePosition();
        Vec3 view = player.getViewVector(1.0F);
        return spot.distanceTo(eye) < 0.3 || spot.subtract(eye).normalize().dot(view) >= cos
                || looksAt(eye, view, animal.getBoundingBox());
    }

    /** Whether the view goes to this box or passes it within {@link #LOOK_AT_COS}. */
    private static boolean looksAt(Vec3 eye, Vec3 view, AABB box) {
        if (box.contains(eye)) {
            return true;
        }
        // The box's point nearest the line of sight, near enough: from the box to the line and back a few times.
        double along = Math.max(0.0, box.getCenter().subtract(eye).dot(view));
        for (int i = 0; i < 3; i++) {
            Vec3 on = eye.add(view.scale(along));
            Vec3 nearest = new Vec3(Clamp.clamp(on.x, box.minX, box.maxX), Clamp.clamp(on.y, box.minY, box.maxY),
                    Clamp.clamp(on.z, box.minZ, box.maxZ));
            Vec3 to = nearest.subtract(eye);
            if (to.normalize().dot(view) >= LOOK_AT_COS) {
                return true;
            }
            along = Math.max(0.0, to.dot(view));
        }
        return false;
    }
}
