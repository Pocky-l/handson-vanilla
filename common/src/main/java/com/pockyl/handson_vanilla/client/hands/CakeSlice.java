package com.pockyl.handson_vanilla.client.hands;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;

import com.pockyl.diegesis.api.client.SceneBuffers;
import com.pockyl.diegesis.api.client.motion.MotionThing;

/** A slice off a cake: the two pixels a bite takes, half as deep, in the cake's own textures. */
final class CakeSlice implements MotionThing {
    private static final Identifier TOP = Identifier.withDefaultNamespace("block/cake_top");
    private static final Identifier SIDE = Identifier.withDefaultNamespace("block/cake_side");
    private static final Identifier INNER = Identifier.withDefaultNamespace("block/cake_inner");
    private static final Identifier BOTTOM = Identifier.withDefaultNamespace("block/cake_bottom");
    // Pixels: half of it across, its height, half of it deep.
    private static final float X = 1.5F;
    private static final float H = 8.0F;
    private static final float Z = 3.5F;

    @Override
    public void draw(PoseStack pose, SceneBuffers buffers, View view) {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        VertexConsumer to = buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose at = pose.last();
        float top = H / 2.0F;
        float low = -top;
        TextureAtlasSprite side = atlas.getSprite(SIDE);
        TextureAtlasSprite inner = atlas.getSprite(INNER);
        // The front is the crust, the rest is cut.
        quad(view, to, at, side, 0, 0, 1, 2, 8, 2 + 2 * X, 8 + H, -X, top, Z, -X, low, Z, X, low, Z, X, top, Z);
        quad(view, to, at, inner, 0, 0, -1, 2, 8, 2 + 2 * X, 8 + H, X, top, -Z, X, low, -Z, -X, low, -Z, -X, top, -Z);
        quad(view, to, at, inner, -1, 0, 0, 4, 8, 4 + 2 * Z, 8 + H, -X, top, -Z, -X, low, -Z, -X, low, Z, -X, top, Z);
        quad(view, to, at, inner, 1, 0, 0, 4, 8, 4 + 2 * Z, 8 + H, X, top, Z, X, low, Z, X, low, -Z, X, top, -Z);
        quad(view, to, at, atlas.getSprite(TOP), 0, 1, 0, 3, 5, 3 + 2 * X, 5 + 2 * Z, -X, top, -Z, -X, top, Z, X, top, Z, X, top, -Z);
        quad(view, to, at, atlas.getSprite(BOTTOM), 0, -1, 0, 3, 5, 3 + 2 * X, 5 + 2 * Z, -X, low, Z, -X, low, -Z, X, low, -Z, X, low, Z);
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
