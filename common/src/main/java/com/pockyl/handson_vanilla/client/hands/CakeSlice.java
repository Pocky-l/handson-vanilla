package com.pockyl.handson_vanilla.client.hands;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

import com.pockyl.diegesis.api.client.motion.MotionThing;

/** A slice off a cake: the two pixels a bite takes, half as deep, in the cake's own textures. */
final class CakeSlice implements MotionThing {
    private static final ResourceLocation TOP = ResourceLocation.withDefaultNamespace("block/cake_top");
    private static final ResourceLocation SIDE = ResourceLocation.withDefaultNamespace("block/cake_side");
    private static final ResourceLocation INNER = ResourceLocation.withDefaultNamespace("block/cake_inner");
    private static final ResourceLocation BOTTOM = ResourceLocation.withDefaultNamespace("block/cake_bottom");
    // Pixels: half of it across, its height, half of it deep.
    private static final float X = 1.5F;
    private static final float H = 8.0F;
    private static final float Z = 3.5F;

    @Override
    public void draw(PoseStack pose, MultiBufferSource buffers, View view) {
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        VertexConsumer to = buffers.getBuffer(Sheets.cutoutBlockSheet());
        PoseStack.Pose at = pose.last();
        float top = H / 2.0F;
        float low = -top;
        TextureAtlasSprite side = atlas.apply(SIDE);
        TextureAtlasSprite inner = atlas.apply(INNER);
        // The front is the crust, the rest is cut.
        quad(view, to, at, side, 0, 0, 1, 2, 8, 2 + 2 * X, 8 + H, -X, top, Z, -X, low, Z, X, low, Z, X, top, Z);
        quad(view, to, at, inner, 0, 0, -1, 2, 8, 2 + 2 * X, 8 + H, X, top, -Z, X, low, -Z, -X, low, -Z, -X, top, -Z);
        quad(view, to, at, inner, -1, 0, 0, 4, 8, 4 + 2 * Z, 8 + H, -X, top, -Z, -X, low, -Z, -X, low, Z, -X, top, Z);
        quad(view, to, at, inner, 1, 0, 0, 4, 8, 4 + 2 * Z, 8 + H, X, top, Z, X, low, Z, X, low, -Z, X, top, -Z);
        quad(view, to, at, atlas.apply(TOP), 0, 1, 0, 3, 5, 3 + 2 * X, 5 + 2 * Z, -X, top, -Z, -X, top, Z, X, top, Z, X, top, -Z);
        quad(view, to, at, atlas.apply(BOTTOM), 0, -1, 0, 3, 5, 3 + 2 * X, 5 + 2 * Z, -X, low, Z, -X, low, -Z, X, low, -Z, X, low, Z);
    }

    /** Four corners: upper left, lower left, lower right, upper right. */
    private static void quad(View view, VertexConsumer to, PoseStack.Pose pose, TextureAtlasSprite sprite, int nx, int ny, int nz,
            float u0, float v0, float u1, float v1, float... at) {
        for (int i = 0; i < 4; i++) {
            float u = i < 2 ? u0 : u1;
            float v = i == 0 || i == 3 ? v0 : v1;
            view.vertex(to, pose, at[i * 3], at[i * 3 + 1], at[i * 3 + 2], sprite.getU(u / 16.0F), sprite.getV(v / 16.0F), nx, ny, nz, 0xFFFFFF);
        }
    }
}
