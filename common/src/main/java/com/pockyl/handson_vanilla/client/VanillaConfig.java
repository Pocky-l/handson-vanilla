package com.pockyl.handson_vanilla.client;

import net.minecraft.util.Mth;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.io.IOException;
import java.io.StringReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.Set;

/**
 * The player's switches in {@code config/handson_vanilla.properties} (the same file on every loader): read at startup, changed
 * in game by {@link StationScreen}. Turned off, a block opens its vanilla screen as before.
 */
public final class VanillaConfig {
    private static final String FILE = HandsOnVanilla.MOD_ID + ".properties";
    private static final String HEADER = String.join("\n",
            "Hands-On Vanilla. In game: the mod's config button in the mod list (on Fabric with Mod Menu). Restart the game after a",
            "change made here.",
            "crafting_table: the crafting table is worked at with your hands. Off, it opens its vanilla screen.",
            "furnace: the furnace is worked at with your hands. Off, it opens its vanilla screen.",
            "smoker: the smoker is worked at with your hands. Off, it opens its vanilla screen.",
            "blast_furnace: the blast furnace is worked at with your hands. Off, it opens its vanilla screen.",
            "furnace_doors: the furnace's grille doors, the smoker's door and the blast furnace's hatch. Off, their mouths stay",
            "  open, in the world and at the station, and nothing swings (for resource packs that draw their own fronts).",
            "stonecutter: the stonecutter is worked at with your hands. Off, it opens its vanilla screen.",
            "smithing_table: the smithing table is worked at with your hands. Off, it opens its vanilla screen.",
            "grindstone: the grindstone is worked at with your hands. Off, it opens its vanilla screen.",
            "brewing_stand: the brewing stand is worked at with your hands. Off, it opens its vanilla screen.",
            "anvil: the anvil is worked at with your hands. Off, it opens its vanilla screen.",
            "enchanting_table: the enchanting table is worked at with your hands. Off, it opens its vanilla screen.",
            "lectern: a book on a lectern is read on the lectern. Off, it opens its vanilla screen.",
            "loom: the loom is worked at with your hands. Off, it opens its vanilla screen.",
            "cartography_table: the cartography table is worked at with your hands. Off, it opens its vanilla screen.",
            "mounts: a horse's, donkey's, mule's, llama's or camel's saddle, armour and carpet are put on by hand (the chest",
            "  keeps its vanilla screen). Off, their vanilla screen opens.",
            "recipe_book: the recipe book beside the crafting table. Off, there is none.",
            "book_recipes: which recipes the book shows. unlocked: those the player has unlocked, as the vanilla book. all: every",
            "  recipe. auto: all when Not Enough Recipe Book is installed (it empties the vanilla book), else unlocked.",
            "sound_volume: the stations' own sounds, from 0 (silent) to 1.",
            "<station>_blocks (crafting_table_blocks, furnace_blocks, ...): other mods' blocks to work at that station, by id,",
            "  separated by commas (mymod:oak_workbench, mymod:stone_oven). Most are found by themselves: blocks made from",
            "  vanilla's, and those in the station's tag (handson_vanilla:stations/<station>, which a datapack can fill) or in the",
            "  tags mods share (c:crafting_tables, forge:furnaces...). An id with ! in front (!mymod:oak_workbench) keeps that",
            "  block's own screen.");

    /** What is on or off, in the file's order. */
    public enum Switch {
        CRAFTING_TABLE("crafting_table"), FURNACE("furnace"), SMOKER("smoker"), BLAST_FURNACE("blast_furnace"),
        FURNACE_DOORS("furnace_doors"), STONECUTTER("stonecutter"), SMITHING_TABLE("smithing_table"), GRINDSTONE("grindstone"),
        BREWING_STAND("brewing_stand"), ANVIL("anvil"), ENCHANTING_TABLE("enchanting_table"), LECTERN("lectern"), LOOM("loom"),
        CARTOGRAPHY_TABLE("cartography_table"), MOUNTS("mounts"), RECIPE_BOOK("recipe_book");

        final String key;
        private volatile boolean on = true;
        private boolean atStart = true;

        Switch(String key) {
            this.key = key;
        }

        /** As the player has it now. */
        public boolean isOn() {
            return on;
        }

        public void set(boolean to) {
            on = to;
        }

        /** As it was when the game started: what the block models were made for. */
        boolean wasOn() {
            return atStart;
        }
    }

    private static String bookRecipes = "auto";
    /** Whether a mod that empties the vanilla book is installed; looked up once. */
    private static Boolean bookEmptier;
    private static Path configDir = Path.of("config");
    private static boolean readable;
    private static float soundVolume = 1.0F;
    /** Per station, the player's {@code <station>_blocks}: ids to add and {@code !}ids to leave out. */
    private static java.util.Map<String, Set<String>> stationBlocks = java.util.Map.of();

    private VanillaConfig() {
    }

