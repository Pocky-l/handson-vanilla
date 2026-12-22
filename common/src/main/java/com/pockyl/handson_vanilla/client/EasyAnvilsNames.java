package com.pockyl.handson_vanilla.client;

import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AnvilMenu;

/**
 * Easy Anvils' names with formatting codes: its anvil menu takes the section sign vanilla's filters out of a name, and turns the codes
 * into colours and styles. By reflection: there is no compile dependency on it.
 */
final class EasyAnvilsNames {
    /** What a formatting code starts with. */
    static final char CODE = '\u00a7';
    private static final String PACKAGE = "fuzs.easyanvils.";

    private EasyAnvilsNames() {
    }

    /** Whether {@code menu} is Easy Anvils' and its config lets names have formatting codes. */
    static boolean formats(AnvilMenu menu) {
        if (!menu.getClass().getName().startsWith(PACKAGE)) {
            return false;
        }
        try {
            ClassLoader loader = menu.getClass().getClassLoader();
            Class<?> type = Class.forName(PACKAGE + "config.ServerConfig", true, loader);
            var holder = Class.forName(PACKAGE + "EasyAnvils", true, loader).getField("CONFIG");
            Object config = holder.getType().getMethod("get", Class.class).invoke(holder.get(null), type);
            try {
                // Its builds for 1.21 keep the option in a group of its own.
                config = type.getField("miscellaneous").get(config);
            } catch (NoSuchFieldException ignored) {
                // Its builds for 1.20.1 keep it at the top.
            }
            return config.getClass().getField("renamingSupportsFormatting").getBoolean(config);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            // Another Easy Anvils: its menu takes the codes, and without knowing its option they are let through (its default).
            return true;
        }
    }

    /** {@code name} as it is written with formatting codes; without them when Easy Anvils cannot tell. */
    static String written(AnvilMenu menu, Component name) {
        try {
            return (String) Class.forName(PACKAGE + "util.ComponentDecomposer", true, menu.getClass().getClassLoader())
                    .getMethod("toFormattedString", Component.class).invoke(null, name);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return name.getString();
        }
    }
}
