package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import com.pockyl.diegesis.api.client.motion.HandMotion;
import com.pockyl.diegesis.api.client.motion.WorldHooks;

/**
 * A book put into a chiseled bookshelf, or taken out, goes by hand: the arm reaches for the slot and the book slides in. The
 * game's own use is untouched, so it works on any server: the own hand sets off at the click, another player's when their book
 * shows up in the shelf. Other mods' shelves too ({@link HandBlocks}): one that splits its front as vanilla's from the click, one of
 * its own split (a click of its own) only when the server says which slot the book went into or came out of, the hand going to
 * where its model shows that slot's book ({@link ShelfSlots}); so the hand never reaches for one slot while the book shows up in
 * another.
 */
final class ShelfHands {
    private static final DustParticleOptions DUST = new DustParticleOptions(new Vector3f(0.93F, 0.87F, 0.72F), 0.3F);
    private static final String TOUCH = BlockHands.TOUCH;
    private static final SoundEvent[] SOUNDS = {SoundEvents.CHISELED_BOOKSHELF_INSERT, SoundEvents.CHISELED_BOOKSHELF_INSERT_ENCHANTED,
            SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED};

    private ShelfHands() {
    }

    static void init() {
        WorldHooks.holdSounds(() -> MotionConfig.isOn(MotionConfig.Kind.CHISELED_BOOKSHELF), SOUNDS);
        WorldHooks.onBlockUse(state -> HandBlocks.CHISELED_BOOKSHELF.is(state) && HandBlocks.splitsAsVanilla(state.getBlock()),
                ShelfHands::clicked);
        WorldHooks.onPlayerChange((before, now) -> HandBlocks.CHISELED_BOOKSHELF.is(before) && now.is(before.getBlock()),
                ShelfHands::changed);
    }

    /** The own click on a shelf of vanilla's split: the slot is known at once, but where mods split it otherwise. */
    private static void clicked(LocalPlayer player, InteractionHand hand, BlockHitResult hit, BlockState state) {
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        int slot = ShelfMath.slot(hit.getBlockPos(), facing, hit.getDirection(), hit.getLocation());
        if (slot < 0 || ShelfMath.doubtful(hit.getBlockPos(), facing, hit.getLocation())) {
            return;
        }
        boolean taken = state.getValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot));
        // The game takes the use of an empty slot without a book too, and does nothing.
        if ((taken || player.getItemInHand(hand).is(ItemTags.BOOKSHELF_BOOKS))
                && start(player, hand, hit.getBlockPos(), state, slot, !taken)) {
            BlockHands.clicked(hit.getBlockPos());
        }
    }

    /** A slot filled or emptied by a player: another's, and the own on a shelf of its own split, whose click foretells nothing. */
    private static void changed(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, BlockState now) {
        if (BlockHands.answers(player, pos)) {
            return;
        }
        for (int slot = 0; slot < ShelfMath.SLOTS; slot++) {
            BooleanProperty occupied = ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot);
            boolean put = now.getValue(occupied);
            if (put != before.getValue(occupied)) {
                start(player, hand, pos, now, slot, put);
            }
        }
    }

    private static boolean start(AbstractClientPlayer player, InteractionHand hand, BlockPos at, BlockState state, int slot, boolean put) {
        BlockPos pos = at.immutable();
        Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
        BooleanProperty occupied = ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot);
        ShelfSpine spine = HandBlocks.splitsAsVanilla(state.getBlock()) ? ShelfSpine.of(slot, ShelfSlots.books(state, slot, facing))
                : ShelfSlots.spine(state, slot, facing);
        if (spine == null) {
            return false;
        }
        ItemStack held = player.getItemInHand(hand);
        Vec3 middle = spine.middle(pos, facing);
        HandMotion motion = BlockHands.motion(MotionConfig.Kind.CHISELED_BOOKSHELF, put ? "shelf_put" : "shelf_take", player, hand, state,
                middle, facing);
        return motion != null && motion
                .thing(new ShelfBook(spine, put && held.hasFoil()))
                // The server's answer comes before the hand does: the shelf shows it once the hand is there.
                .look(pos, shelf -> shelf.setValue(occupied, !put), TOUCH)
                .sounds(TOUCH, SOUNDS)
                .on(TOUCH, () -> dust(player, middle, facing))
                .landed(() -> {
                    BlockState now = player.level().getBlockState(pos);
                    return !put || !now.is(state.getBlock()) || now.getValue(occupied);
                })
                .play();
    }

    /** A few motes of the shelf's dust, drifting out of the slot. */
    private static void dust(AbstractClientPlayer player, Vec3 at, Direction facing) {
        var random = player.getRandom();
        for (int i = 0; i < 3; i++) {
            double along = (random.nextDouble() - 0.5) * 0.25;
            player.level().addParticle(DUST, at.x + facing.getStepX() * 0.06 + facing.getStepZ() * along,
                    at.y + (random.nextDouble() - 0.3) * 0.3, at.z + facing.getStepZ() * 0.06 + facing.getStepX() * along,
                    facing.getStepX() * 0.3, 0.1, facing.getStepZ() * 0.3);
        }
    }
}
