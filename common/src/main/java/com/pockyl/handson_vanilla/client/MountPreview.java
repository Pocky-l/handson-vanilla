package com.pockyl.handson_vanilla.client;

import net.minecraft.client.renderer.entity.state.CamelRenderState;
import net.minecraft.client.renderer.entity.state.EquineRenderState;
import net.minecraft.client.renderer.entity.state.LlamaRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * What the animal at the mount station would wear, shown on it see-through while the player carries it: a saddle, horse armour,
 * a llama's carpet. Here they are all the animal's equipment, drawn by the game's equipment layers from its render state: the
 * carried thing goes into the state where that slot is empty ({@link #extracted}), and the layer draws it see-through
 * ({@code MountEquipmentPreviewMixin}), exactly where the real one will sit. Only the game's own renderers show it: another
 * mod's (Icy's Better Horses' breeds) draw nothing more. Nothing else is drawn on the animal: no slots, no squares, no icons.
 */
public final class MountPreview {
    /** How opaque the preview is at full strength. */
    private static final float ALPHA = 0.7F;
    private static final float FADE = 8.0F;
    /** The render states the preview went into, with the stack put there (one animal, read once a frame). */
    private static final Map<Object, ItemStack> PUT = new WeakHashMap<>();

    private static boolean failed;

    private static int entity = -1;
    private static ItemStack shown = ItemStack.EMPTY;
    private static boolean wanted;
    private static float strength;
    private static long lastNanos;

    /** How strongly the preview put into a state this frame is drawn. */
    private static float putAlpha;
    /** While an equipment layer draws the previewed stack: how strongly, else below 0. */
    private static float layerAlpha = -1.0F;
    private static Identifier layerTexture;
    private static boolean layerHooked;

    private MountPreview() {
    }

    /**
     * The station shows {@code stack} on {@code animal} (empty or null: nothing), called every frame it is open: it fades in, or
     * out when it changes. The fade goes on here, not where it is drawn, as a layer that no longer draws (armour put on) would
     * leave it stuck.
     */
    static void show(Entity animal, ItemStack stack) {
        step();
        boolean same = animal != null && animal.getId() == entity && ItemStack.isSameItemSameComponents(stack, shown);
        if (stack.isEmpty() || animal == null || !same && strength > 0.02F) {
            // Nothing to show, or another thing on the cursor: the old one goes first.
            wanted = false;
            return;
        }
        entity = animal.getId();
        shown = stack.copyWithCount(1);
        wanted = true;
    }

    /** The station is gone: nothing is shown any more. */
    static void clear() {
        wanted = false;
        strength = 0.0F;
        entity = -1;
        shown = ItemStack.EMPTY;
        lastNanos = 0L;
    }

    private static void step() {
        long now = Util.getNanos();
        float dt = lastNanos == 0L ? 0.0F : Math.min(0.1F, (now - lastNanos) / 1.0E9F);
        lastNanos = now;
        float goal = wanted ? 1.0F : 0.0F;
        strength += (goal - strength) * (1.0F - (float) Math.exp(-FADE * dt));
        if (!wanted && strength < 0.01F) {
            strength = 0.0F;
            entity = -1;
            shown = ItemStack.EMPTY;
        }
    }

    /** How strongly to draw the preview on {@code animal} now, 0 when not at all. */
    private static float alpha(Entity animal) {
        return animal.getId() == entity ? strength * ALPHA : 0.0F;
    }

    /**
     * {@code animal} has just been read into {@code state} for drawing: the saddle, armour or carpet carried to it goes into the
     * state where that slot is empty, for its equipment layer to draw. A state of another mod's renderer is left alone.
     */
    public static void extracted(Entity animal, Object state) {
        if (failed || state == null || animal.getId() != entity || shown.isEmpty() || alpha(animal) <= 0.0F
                || !state.getClass().getName().startsWith("net.minecraft.")) {
            return;
        }
        Equippable equippable = shown.get(DataComponents.EQUIPPABLE);
        if (equippable == null) {
            return;
        }
        ItemStack stack = shown;
        if (equippable.slot() == EquipmentSlot.SADDLE) {
            if (state instanceof EquineRenderState equine && equine.saddle.isEmpty()) {
                equine.saddle = stack;
            } else if (state instanceof CamelRenderState camel && camel.saddle.isEmpty()) {
                camel.saddle = stack;
            } else {
                return;
            }
        } else if (equippable.slot() == EquipmentSlot.BODY) {
            if (state instanceof EquineRenderState equine && equine.bodyArmorItem.isEmpty()) {
                equine.bodyArmorItem = stack;
            } else if (state instanceof LlamaRenderState llama && llama.bodyItem.isEmpty()) {
                llama.bodyItem = stack;
            } else {
                return;
            }
        } else {
            return;
        }
        PUT.put(state, stack);
        putAlpha = alpha(animal);
    }

    /** An equipment layer starts drawing {@code stack} for {@code state}: the previewed one is drawn see-through. */
    public static void beginLayer(Object state, ItemStack stack) {
        layerAlpha = !PUT.isEmpty() && PUT.get(state) == stack ? putAlpha : -1.0F;
        layerTexture = null;
        layerHooked = false;
    }

    /** The layer's texture, kept for the see-through kind of its render type. */
    public static Identifier layerTexture(Identifier texture) {
        if (layerAlpha >= 0.0F) {
            layerTexture = texture;
        }
        return texture;
    }

    /** The layer's render type: see-through for the preview. */
    public static RenderType layerRenderType(RenderType renderType) {
        if (layerAlpha < 0.0F || layerTexture == null) {
            return renderType;
        }
        layerHooked = true;
        return RenderTypes.entityTranslucent(layerTexture);
    }

    /** The layer's colour: faded for the preview. */
    public static int layerColor(int color) {
        return layerAlpha < 0.0F ? color : ARGB.color(Math.round(ARGB.alpha(color) * layerAlpha), color & 0xFFFFFF);
    }

    /**
     * The layer is done. If it drew the preview without its see-through kind (another mod changed the layer), the preview is off
     * until the game restarts, said once in the log: it would look put on. The station goes on without it.
     */
    public static void endLayer() {
        if (layerAlpha >= 0.0F && layerTexture != null && !layerHooked && !failed) {
            failed = true;
            HandsOnVanilla.LOGGER.warn("The mount station's see-through saddle, armour and carpet are off: the game's equipment "
                    + "layer draws them another way");
        }
        layerAlpha = -1.0F;
    }

    /** Whether {@code stack} is something the mount station previews: a saddle, horse armour or a carpet. */
    static boolean previewed(ItemStack stack) {
        Equippable equippable = stack.get(DataComponents.EQUIPPABLE);
        return equippable != null && (equippable.slot() == EquipmentSlot.SADDLE || equippable.slot() == EquipmentSlot.BODY)
                || IcyHorses.isUpgradedSaddle(stack);
    }
}
