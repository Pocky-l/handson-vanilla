package com.pockyl.handson_vanilla.client;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Icy's Better Horses at the mount station, read through its own methods when it is installed (no build dependency). It turns
 * the game's horses into breeds of its own (kinds under its namespace, all of them the game's {@code Horse}), and adds to the
 * animal's inventory menu five gear places and a banner's, which the station shows as other mods' places, and a storage grid of
 * its own, which stays with the game's screen as the chest does. What its screen writes about the horse (speed, jump, bond)
 * becomes the head's tooltip at the station, in its own words, shown when its screen shows it: with its upgraded saddle on.
 * Its saddle, armour and the rest are models of their own, handed over with the horse's render state: they move with the
 * station's gestures as the game's layers do (Diegesis poses them). A saddle or armour carried to one of its horses is not
 * shown on it here: its layers read the render state, not the horse, and the station's see-through items are the game's
 * layers'. Its fading of a ridden horse is off for the horse at the station ({@link #atStation}).
 */
public final class IcyHorses {
    /** The namespace its breeds are registered under. */
    static final String NAMESPACE = "icys-better-horses";
    /** Its bond star's colours on the screen: gold from 100, silver from 40, bronze below. */
    private static final int BOND_GOLD = 0xFFD75A;
    private static final int BOND_SILVER = 0xC9D6EE;
    private static final int BOND_BRONZE = 0xE08A45;

    private static final Class<?> LAYOUT;
    private static final MethodHandle CHEST_START;
    private static final MethodHandle HAS_STORAGE;
    private static final MethodHandle UPGRADED;
    private static final MethodHandle DATA_OF;
    private static final MethodHandle BOND;
    private static final MethodHandle JUMP_BLOCKS;
    /** The animal the mount station is open at, or null. */
    private static Entity worked;

    static {
        Class<?> layout = null;
        MethodHandle chestStart = null;
        MethodHandle hasStorage = null;
        MethodHandle upgraded = null;
        MethodHandle dataOf = null;
        MethodHandle bond = null;
        MethodHandle jumpBlocks = null;
        try {
            ClassLoader loader = IcyHorses.class.getClassLoader();
            layout = Class.forName("icy.betterhorses.net.HorseInventoryLayoutAccess", false, loader);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            chestStart = lookup.findVirtual(layout, "bh_getChestStartIndex", MethodType.methodType(int.class));
            hasStorage = lookup.findVirtual(layout, "bh_hasChestStorageLayout", MethodType.methodType(boolean.class));
            upgraded = lookup.findVirtual(layout, "bh_hasUpgradedSaddleLayout", MethodType.methodType(boolean.class));
            Class<?> data = Class.forName("icy.betterhorses.net.IHorseData", false, loader);
            dataOf = lookup.findStatic(data, "of", MethodType.methodType(data, AbstractHorse.class));
            bond = lookup.findVirtual(data, "bh_getBond", MethodType.methodType(int.class));
            Class<?> jump = Class.forName("icy.betterhorses.net.BhJumpHeight", false, loader);
            jumpBlocks = lookup.findStatic(jump, "blocks", MethodType.methodType(double.class, double.class));
        } catch (ClassNotFoundException absent) {
            layout = null;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError changed) {
            // Installed, but its methods changed: its menus are then judged as any other mod's (the game's screen opens).
            HandsOnVanilla.LOGGER.warn("Icy's Better Horses is installed but not as the mount station knows it: its horses open "
                    + "the game's screen", changed);
            layout = null;
        }
        LAYOUT = layout;
        CHEST_START = chestStart;
        HAS_STORAGE = hasStorage;
        UPGRADED = upgraded;
        DATA_OF = dataOf;
        BOND = bond;
        JUMP_BLOCKS = jumpBlocks;
    }

    private IcyHorses() {
    }

    /** Whether Icy's Better Horses is installed and known to the station. */
    public static boolean present() {
        return LAYOUT != null;
    }

