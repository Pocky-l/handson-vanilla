package com.pockyl.handson_vanilla.neoforge;

import net.neoforged.fml.ModLoadingContext;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

import com.pockyl.handson_vanilla.client.hands.MotionScreen;

/**
 * The animations' options behind the mod list's Config button. Apart from {@link NeoForgeClient}, which a dedicated server links as
 * it looks whether to run it: a class that makes screens cannot even be linked there.
 */
final class ConfigButton {
    private ConfigButton() {
    }

    static void register() {
        ModLoadingContext.get().getActiveContainer().registerExtensionPoint(IConfigScreenFactory.class,
                (container, parent) -> new MotionScreen(parent));
    }
}
