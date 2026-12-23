package com.pockyl.handson_vanilla.client;

import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/**
 * The block sounds the stations play on their own. Since Minecraft 26.4 a block's sounds are data (block sound sets) and
 * these events left {@code SoundEvents}; the sounds themselves are still the game's, by the same ids.
 */
public final class BlockSounds {
    static final SoundEvent ANVIL_PLACE = of("block.anvil.place");
    static final SoundEvent GLASS_HIT = of("block.glass.hit");
    static final SoundEvent GLASS_PLACE = of("block.glass.place");
    static final SoundEvent NETHERITE_BLOCK_HIT = of("block.netherite_block.hit");
    static final SoundEvent SAND_HIT = of("block.sand.hit");
    static final SoundEvent STONE_HIT = of("block.stone.hit");
    static final SoundEvent WOOD_HIT = of("block.wood.hit");
    static final SoundEvent WOOL_BREAK = of("block.wool.break");
    public static final SoundEvent WOOL_HIT = of("block.wool.hit");
    static final SoundEvent WOOL_PLACE = of("block.wool.place");

    private BlockSounds() {
    }

    private static SoundEvent of(String name) {
        return SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(name));
    }
}
