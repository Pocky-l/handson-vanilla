package com.pockyl.handson_vanilla.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/**
 * A texture drawn in code and uploaded again whenever its pixels change, registered under {@code id}: the game's
 * {@code DynamicTexture} before Minecraft 26.4 made a texture made in code a provider of its GPU resources. Same size, format
 * and sampler (repeat, nearest) as that one.
 */
final class PaintedTexture {
    private final TextureResources resources;
    private NativeImage pixels;

    /** Registers {@code pixels} (kept, uploaded now) as the texture {@code id}. */
    PaintedTexture(Identifier id, NativeImage pixels) {
        this.pixels = pixels;
        this.resources = TextureResources.from2dImage(id::toString, pixels);
        Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(resources));
    }

    NativeImage pixels() {
        return pixels;
    }

    /** Takes {@code image} (of the same size) in place of the pixels, which are closed; {@link #upload()} shows it. */
    void setPixels(NativeImage image) {
        pixels.close();
        pixels = image;
    }

    void upload() {
        pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture());
    }
}