    /** Whether {@code kind} is one of its breeds (any of its kinds: the station's own check keeps only grown horses). */
    public static boolean isBreed(EntityType<?> kind) {
        return present() && NAMESPACE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(kind).getNamespace());
    }

    /** Its upgraded saddle, which goes where a saddle does. */
    static boolean isUpgradedSaddle(ItemStack stack) {
        net.minecraft.resources.Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return present() && NAMESPACE.equals(key.getNamespace()) && "upgraded_saddle".equals(key.getPath());
    }

    /** The mount station is open at {@code animal} now (null: closed). */
    static void working(Entity animal) {
        worked = animal;
    }

    /** Whether the mount station is open at {@code horse}: its fading of a ridden horse stays off for it. */
    public static boolean atStation(Entity horse) {
        return horse != null && horse == worked;
    }

    /** Whether {@code kind} is one of the game's own kinds, whose model the station's previews know. */
    static boolean isVanilla(EntityType<?> kind) {
        return "minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(kind).getNamespace());
    }

    /** The menu slots of its storage grid in {@code menu}, empty for a menu it did not change. */
    public static Set<Integer> storageSlots(AbstractContainerMenu menu) {
        if (!changed(menu)) {
            return Set.of();
        }
        try {
            int start = (int) CHEST_START.invoke(menu);
            if (start < 0 || start >= menu.slots.size()) {
                return Set.of();
            }
            Container grid = menu.slots.get(start).container;
            java.util.HashSet<Integer> found = new java.util.HashSet<>();
            for (int i = start; i < menu.slots.size() && menu.slots.get(i).container == grid; i++) {
                found.add(i);
            }
            return found;
        } catch (Throwable e) {
            return Set.of();
        }
    }

    /** Whether its storage grid is in use (its upgraded saddle and a chest in its gear): the chest on the flank opens it. */
    public static boolean hasStorage(AbstractContainerMenu menu) {
        return changed(menu) && call(HAS_STORAGE, menu);
    }

    /**
     * What its screen writes about the horse, as tooltip lines: the horse's name, speed, jump and bond in its own words and
     * colours; empty where its screen writes nothing (no upgraded saddle on).
     */
    public static List<Component> info(AbstractContainerMenu menu, AbstractHorse horse) {
        List<Component> lines = new ArrayList<>();
        if (!changed(menu) || !call(UPGRADED, menu)) {
            return lines;
        }
        lines.add(horse.getDisplayName());
        double speed = horse.getAttributeValue(Attributes.MOVEMENT_SPEED) * 43.2;
        lines.add(Component.translatable("screen.icys-better-horses.inventory.speed", String.format(Locale.ROOT, "%.1f", speed))
                .withStyle(ChatFormatting.GRAY));
        try {
            double jump = (double) JUMP_BLOCKS.invoke(horse.getAttributeValue(Attributes.JUMP_STRENGTH));
            lines.add(Component.translatable("screen.icys-better-horses.inventory.jump", String.format(Locale.ROOT, "%.1f", jump))
                    .withStyle(ChatFormatting.GRAY));
            int bond = (int) BOND.invoke(DATA_OF.invoke(horse));
            int colour = bond >= 100 ? BOND_GOLD : bond >= 40 ? BOND_SILVER : BOND_BRONZE;
            MutableComponent line = Component.translatable("screen.icys-better-horses.manage.bond", bond);
            lines.add(line.withStyle(style -> style.withColor(colour)));
        } catch (Throwable e) {
            // Its jump or bond could not be read: speed alone, as the game knows it.
        }
        return lines;
    }

    private static boolean changed(AbstractContainerMenu menu) {
        return LAYOUT != null && LAYOUT.isInstance(menu);
    }

    private static boolean call(MethodHandle handle, AbstractContainerMenu menu) {
        try {
            return (boolean) handle.invoke(menu);
        } catch (Throwable e) {
            return false;
        }
    }
}
