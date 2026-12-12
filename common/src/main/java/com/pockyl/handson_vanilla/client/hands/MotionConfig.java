package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

import com.pockyl.diegesis.api.client.motion.OtherAnimationMods;
import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.io.IOException;
import java.io.StringReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

/**
 * The player's say in the hand animations out in the world, in {@code config/handson_vanilla-animations.properties}: read at
 * startup, changed in game by {@link MotionScreen}.
 */
public final class MotionConfig {
    private static final String FILE = HandsOnVanilla.MOD_ID + "-animations.properties";
    private static final String[] HEADER = {
            "Hands-On Vanilla, the hand animations out in the world. In game: the mod's config button in the mod list (on Fabric with",
            "Mod Menu). Restart the game after a change made here."};
    private static final List<Option<?>> OPTIONS = new ArrayList<>();

    static final Option<Boolean> ALL = toggle("animations", true, "all of the animations below. Off, every block works as in vanilla.");
    static final Option<Boolean> FIRST_PERSON = toggle("first_person", true, "your own arm does them, as you see it.");
    static final Option<Boolean> THIRD_PERSON = toggle("third_person", true, "your character does them, as seen in third person.");
    static final Option<Boolean> OTHERS = toggle("other_players", true, "the players around you do them.");
    static final Option<Boolean> FREE_HAND = toggle("free_hand", true,
            "what needs no item (a door, a button, picking berries) is done by the other hand when the one you click with holds something.");
    static final Option<Boolean> GIVE_WAY = toggle("give_way", true,
            "other mods that animate the character come first (emotes, combat, parkour, custom player models, Touch'n Motion,"
                    + " Punchy!'s hands, Real Camera's view): while one does, ours do not. Off, ours play over theirs.");
    static final Option<String> GIVE_WAY_TO = add(new Option<>("give_way_to", "", value -> value.trim().toLowerCase(Locale.ROOT),
            "more mods to give way to, by mod id, divided by commas: while one is installed, characters do none (your own hand still does)."));
    static final Option<Double> CAMERA = number("camera", 1.0, 0.0, 1.0, "how much the camera moves with your hand, 0 (not at all) to 1.");
    static final Option<Double> SPEED = number("speed", 1.0, 0.5, 2.0, "how fast they go, 0.5 to 2.");
    static final Option<String> SKIP = add(new Option<>("skip", "", value -> value.trim().toLowerCase(Locale.ROOT),
            "blocks without animations, divided by commas: a block (minecraft:oak_door) or all of a mod's (quark)."));

    /** What is done by hand, each with a switch of its own. */
    public enum Kind {
        CHISELED_BOOKSHELF("chiseled_bookshelf", "books go into the chiseled bookshelf and out of it."),
        DOORS("doors", "doors, trapdoors and fence gates are pushed."),
        SWITCHES("switches", "levers are thrown, buttons pressed and bells rung."),
        HARVEST("harvest", "berries are picked, and crops too with a mod that harvests them by a right click."),
        FLOWER_POTS("flower_pots", "flowers go into pots and out of them."),
        COMPOSTER("composter", "things go into the composter, and the bone meal out of it."),
        LIGHTING("lighting", "candles and campfires are lit, and candles put out."),
        CAMPFIRE("campfire", "food is laid on campfires, and they are put out with a shovel."),
        CAKE("cake", "slices of cake are taken and eaten."),
        JUKEBOX("jukebox", "discs go into the jukebox."),
        REDSTONE("redstone", "repeaters, comparators, redstone dust, daylight detectors and note blocks are set."),
        CAULDRON("cauldron", "buckets and bottles are emptied into cauldrons and filled from them, things are washed there."),
        LECTERN("lectern", "books are laid on lecterns."),
        CHARGING("charging", "eyes of ender go into end portal frames, glowstone into respawn anchors."),
        BEEHIVES("beehives", "honeycomb is sheared off beehives and honey goes into bottles."),
        PUMPKINS("pumpkins", "pumpkins are carved."),
        BONE_MEAL("bone_meal", "bone meal is strewn on plants."),
        CHESTS("chests", "chests, barrels and shulker boxes are opened and shut by hand."),
        MACHINES("machines", "hoppers, dispensers and droppers are touched as you open them.");

