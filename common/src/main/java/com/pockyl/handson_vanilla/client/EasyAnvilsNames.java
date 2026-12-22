package com.pockyl.handson_vanilla.client;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.AnvilMenu;

/**
 * Easy Anvils' names with formatting codes: its anvil menu takes the section sign vanilla's filters out of a name, and turns the codes
 * into colours and styles. By reflection: there is no compile dependency on it.
 */
final class EasyAnvilsNames {
    /** What a formatting code starts with. */
    static final char CODE = '\u00a7';
    private static final String PACKAGE = "fuzs.easyanvils.";
    /** Its classes of both loaders, the config among them; the menu itself is in its loader's package. */
    private static final String COMMON = PACKAGE + "common.";
    /** Puzzles Lib's, which Easy Anvils is built on. */
    private static final String COMPONENTS = "fuzs.puzzleslib.common.api.util.v1.ComponentHelper";

    private EasyAnvilsNames() {
    }

    /** Whether {@code menu} is Easy Anvils' and its config lets names have formatting codes. */
    static boolean formats(AnvilMenu menu) {
        if (!menu.getClass().getName().startsWith(PACKAGE)) {
            return false;
        }
        try {
            ClassLoader loader = menu.getClass().getClassLoader();
            Class<?> type = Class.forName(COMMON + "config.ServerConfig", true, loader);
            var holder = Class.forName(COMMON + "EasyAnvils", true, loader).getField("CONFIG");
            Object config = holder.getType().getMethod("get", Class.class).invoke(holder.get(null), type);
            config = type.getField("miscellaneous").get(config);
            return config.getClass().getField("renamingSupportsFormatting").getBoolean(config);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // Another Easy Anvils: its menu takes the codes, and without knowing its option they are let through (its default).
            return true;
        }
    }

    /** {@code name} as Easy Anvils' own screen writes it into the field, with formatting codes; without them when that cannot be told. */
    static String written(AnvilMenu menu, Component name) {
        try {
            return (String) Class.forName(COMPONENTS, true, menu.getClass().getClassLoader())
                    .getMethod("getAsString", FormattedText.class).invoke(null, name);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return name.getString();
        }
    }
}
