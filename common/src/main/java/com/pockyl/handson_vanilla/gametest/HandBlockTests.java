package com.pockyl.handson_vanilla.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import com.pockyl.handson_vanilla.client.BlockLists;
import com.pockyl.handson_vanilla.client.hands.HandBlocks;

import java.util.Map;
import java.util.Set;

/**
 * Which blocks get the hand animations besides vanilla's own ({@link HandBlocks}): vanilla's blocks are their kinds', a block
 * without the state an animation reads is never taken (a plain bookshelf in a {@code bookshelves} tag), a shelf that handles the
 * click its own way is left to the game, and each kind listens to its own tag and the shared ones.
 */
public final class HandBlockTests {
    private HandBlockTests() {
    }

    public static void handBlocksByClassTagAndState(GameTestHelper helper) {
        Map<HandBlocks, Block[]> vanilla = Map.of(
                HandBlocks.CHEST, new Block[] {Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.ENDER_CHEST},
                HandBlocks.BARREL, new Block[] {Blocks.BARREL},
                HandBlocks.CHISELED_BOOKSHELF, new Block[] {Blocks.CHISELED_BOOKSHELF},
                HandBlocks.COMPOSTER, new Block[] {Blocks.COMPOSTER},
                HandBlocks.JUKEBOX, new Block[] {Blocks.JUKEBOX},
                HandBlocks.BEEHIVE, new Block[] {Blocks.BEEHIVE, Blocks.BEE_NEST},
                HandBlocks.DOOR, new Block[] {Blocks.OAK_DOOR, Blocks.IRON_DOOR, Blocks.SPRUCE_TRAPDOOR, Blocks.BIRCH_FENCE_GATE});
        for (HandBlocks kind : HandBlocks.values()) {
            helper.assertTrue(vanilla.containsKey(kind), kind.id() + " is tried");
            for (Block block : vanilla.get(kind)) {
                helper.assertTrue(kind.is(block.defaultBlockState()), kind.id() + " takes " + block);
                for (HandBlocks other : HandBlocks.values()) {
                    helper.assertTrue(other == kind || !other.is(block.defaultBlockState()), other.id() + " leaves " + block);
                }
            }
            helper.assertTrue(kind.tags().get(0).equals(BlockLists.tag("handson_vanilla", "hands/" + kind.id())),
                    kind.id() + " listens to its own tag first");
            helper.assertTrue(!kind.is(Blocks.STONE.defaultBlockState()), kind.id() + " leaves stone");
        }
        helper.assertTrue(!HandBlocks.CHISELED_BOOKSHELF.is(Blocks.BOOKSHELF.defaultBlockState()),
                "a plain bookshelf has no slots to put books in");
        helper.assertTrue(!HandBlocks.handlesUse(ChiseledBookShelfBlock.class, ChiseledBookShelfBlock.class), "vanilla's shelf is vanilla's");
        helper.assertTrue(!HandBlocks.handlesUse(SameShelf.class, ChiseledBookShelfBlock.class), "a shelf of another wood works as vanilla's");
        helper.assertTrue(HandBlocks.handlesUse(OwnShelf.class, ChiseledBookShelfBlock.class), "a shelf with a click of its own goes by the server's answer");
        helper.assertTrue(HandBlocks.handlesUse(OwnShelfChild.class, ChiseledBookShelfBlock.class), "and the shelves made from it");
        helper.assertTrue(HandBlocks.handlesUse(OwnItemShelf.class, ChiseledBookShelfBlock.class), "a shelf with its own click of a book too");
        helper.assertTrue(HandBlocks.CHEST.tags().containsAll(Set.of(BlockLists.tag("c", "chests"), BlockLists.tag("c", "chests/wooden"))),
                "chests listen to the shared chests tags");
        helper.assertTrue(HandBlocks.BEEHIVE.tags().contains(BlockTags.BEEHIVES), "hives listen to vanilla's beehives tag");
        helper.assertTrue(HandBlocks.DOOR.tags().size() == 1, "doors listen to their own tag only");
        helper.succeed();
    }

    /** A shelf of another wood: never made, only its class is looked at. */
    private static class SameShelf extends ChiseledBookShelfBlock {
        SameShelf() {
            super(null);
        }
    }

    private static class OwnShelf extends ChiseledBookShelfBlock {
        OwnShelf() {
            super(null);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            return InteractionResult.PASS;
        }
    }

    private static class OwnShelfChild extends OwnShelf {
    }

    private static class OwnItemShelf extends ChiseledBookShelfBlock {
        OwnItemShelf() {
            super(null);
        }

        @Override
        protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                InteractionHand hand, BlockHitResult hit) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
    }
}
