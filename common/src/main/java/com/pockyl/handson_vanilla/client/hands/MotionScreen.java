package com.pockyl.handson_vanilla.client.hands;

import com.mojang.serialization.Codec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.OptionsList;
import net.minecraft.client.gui.screens.OptionsSubScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import com.pockyl.diegesis.api.client.motion.OtherAnimationMods;
import com.pockyl.handson_vanilla.client.hands.MotionConfig.Kind;
import com.pockyl.handson_vanilla.client.hands.MotionConfig.Option;

import java.util.Arrays;
import java.util.List;

/** The animations' options in game ({@link MotionConfig}), opened from the mod list. */
public final class MotionScreen extends OptionsSubScreen {
    private static final String KEY = "handson_vanilla.animations.";

    private OptionsList list;

    public MotionScreen(Screen parent) {
        super(parent, Minecraft.getInstance().options, Component.translatable(KEY + "title"));
    }

    @Override
    protected void init() {
        list = new OptionsList(minecraft, width, height, 32, height - 32, 25);
        list.addBig(toggle(MotionConfig.ALL));
        list.addSmall(toggle(MotionConfig.FIRST_PERSON), toggle(MotionConfig.THIRD_PERSON));
        list.addSmall(toggle(MotionConfig.OTHERS), toggle(MotionConfig.FREE_HAND));
        list.addSmall(slider(MotionConfig.CAMERA, 0.0, 1.0), slider(MotionConfig.SPEED, 0.5, 2.0));
        list.addBig(toggle(MotionConfig.GIVE_WAY));
        list.addSmall(Arrays.stream(Kind.values()).map(kind -> toggle(kind.option)).toArray(OptionInstance[]::new));
        addWidget(list);
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose()).bounds(width / 2 - 100, height - 27, 200, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        basicListRender(graphics, list, mouseX, mouseY, partialTick);
    }

    @Override
    public void removed() {
        MotionConfig.save();
    }

    private static Component hint(Option<?> option) {
        Component hint = Component.translatable(KEY + option.key + ".hint");
        if (option != MotionConfig.GIVE_WAY) {
            return hint;
        }
        // Which of those mods are here, so a player knows why a motion did not play.
        List<String> found = OtherAnimationMods.installed();
        return hint.copy().append("\n").append(found.isEmpty() ? Component.translatable(KEY + "give_way.none")
                : Component.translatable(KEY + "give_way.found", String.join(", ", found)));
    }

    private static OptionInstance<Boolean> toggle(Option<Boolean> option) {
        return OptionInstance.createBoolean(KEY + option.key, OptionInstance.cachedConstantTooltip(hint(option)), option.get(), option::set);
    }

    private static OptionInstance<Double> slider(Option<Double> option, double least, double most) {
        return new OptionInstance<>(KEY + option.key, OptionInstance.cachedConstantTooltip(hint(option)),
                (name, value) -> Component.translatable("options.percent_value", name, Math.round(value * 100.0)),
                OptionInstance.UnitDouble.INSTANCE.xmap(share -> least + Math.round(share * (most - least) * 20.0) / 20.0,
                        value -> (value - least) / (most - least)),
                Codec.doubleRange(least, most), option.get(), option::set);
    }
}
