package com.pockyl.handson_vanilla.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

import com.pockyl.handson_vanilla.client.hands.MotionScreen;

/** The animations' options behind Mod Menu's config button. */
public final class ModMenuPlugin implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return MotionScreen::new;
    }
}
