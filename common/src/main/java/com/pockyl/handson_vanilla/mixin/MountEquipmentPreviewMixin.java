package com.pockyl.handson_vanilla.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.EquipmentLayerRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.EquipmentAsset;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.MountPreview;

/**
 * The game's equipment layers draw the saddle, armour or carpet the mount station put into the animal's render state
 * see-through: the same model and texture as the real one, so it sits exactly where that will.
 */
@Mixin(EquipmentLayerRenderer.class)
abstract class MountEquipmentPreviewMixin {
    private static final String RENDER_LAYERS = "renderLayers(Lnet/minecraft/client/resources/model/EquipmentClientInfo$LayerType;"
            + "Lnet/minecraft/resources/ResourceKey;Lnet/minecraft/client/model/Model;Ljava/lang/Object;"
            + "Lnet/minecraft/world/item/ItemStack;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/resources/Identifier;II)V";
    private static final String SUBMIT = "Lnet/minecraft/client/renderer/OrderedSubmitNodeCollector;submitModel("
            + "Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;"
            + "Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;I"
            + "Lnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V";
    private static final String CUTOUT = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCull("
            + "Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;";
    private static final String CUTOUT_GLINT = "Lnet/minecraft/client/renderer/rendertype/RenderTypes;armorCutoutNoCullGlint("
            + "Lnet/minecraft/resources/Identifier;)Lnet/minecraft/client/renderer/rendertype/RenderType;";

    @Inject(method = RENDER_LAYERS, at = @At("HEAD"))
    private void handson_vanilla$begin(EquipmentClientInfo.LayerType layerType, ResourceKey<EquipmentAsset> asset, Model<?> model,
            Object state, ItemStack stack, PoseStack pose, SubmitNodeCollector collector, int light, @Nullable Identifier texture,
            int outlineColor, int order, CallbackInfo ci) {
        MountPreview.beginLayer(state, stack);
    }

    @Inject(method = RENDER_LAYERS, at = @At("RETURN"))
    private void handson_vanilla$end(EquipmentClientInfo.LayerType layerType, ResourceKey<EquipmentAsset> asset, Model<?> model,
            Object state, ItemStack stack, PoseStack pose, SubmitNodeCollector collector, int light, @Nullable Identifier texture,
            int outlineColor, int order, CallbackInfo ci) {
        MountPreview.endLayer();
    }

    @ModifyArg(method = RENDER_LAYERS, at = @At(value = "INVOKE", target = CUTOUT))
    private Identifier handson_vanilla$texture(Identifier texture) {
        return MountPreview.layerTexture(texture);
    }

    @ModifyArg(method = RENDER_LAYERS, at = @At(value = "INVOKE", target = CUTOUT_GLINT))
    private Identifier handson_vanilla$glintTexture(Identifier texture) {
        return MountPreview.layerTexture(texture);
    }

    @ModifyArg(method = RENDER_LAYERS, at = @At(value = "INVOKE", target = SUBMIT, ordinal = 0), index = 3)
    private RenderType handson_vanilla$renderType(RenderType renderType) {
        return MountPreview.layerRenderType(renderType);
    }

    @ModifyArg(method = RENDER_LAYERS, at = @At(value = "INVOKE", target = SUBMIT, ordinal = 0), index = 6)
    private int handson_vanilla$color(int color) {
        return MountPreview.layerColor(color);
    }
}
