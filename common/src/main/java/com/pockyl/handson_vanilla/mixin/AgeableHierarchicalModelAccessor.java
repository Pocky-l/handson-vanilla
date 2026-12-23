package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.model.AgeableHierarchicalModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** How a young animal's model is sized. */
@Mixin(AgeableHierarchicalModel.class)
public interface AgeableHierarchicalModelAccessor {
    @Accessor("youngScaleFactor")
    float handson_vanilla$youngScaleFactor();

    @Accessor("bodyYOffset")
    float handson_vanilla$bodyYOffset();
}
