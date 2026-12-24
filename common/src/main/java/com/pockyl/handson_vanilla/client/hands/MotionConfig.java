package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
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
            "blocks and animals without animations, divided by commas: one (minecraft:oak_door, minecraft:cow) or all of a mod's (quark)."));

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
        MACHINES("machines", "hoppers, dispensers and droppers are touched as you open them."),
        ITEM_FRAMES("item_frames", "things are hung in item frames and turned there."),
        ARMOR_STANDS("armor_stands", "armour is put on armour stands and taken off them."),
        PETTING("petting", "calm animals are petted on the head with an empty hand, your own dog, cat and parrot too:"
                + " sneak and click tells those to sit or stand. Off, a click does that as in vanilla.");

        final Option<Boolean> option;

        Kind(String key, String what) {
            option = toggle(key, true, what);
        }
    }

    /**
     * Per kind of {@link HandBlocks}, the player's list of other mods' blocks ({@code <kind>_blocks}); made at loading, so they
     * come after the switches, which a player looks for first.
     */
    private static java.util.Map<HandBlocks, Option<IdList>> blocks = java.util.Map.of();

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

    /** A player's list of block ids, written back as it is read. */
    record IdList(Set<String> ids) {
        @Override
        public String toString() {
            return String.join(", ", ids.stream().sorted().toList());
        }
    }

    private static java.util.Map<HandBlocks, Option<IdList>> blockLists() {
        java.util.Map<HandBlocks, Option<IdList>> lists = new java.util.EnumMap<>(HandBlocks.class);
        for (HandBlocks kind : HandBlocks.values()) {
            String key = kind.id() + "_blocks";
            String what = kind == HandBlocks.values()[0]
                    ? "other mods' chests that get the animation too, by id, divided by commas (mymod:oak_chest); an id with ! in"
                    + " front (!mymod:oak_chest) leaves that block to the game. Most are found by themselves: blocks made from"
                    + " vanilla's that work as vanilla's, those in the tag handson_vanilla:hands/chest (a datapack can fill it) or"
                    + " in the tags mods share (c:chests, c:chests/wooden...). The same for the other kinds below."
                    : "the same for " + switch (kind) {
                        case CHISELED_BOOKSHELF -> "chiseled bookshelves";
                        case JUKEBOX -> "jukeboxes";
                        case DOOR -> "doors, trapdoors and fence gates";
                        default -> kind.id() + "s";
                    } + ".";
            lists.put(kind, add(new Option<>(key, new IdList(Set.of()), value -> new IdList(
                    com.pockyl.handson_vanilla.client.BlockLists.parse(key, value)), what)));
        }
        return java.util.Map.copyOf(lists);
    }

    /** The player's list of blocks for {@code kind}: ids to add and {@code !}ids to leave to the game. */
    static Set<String> blocks(HandBlocks kind) {
        Option<IdList> list = blocks.get(kind);
        return list == null ? Set.of() : list.get().ids();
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
        // The switches of the kinds are options too, and the lists after them.
        Kind.values();
        if (blocks.isEmpty()) {
            blocks = blockLists();
        }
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
    public static boolean isOn(Kind kind) {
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
        return !isSkipped(BuiltInRegistries.BLOCK.getKey(state.getBlock()));
    }

    /** Whether the player's own hands do {@code kind} at an entity. */
    public static boolean allows(Kind kind, Entity entity) {
        return isOn(kind) && (skipped.isEmpty() || !isSkipped(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())));
    }

    /** Whether the player's own arm does them, in first person. */
    public static boolean ownHand() {
        return FIRST_PERSON.get();
    }

    /** Whether the player's own character does them, seen from outside. */
    public static boolean ownBody() {
        return THIRD_PERSON.get();
    }

    public static boolean givesWay() {
        return GIVE_WAY.get();
    }

    public static float speed() {
        return SPEED.get().floatValue();
    }

    private static boolean isSkipped(ResourceLocation id) {
        return skipped.contains(id.toString()) || skipped.contains(id.getNamespace());
    }
}
