package com.pockyl.handson_vanilla.forge;

import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModLoadingContext;

import com.pockyl.handson_vanilla.client.hands.MotionScreen;

/**
 * The animations' options behind the mod list's Config button. Apart from {@link ForgeClient}, which a dedicated server links as
 * it looks whether to run it: a class that makes screens cannot even be linked there.
 */
final class ConfigButton {
    private ConfigButton() {
    }

    static void register() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> new MotionScreen(parent)));
    }
}
