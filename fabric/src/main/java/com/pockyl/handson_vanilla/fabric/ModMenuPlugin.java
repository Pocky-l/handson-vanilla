package com.pockyl.handson_vanilla.fabric;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

import com.pockyl.handson_vanilla.client.StationScreen;

/** The mod's options behind Mod Menu's config button. */
public final class ModMenuPlugin implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return StationScreen::new;
    }
}
