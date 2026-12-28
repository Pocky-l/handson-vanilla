package com.pockyl.handson_vanilla.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.util.Arrays;

import com.pockyl.handson_vanilla.client.VanillaConfig.Switch;
import com.pockyl.handson_vanilla.client.hands.MotionScreen;

/**
 * The stations' switches in game ({@link VanillaConfig}), opened from the mod list; the hand animations' own screen is a button away.
 * A change counts at once, only the furnaces' look in the world waits for a restart.
 */
public final class StationScreen extends OptionsSubScreen {
    private static final String KEY = "handson_vanilla.stations.";

    public StationScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "title"));
    }

    @Override
    protected void addOptions() {
        list.addSmall(Arrays.stream(Switch.values()).map(StationScreen::toggle).toArray(OptionInstance[]::new));
    }

    @Override
    protected void addFooter() {
        LinearLayout buttons = layout.addToFooter(LinearLayout.horizontal().spacing(8));
        buttons.addChild(Button.builder(Component.translatable("handson_vanilla.animations.title").append(CommonComponents.ELLIPSIS),
                button -> minecraft.gui.setScreen(new MotionScreen(this))).build());
        buttons.addChild(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).build());
    }

    @Override
    public void removed() {
        VanillaConfig.save();
    }

    /** A block's switch bears the block's own name, as the game has it in every language. */
    private static OptionInstance<Boolean> toggle(Switch option) {
        String name = switch (option) {
            case FURNACE_DOORS, MOUNTS, RECIPE_BOOK -> KEY + option.key;
            default -> Util.makeDescriptionId("block", net.minecraft.resources.Identifier.withDefaultNamespace(option.key));
        };
        String hint = switch (option) {
            case FURNACE_DOORS, MOUNTS, RECIPE_BOOK -> option.key;
            case FURNACE, SMOKER, BLAST_FURNACE -> "furnace";
            default -> "station";
        };
        return OptionInstance.createBoolean(name, OptionInstance.cachedConstantTooltip(Component.translatable(KEY + hint + ".hint")),
                option.isOn(), option::set);
    }
}
