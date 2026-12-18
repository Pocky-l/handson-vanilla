package com.pockyl.handson_vanilla.gametest;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Blocks;

import com.pockyl.handson_vanilla.client.BlockLists;
import com.pockyl.handson_vanilla.client.StationBlocks;

import java.util.Set;

/**
 * Which blocks the stations take besides vanilla's own ({@link StationBlocks}): every vanilla station block is its own station by
 * its class, the smithing and fletching tables are no crafting tables though the game's code makes them so, a smoker or a blast
 * furnace in a mod's {@code furnaces} tag stays with its own station, a block of no station's class is left to the tags; each
 * station listens to its own tag and the shared ones; the player's list reads ids and {@code !}ids and leaves out the rest.
 */
public final class StationBlockTests {
    private StationBlockTests() {
    }

    public static void stationBlocksByClassTagAndList(GameTestHelper helper) {
        for (StationBlocks station : StationBlocks.values()) {
            helper.assertTrue(StationBlocks.byClass(station.vanilla()) == station, station.id() + "'s vanilla block is its own by class");
            helper.assertTrue(station.belongs(station.vanilla().defaultBlockState()), station.id() + " takes its vanilla block");
            helper.assertTrue(station.tags().get(0).equals(tag("handson_vanilla", "stations/" + station.id())),
                    station.id() + " listens to its own tag first");
        }
        helper.assertTrue(StationBlocks.byClass(Blocks.SMITHING_TABLE) == StationBlocks.SMITHING_TABLE, "the smithing table is no crafting table");
        helper.assertTrue(StationBlocks.byClass(Blocks.FLETCHING_TABLE) == null, "the fletching table is no station");
        helper.assertTrue(StationBlocks.byClass(Blocks.CHIPPED_ANVIL) == StationBlocks.ANVIL, "a chipped anvil is an anvil");
        helper.assertTrue(!StationBlocks.FURNACE.belongs(Blocks.SMOKER.defaultBlockState()), "a smoker in a furnaces tag stays a smoker");
        helper.assertTrue(!StationBlocks.CRAFTING_TABLE.belongs(Blocks.SMITHING_TABLE.defaultBlockState()),
                "a smithing table in a crafting tables tag stays a smithing table");
        helper.assertTrue(StationBlocks.CRAFTING_TABLE.belongs(Blocks.STONE.defaultBlockState()), "a block of no station's class goes by the tags");
        helper.assertTrue(StationBlocks.CRAFTING_TABLE.tags().containsAll(Set.of(tag("c", "crafting_tables"), tag("c", "workbench"),
                tag("c", "player_workstations/crafting_tables"))), "the crafting table listens to the shared tags mods use");
        helper.assertTrue(StationBlocks.FURNACE.tags().containsAll(Set.of(tag("c", "furnaces"), tag("c", "player_workstations/furnaces"))),
                "the furnace listens to the shared furnaces tags");
        helper.assertTrue(BlockLists.parse("furnace_blocks", "quark:deepslate_furnace, !Lolmfv:Stone_Furnace  bad, also bad")
                .equals(Set.of("quark:deepslate_furnace", "!lolmfv:stone_furnace")), "the list keeps ids and !ids, lower case");
        helper.succeed();
    }

    private static TagKey<net.minecraft.world.level.block.Block> tag(String namespace, String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }
}
