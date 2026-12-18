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

/**
 * The book on its way into or out of a chiseled bookshelf: the very one the shelf's texture shows in that slot, its spine cut out
 * of that texture (a resource pack's too) and its covers carried on from the spine's edges.
 */
final class ShelfBook implements MotionThing {
    private static final Identifier SHELF = Identifier.withDefaultNamespace("block/chiseled_bookshelf_occupied");
    private static final Identifier PAPER = Identifier.withDefaultNamespace("block/white_concrete");
    // Pixels.
    private static final float DEPTH = 5.0F;
    private static final float COVER = 0.6F;
    /** How far the pages stand back from the covers' edges. */
    private static final float INSET = 0.5F;
    private static final int PAGES = 0xEBDDB8;
    private static final int WHITE = 0xFFFFFF;

    private final int slot;
    private final boolean glint;
    /** The shelf's own books' texture; vanilla's (a pack's) when null. */
    private final TextureAtlasSprite books;

    ShelfBook(int slot, boolean glint, TextureAtlasSprite books) {
        this.slot = slot;
        this.glint = glint;
        this.books = books;
    }

    @Override
    public void draw(PoseStack pose, SceneBuffers buffers, View view) {
        paint(pose, buffers.getBuffer(RenderTypes.entityCutout(TextureAtlas.LOCATION_BLOCKS)), view);
        if (glint) {
            paint(pose, buffers.getBuffer(RenderTypes.entityGlint()), view);
        }
    }

    private void paint(PoseStack pose, VertexConsumer to, View view) {
        var atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        TextureAtlasSprite shelf = books != null ? books : atlas.getSprite(SHELF);
        TextureAtlasSprite paper = atlas.getSprite(PAPER);
        float w = ShelfMath.width() / 2.0F;
        float h = (ShelfMath.bottom(slot) - ShelfMath.top(slot)) / 2.0F;
        Painter painter = new Painter(pose.last(), to, view, w, h);
        painter.sprite = shelf;
        painter.color = WHITE;
        painter.spine = true;
        painter.box(-w, -h, -COVER, w, h, 0.0F);
        painter.spine = false;
        painter.box(-w, -h, -DEPTH, -w + COVER, h, -COVER);
        painter.box(w - COVER, -h, -DEPTH, w, h, -COVER);
        painter.sprite = paper;
        painter.color = PAGES;
        painter.box(-w + COVER, -h + INSET, -DEPTH + INSET, w - COVER, h - INSET, -COVER);
    }

    private final class Painter {
        private final PoseStack.Pose pose;
        private final VertexConsumer to;
        private final View view;
        private final float w;
        private final float h;
        private TextureAtlasSprite sprite;
        private int color;
        /** The spine's own pixels; else the pixel column of its edge, carried on over the cover. */
        private boolean spine;

        Painter(PoseStack.Pose pose, VertexConsumer to, View view, float w, float h) {
            this.pose = pose;
            this.to = to;
            this.view = view;
            this.w = w;
            this.h = h;
        }

        void box(float x0, float y0, float z0, float x1, float y1, float z1) {
            quad(0, 0, 1, x0, y1, z1, x0, y0, z1, x1, y0, z1, x1, y1, z1);
            quad(0, 0, -1, x1, y1, z0, x1, y0, z0, x0, y0, z0, x0, y1, z0);
            quad(-1, 0, 0, x0, y1, z0, x0, y0, z0, x0, y0, z1, x0, y1, z1);
            quad(1, 0, 0, x1, y1, z1, x1, y0, z1, x1, y0, z0, x1, y1, z0);
            quad(0, 1, 0, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
            quad(0, -1, 0, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1);
        }

        private void quad(int nx, int ny, int nz, float... at) {
            for (int i = 0; i < at.length; i += 3) {
                float x = at[i];
                float y = at[i + 1];
                float u = 8.0F;
                float v = 8.0F;
                if (color == WHITE) {
                    // Just inside the spine's edges: a half pixel in where one pixel's colour is carried on.
                    float edge = spine && nz != 0 ? 0.01F : 0.5F;
                    float across = spine ? x : Math.signum(x) * w;
                    u = ShelfMath.left(slot) + clamp(across + w, 2.0F * w, edge);
                    v = ShelfMath.top(slot) + clamp(h - y, 2.0F * h, ny != 0 ? 0.5F : 0.01F);
                }
                view.vertex(to, pose, x, y, at[i + 2], sprite.getU(u / 16.0F), sprite.getV(v / 16.0F), nx, ny, nz, color);
            }
        }

        private static float clamp(float value, float size, float edge) {
            return Math.max(edge, Math.min(value, size - edge));
        }
    }
}
