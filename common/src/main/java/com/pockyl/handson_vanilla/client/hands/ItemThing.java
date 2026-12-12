package com.pockyl.handson_vanilla.client.hands;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import com.pockyl.diegesis.api.client.motion.MotionThing;

import java.util.function.Supplier;

/**
 * An item in the hand of a motion, as its model is, about its middle.
 *
 * @param later what it has become (a bucket filled); nothing while it is still itself
 */
record ItemThing(ItemStack stack, Supplier<ItemStack> later) implements MotionThing {
    /** The item as it is now: the stack in the hand may be used up the next moment. Null for no item. */
    static MotionThing of(ItemStack stack) {
        return of(stack, () -> ItemStack.EMPTY);
    }

    static MotionThing of(ItemStack stack, Supplier<ItemStack> later) {
        return stack.isEmpty() ? null : new ItemThing(stack.copyWithCount(1), later);
    }

    @Override
    public void draw(PoseStack pose, MultiBufferSource buffers, View view) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack become = later.get();
        pose.pushPose();
        pose.scale(16.0F, 16.0F, 16.0F);
        minecraft.getItemRenderer().renderStatic(become.isEmpty() ? stack : become, ItemDisplayContext.NONE, view.light(), OverlayTexture.NO_OVERLAY, pose, buffers,
                minecraft.level, 0);
        pose.popPose();
    }
}
