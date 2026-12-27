package com.pockyl.handson_vanilla.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.Arrays;

import com.pockyl.handson_vanilla.client.VanillaConfig.Switch;
import com.pockyl.handson_vanilla.client.hands.MotionScreen;

/**
 * The stations' switches in game ({@link VanillaConfig}), opened from the mod list; the hand animations' own screen is a button away.
 * A change counts at once, only the furnaces' look in the world waits for a restart.
 */
public final class StationScreen extends OptionsSubScreen {
    private static final String KEY = "handson_vanilla.stations.";

    private OptionsList list;

    public StationScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        list = new OptionsList(minecraft, width, height, 32, height - 32, 25);
        list.addSmall(Arrays.stream(Switch.values()).map(StationScreen::toggle).toArray(OptionInstance[]::new));
        addWidget(list);
        addRenderableWidget(Button.builder(Component.translatable("handson_vanilla.animations.title").append(CommonComponents.ELLIPSIS),
                button -> minecraft.setScreen(new MotionScreen(this))).bounds(width / 2 - 155, height - 27, 150, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(width / 2 + 5, height - 27, 150, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        basicListRender(graphics, list, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() {
        VanillaConfig.save();
    }

    /** A block's switch bears the block's own name, as the game has it in every language. */
    private static OptionInstance<Boolean> toggle(Switch option) {
        String name = switch (option) {
            case FURNACE_DOORS, MOUNTS, RECIPE_BOOK -> KEY + option.key;
            default -> Util.makeDescriptionId("block", new net.minecraft.resources.ResourceLocation(option.key));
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
