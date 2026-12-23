package com.pockyl.handson_vanilla.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** A mob's own voice. */
@Mixin(Mob.class)
public interface MobInvoker {
    @Invoker("getAmbientSound")
    SoundEvent handson_vanilla$ambientSound();
}