    public static void load(Path dir) {
        configDir = dir;
        Path path = dir.resolve(FILE);
        Properties values = new Properties();
        boolean unread = false;
        if (Files.exists(path)) {
            try {
                values.load(new StringReader(new String(Files.readAllBytes(path), StandardCharsets.UTF_8)));
            } catch (IOException | IllegalArgumentException exception) {
                HandsOnVanilla.LOGGER.warn("Could not read {}, using the defaults", path, exception);
                unread = true;
            }
        }
        for (Switch option : Switch.values()) {
            option.on = Boolean.parseBoolean(values.getProperty(option.key, "true").trim());
            option.atStart = option.on;
        }
        String recipes = values.getProperty("book_recipes", bookRecipes).trim().toLowerCase(java.util.Locale.ROOT);
        if (recipes.equals("auto") || recipes.equals("unlocked") || recipes.equals("all")) {
            bookRecipes = recipes;
        } else {
            HandsOnVanilla.LOGGER.warn("book_recipes in {} is none of auto, unlocked, all: using auto", path);
            bookRecipes = "auto";
        }
        try {
            soundVolume = Mth.clamp(Float.parseFloat(values.getProperty("sound_volume", Float.toString(soundVolume)).trim()), 0.0F, 1.0F);
        } catch (NumberFormatException exception) {
            HandsOnVanilla.LOGGER.warn("sound_volume in {} is no number, using 1", path);
            soundVolume = 1.0F;
        }
        java.util.Map<String, Set<String>> lists = new java.util.HashMap<>();
        for (StationBlocks station : StationBlocks.values()) {
            lists.put(station.id(), BlockLists.parse(station.id() + "_blocks", values.getProperty(station.id() + "_blocks", "")));
        }
        stationBlocks = java.util.Map.copyOf(lists);
        readable = !unread;
        save();
    }

    /** Written with every key, so a player sees what there is to change; a file that could not be read is left as it is. */
    public static void save() {
        if (!readable) {
            return;
        }
        Path path = configDir.resolve(FILE);
        try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
            for (String line : HEADER.split("\n")) {
                writer.write("# " + line + "\n");
            }
            for (Switch option : Switch.values()) {
                writer.write(option.key + "=" + option.on + "\n");
            }
            writer.write("book_recipes=" + bookRecipes + "\n");
            writer.write("sound_volume=" + soundVolume + "\n");
            for (StationBlocks station : StationBlocks.values()) {
                writer.write(station.id() + "_blocks=" + String.join(", ", stationBlocks.get(station.id()).stream().sorted().toList())
                        + "\n");
            }
        } catch (IOException exception) {
            HandsOnVanilla.LOGGER.warn("Could not write {}", path, exception);
        }
    }

    /**
     * What the player's list for {@code station} says of a block: true, added; false, left to its own screen ({@code !}); null,
     * not named.
     */
    static Boolean stationBlock(String station, net.minecraft.resources.ResourceLocation block) {
        return BlockLists.said(stationBlocks.get(station), block);
    }

    public static boolean craftingTable() {
        return Switch.CRAFTING_TABLE.isOn();
    }

    /**
     * Whether the furnace is this mod's, its open model in the world with it; so for the smoker and the blast furnace. As the game
     * started: the models are made then. Whether it opens as a station now is {@link FurnaceKind#opens}.
     */
    public static boolean furnace() {
        return Switch.FURNACE.wasOn();
    }

    /** Whether the furnace, smoker and blast furnace have their doors, in the world model and at the station. */
    public static boolean furnaceDoors() {
        return Switch.FURNACE_DOORS.wasOn();
    }

    public static boolean smoker() {
        return Switch.SMOKER.wasOn();
    }

    public static boolean blastFurnace() {
        return Switch.BLAST_FURNACE.wasOn();
    }

    public static boolean stonecutter() {
        return Switch.STONECUTTER.isOn();
    }

    public static boolean smithingTable() {
        return Switch.SMITHING_TABLE.isOn();
    }

    public static boolean grindstone() {
        return Switch.GRINDSTONE.isOn();
    }

    public static boolean brewingStand() {
        return Switch.BREWING_STAND.isOn();
    }

    public static boolean anvil() {
        return Switch.ANVIL.isOn();
    }

    public static boolean enchantingTable() {
        return Switch.ENCHANTING_TABLE.isOn();
    }

    public static boolean lectern() {
        return Switch.LECTERN.isOn();
    }

    public static boolean loom() {
        return Switch.LOOM.isOn();
    }

    public static boolean cartographyTable() {
        return Switch.CARTOGRAPHY_TABLE.isOn();
    }

    public static boolean mounts() {
        return Switch.MOUNTS.isOn();
    }

    public static boolean recipeBook() {
        return Switch.RECIPE_BOOK.isOn();
    }

    /**
     * Whether the book shows every recipe, not only those the player has unlocked: asked for, or {@code auto} with a mod that empties
     * the vanilla book (Not Enough Recipe Book, whose package moved between its versions) or a server that sent no recipe book
     * ({@link RecipeBookSent}).
     */
    public static boolean allRecipesInBook() {
        if (bookRecipes.equals("all")) {
            return true;
        }
        if (bookRecipes.equals("unlocked")) {
            return false;
        }
        if (RecipeBookSent.keptBack()) {
            return true;
        }
        if (bookEmptier == null) {
            bookEmptier = present("it.hurts.shatterbyte.nerb.common.NERB") || present("it.hurts.octostudios.nerb.common.NERB");
        }
        return bookEmptier;
    }

    private static boolean present(String className) {
        try {
            Class.forName(className, false, VanillaConfig.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError exception) {
            return false;
        }
    }

    /** The game's config folder, for files the client writes itself (the book's tabs). */
    static Path configDir() {
        return configDir;
    }

    public static float soundVolume() {
        return soundVolume;
    }
}
