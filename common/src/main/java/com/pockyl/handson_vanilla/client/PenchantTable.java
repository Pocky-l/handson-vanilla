package com.pockyl.handson_vanilla.client;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Penchant's table rework (a module each world turns on or off by datapack, its flag {@code penchant:reworked_table_menu} in
 * the tag {@code penchant:enabled} of its flag registry, synced to the client) gives the enchanting table a menu and screen of
 * its own: a list of enchantments to choose from, each with its cost and the books it needs, and disenchanting. The station has
 * no way to show those yet, so it stays closed while the module is on and Penchant's screen opens at once, as without this mod.
 * With the module off the table keeps the vanilla menu, Penchant's levelling changing only its offers, and the station opens.
 * Reached by name and reflection, with no compile dependency.
 */
final class PenchantTable {
    private static final String FLAG = "archives.tater.penchant.registry.PenchantFlag";

    /** The flag object and its {@code isEnabled()}; null without Penchant or when this Penchant keeps them elsewhere. */
    private static Object flag;
    private static Method enabled;
    private static boolean looked;

    private PenchantTable() {
    }

    /** Whether Penchant's own menu answers a use of the enchanting table in this world. */
    static boolean reworksTable() {
        if (!looked) {
            looked = true;
            look();
        }
        if (enabled == null) {
            return false;
        }
        try {
            return (boolean) enabled.invoke(flag);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            HandsOnVanilla.LOGGER.warn("Penchant's table rework flag could not be read: the enchanting station opens as usual", failed);
            enabled = null;
            return false;
        }
    }

    private static void look() {
        Class<?> type;
        try {
            type = Class.forName(FLAG, false, PenchantTable.class.getClassLoader());
        } catch (ClassNotFoundException | LinkageError absent) {
            // No Penchant.
            return;
        }
        try {
            Field field = type.getField("REWORKED_TABLE_MENU");
            flag = field.get(null);
            enabled = type.getMethod("isEnabled");
        } catch (ReflectiveOperationException | RuntimeException changed) {
            HandsOnVanilla.LOGGER.warn("This Penchant keeps its table rework flag elsewhere: the enchanting station opens as usual", changed);
            enabled = null;
        }
    }
}
