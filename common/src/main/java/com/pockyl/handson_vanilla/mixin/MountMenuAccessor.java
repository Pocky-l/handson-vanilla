package com.pockyl.handson_vanilla.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.AbstractMountInventoryMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The animal's own inventory in its menu, which the chest's slots are over (the saddle and the armour have their own). */
@Mixin(AbstractMountInventoryMenu.class)
public interface MountMenuAccessor {
    @Accessor("mountContainer")
    Container handson_vanilla$mountContainer();
}
