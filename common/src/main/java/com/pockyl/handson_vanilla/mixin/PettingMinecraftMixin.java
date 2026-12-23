package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.pockyl.handson_vanilla.client.petting.Petting;

/** The use click runs exactly as the game has it; petting looks at it before and after and starts only when nothing took it. */
@Mixin(Minecraft.class)
abstract class PettingMinecraftMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void handson_vanilla$beforeUse(CallbackInfo info) {
        Petting.beforeUse((Minecraft) (Object) this);
    }

    @Inject(method = "startUseItem", at = @At("RETURN"))
    private void handson_vanilla$afterUse(CallbackInfo info) {
        Petting.afterUse((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void handson_vanilla$tick(CallbackInfo info) {
        Petting.tick((Minecraft) (Object) this);
    }
}
