package com.pockyl.handson_vanilla.mixin;

import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** What an animal's model draws as its head, and how a young one's is sized: where a hand pets it. */
@Mixin(AgeableListModel.class)
public interface AgeableListModelAccessor {
    @Invoker("headParts")
    Iterable<ModelPart> handson_vanilla$headParts();

    @Invoker("bodyParts")
    Iterable<ModelPart> handson_vanilla$bodyParts();

    @Accessor("scaleHead")
    boolean handson_vanilla$scaleHead();

    @Accessor("babyYHeadOffset")
    float handson_vanilla$babyYHeadOffset();

    @Accessor("babyZHeadOffset")
    float handson_vanilla$babyZHeadOffset();

    @Accessor("babyHeadScale")
    float handson_vanilla$babyHeadScale();

    @Accessor("babyBodyScale")
    float handson_vanilla$babyBodyScale();

    @Accessor("bodyYOffset")
    float handson_vanilla$bodyYOffset();
}
