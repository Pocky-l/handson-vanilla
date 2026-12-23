package com.pockyl.handson_vanilla.client.petting;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.phys.Vec3;

import com.pockyl.handson_vanilla.Clamp;
import com.pockyl.handson_vanilla.client.BlockSounds;
import com.pockyl.handson_vanilla.mixin.MobInvoker;

import java.util.HashMap;
import java.util.Map;

/**
 * What a petting sounds and looks like, for this player alone: a soft brush of the palm on each press, a small heart now and then as
 * a stroke ends, and when the hand has left the animal's own voice, at most every twelve seconds, with up to three hearts.
 */
final class PetEffects {
    /** Where in a stroke things happen. */
    private static final float BRUSH_AT = 0.06F;
    private static final float HEART_AT = 0.62F;
    private static final int HEART_EVERY = 3;
    /** An animal speaks at a touch at most this often (ticks). */
    private static final float VOICE_PAUSE = 240.0F;
    private static final float VOICE_VOLUME = 0.6F;
    /** Below the footsteps: a hand on fur is barely heard. */
    private static final float BRUSH_VOLUME = 0.12F;
    private static final Identifier HEART = Identifier.withDefaultNamespace("heart");
    /** Hearts added to the answer's first, one a full stroke. */
    private static final int HEARTS_MORE = 2;

    private static final Map<Integer, Float> SPOKE_AT = new HashMap<>();

    private PetEffects() {
    }

    static void clear() {
        SPOKE_AT.clear();
    }

    /** Runs the effects whose moment fell into the tick that just ended. */
    static void tick(PetGesture gesture, Animal animal, float now) {
        float before = gesture.strokesBefore(now);
        float after = gesture.strokes(now);
        ClientLevel level = Minecraft.getInstance().level;
        PetFrame frame = after <= 0.0F || gesture.contact(now) < 0.5F || level == null ? null : PetFrame.of(gesture, animal, now, 1.0F);
        if (frame == null) {
            return;
        }
        RandomSource random = level.getRandom();
        if (crossed(before, after, BRUSH_AT)) {
            level.playLocalSound(frame.palm.x, frame.palm.y, frame.palm.z, BlockSounds.WOOL_HIT, SoundSource.NEUTRAL, BRUSH_VOLUME,
                    1.2F + random.nextFloat() * 0.2F, false);
        }
        if (crossed(before, after, HEART_AT) && Mth.floor(after - HEART_AT) % HEART_EVERY == 0) {
            Vec3 side = frame.stroke.cross(frame.normal);
            heart(level, frame.palm.add(frame.normal.scale(0.14)).add(side.scale((random.nextDouble() - 0.5) * 0.2)));
        }
    }

    /** The hand has left: the animal answers with its voice and hearts over its head, one for a pat and up to three for more. */
    static void answer(Animal animal, float strokes) {
        ClientLevel level = Minecraft.getInstance().level;
        PetHead head = PetHead.of(animal);
        if (level == null || head == null) {
            return;
        }
        Vec3 top = animal.position().add(head.middle()).add(0.0, Math.max(head.half().y, head.half().z), 0.0);
        int hearts = 1 + Clamp.clamp(Mth.floor(strokes), 0, HEARTS_MORE);
        for (int i = 0; i < hearts; i++) {
            double across = hearts == 1 ? 0.0 : (i / (hearts - 1.0) - 0.5) * 0.36;
            heart(level, top.add(head.right().scale(across)).add(0.0, 0.18 + 0.07 * (i % 2), 0.0));
        }
        float now = Petting.now(0.0F);
        SPOKE_AT.values().removeIf(at -> now - at >= VOICE_PAUSE);
        SoundEvent voice = animal.isSilent() || SPOKE_AT.containsKey(animal.getId()) ? null : voice(animal);
        if (voice != null) {
            SPOKE_AT.put(animal.getId(), now);
            level.playLocalSound(top.x, top.y, top.z, voice, SoundSource.NEUTRAL, VOICE_VOLUME, animal.getVoicePitch(), false);
        }
    }

    /** What it says to a hand: its usual voice, but a cat purrs, a wolf pants and a fox does not screech. */
    private static SoundEvent voice(Animal animal) {
        if (animal instanceof Cat) {
            var sounds = animal.get(DataComponents.CAT_SOUND_VARIANT);
            return sounds == null ? null : (animal.isBaby() ? sounds.value().babySounds() : sounds.value().adultSounds()).purrSound().map(Holder::value).orElse(null);
        }
        if (animal instanceof Wolf) {
            var sounds = animal.get(DataComponents.WOLF_SOUND_VARIANT);
            return sounds == null ? null : (animal.isBaby() ? sounds.value().babySounds() : sounds.value().adultSounds()).pantSound().map(Holder::value).orElse(null);
        }
        return animal instanceof Fox ? SoundEvents.FOX_AMBIENT : ((MobInvoker) animal).handson_vanilla$ambientSound();
    }

    /** True when {@code at} (a moment within a stroke) lies between the two stroke counts. */
    private static boolean crossed(float before, float after, float at) {
        return Mth.floor(after - at) > Mth.floor(before - at) && after - at >= 0.0F;
    }

    private static void heart(ClientLevel level, Vec3 at) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureAtlasSprite sprite = minecraft.getAtlasManager().getAtlasOrThrow(AtlasIds.PARTICLES).getSprite(HEART);
        minecraft.particleEngine.add(new PetHeartParticle(level, at.x, at.y, at.z, sprite));
    }
}
