package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import com.pockyl.handson_vanilla.client.DrawnEntity;

@Mixin(EntityRenderState.class)
abstract class EntityRenderStateMixin implements DrawnEntity {
    @Unique
    private Entity handson_vanilla$drawn;

    @Override
    public Entity handson_vanilla$entity() {
        return handson_vanilla$drawn;
    }

    @Override
    public void handson_vanilla$entity(Entity entity) {
        handson_vanilla$drawn = entity;
    }
}
