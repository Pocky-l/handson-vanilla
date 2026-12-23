package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.model.RabbitModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The head of a model that is not made of a list or a tree of parts. */
@Mixin(RabbitModel.class)
public interface RabbitModelAccessor {
    @Accessor("head")
    ModelPart handson_vanilla$head();
}