        final Option<Boolean> option;

        Kind(String key, String what) {
            option = toggle(key, true, what);
        }
    }

    private static Path path;
    private static Set<String> skipped = Set.of();

    private MotionConfig() {
    }

    /** One line of the file. */
    static final class Option<T> {
        final String key;
        private final String what;
        private final T usual;
        private final Function<String, T> read;
        private T value;

        private Option(String key, T usual, Function<String, T> read, String what) {
            this.key = key;
            this.what = what;
            this.usual = usual;
            this.read = read;
            value = usual;
        }

        T get() {
            return value;
        }

        void set(T to) {
            value = to;
        }

        private void read(Properties values) {
            String text = values.getProperty(key);
            if (text != null) {
                try {
                    value = read.apply(text.trim());
                } catch (IllegalArgumentException exception) {
                    HandsOnVanilla.LOGGER.warn("{} in {} makes no sense, using {}", key, path, usual);
                    value = usual;
                }
            }
        }
    }

    private static <T> Option<T> add(Option<T> option) {
        OPTIONS.add(option);
        return option;
    }

    private static Option<Boolean> toggle(String key, boolean usual, String what) {
        return add(new Option<>(key, usual, Boolean::parseBoolean, what));
    }

    private static Option<Double> number(String key, double usual, double least, double most, String what) {
        return add(new Option<>(key, usual, text -> {
            double value = Double.parseDouble(text);
            if (Double.isNaN(value)) {
                throw new IllegalArgumentException(text);
            }
            return Mth.clamp(value, least, most);
        }, what));
    }

    public static void load(Path dir) {
        // The switches of the kinds are options too.
        Kind.values();
        path = dir.resolve(FILE);
        if (Files.exists(path)) {
            Properties values = new Properties();
            try {
                values.load(new StringReader(Files.readString(path, StandardCharsets.UTF_8)));
            } catch (IOException | IllegalArgumentException exception) {
                HandsOnVanilla.LOGGER.warn("Could not read {}, using the defaults", path, exception);
                return;
            }
            OPTIONS.forEach(option -> option.read(values));
        }
        Set<String> names = new LinkedHashSet<>();
        for (String name : SKIP.get().split("[,\\s]+")) {
            if (!name.isEmpty()) {
                names.add(name);
            }
        }
        skipped = names;
        OtherAnimationMods.giveWayTo(HandsOnVanilla.MOD_ID, Arrays.asList(GIVE_WAY_TO.get().split("[,\\s]+")));
        save();
    }

    /** Written with every key, so a player sees what there is to change. */
    static void save() {
        if (path == null) {
            return;
        }
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (String line : HEADER) {
                writer.write("# " + line + "\n");
            }
            for (Option<?> option : OPTIONS) {
                writer.write("# " + option.key + ": " + option.what + "\n");
            }
            for (Option<?> option : OPTIONS) {
                writer.write(option.key + "=" + option.get() + "\n");
            }
        } catch (IOException exception) {
            HandsOnVanilla.LOGGER.warn("Could not write {}", path, exception);
        }
    }

    /** Whether {@code kind} is done at all. */
    static boolean isOn(Kind kind) {
        return ALL.get() && kind.option.get();
    }

    /** Whether {@code player}'s hands do {@code kind} at a block. */
    static boolean allows(Kind kind, net.minecraft.client.player.AbstractClientPlayer player, BlockState state) {
        if (!isOn(kind) || player != Minecraft.getInstance().player && !OTHERS.get()) {
            return false;
        }
        if (skipped.isEmpty()) {
            return true;
        }
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return !skipped.contains(id.toString()) && !skipped.contains(id.getNamespace());
    }
}
