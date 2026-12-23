package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.pockyl.handson_vanilla.client.DrawnEntity;
import com.pockyl.handson_vanilla.client.petting.PetLook;

/** Everything of an entity in the world is read here before it is drawn: a petted animal with its head turned to the player. */
@Mixin(EntityRenderDispatcher.class)
abstract class EntityDrawnMixin {
    @Inject(method = "extractEntity", at = @At("HEAD"))
    private void handson_vanilla$look(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> result) {
        if (entity instanceof Animal animal) {
            PetLook.putOn(animal, partialTick);
        }
    }

    @Inject(method = "extractEntity", at = @At("RETURN"))
    private void handson_vanilla$drawn(Entity entity, float partialTick, CallbackInfoReturnable<EntityRenderState> result) {
        if (entity instanceof Animal animal) {
            PetLook.takeOff(animal);
        }
        if (((Object) result.getReturnValue()) instanceof DrawnEntity drawn) {
            drawn.handson_vanilla$entity(entity);
        }
    }
}
