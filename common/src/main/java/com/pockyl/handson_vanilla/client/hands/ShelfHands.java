package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

import com.pockyl.diegesis.api.client.motion.HandMotion;
import com.pockyl.diegesis.api.client.motion.WorldHooks;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A book put into a chiseled bookshelf, or taken out, goes by hand: the arm reaches for the slot and the book slides in. The
 * game's own use is untouched, so it works on any server: the own hand sets off at the click, another player's when their book
 * shows up in the shelf. Other mods' shelves too, of another wood, when they split their front as vanilla's ({@link HandBlocks}).
 */
final class ShelfHands {
    private static final DustParticleOptions DUST = new DustParticleOptions(0xEDDEB8, 0.3F);
    private static final String TOUCH = BlockHands.TOUCH;
    private static final SoundEvent[] SOUNDS = {SoundEvents.CHISELED_BOOKSHELF_INSERT, SoundEvents.CHISELED_BOOKSHELF_INSERT_ENCHANTED,
            SoundEvents.CHISELED_BOOKSHELF_PICKUP, SoundEvents.CHISELED_BOOKSHELF_PICKUP_ENCHANTED};

    private ShelfHands() {
    }

    static void init() {
        WorldHooks.holdSounds(() -> MotionConfig.isOn(MotionConfig.Kind.CHISELED_BOOKSHELF), SOUNDS);
        WorldHooks.onBlockUse(HandBlocks.CHISELED_BOOKSHELF::is, (player, hand, hit, state) -> {
            Direction facing = state.getValue(HorizontalDirectionalBlock.FACING);
            int slot = ShelfMath.slot(hit.getBlockPos(), facing, hit.getDirection(), hit.getLocation());
            if (slot < 0) {
                return;
            }
            boolean taken = state.getValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot));
            // The game takes the use of an empty slot without a book too, and does nothing.
            if ((taken || player.getItemInHand(hand).is(ItemTags.BOOKSHELF_BOOKS))
                    && start(player, hand, hit.getBlockPos(), state, slot, !taken)) {
                BlockHands.clicked(hit.getBlockPos());
            }
        });
        WorldHooks.onPlayerChange((before, now) -> HandBlocks.CHISELED_BOOKSHELF.is(before) && now.is(before.getBlock()),
                ShelfHands::changed);
    }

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
        ItemStack held = player.getItemInHand(hand);
        HandMotion motion = BlockHands.motion(MotionConfig.Kind.CHISELED_BOOKSHELF, put ? "shelf_put" : "shelf_take", player, hand, state,
                ShelfMath.middle(pos, facing, slot), facing);
        return motion != null && motion
                .thing(new ShelfBook(slot, put && held.hasFoil(), books(state, slot, facing)))
                // The server's answer comes before the hand does: the shelf shows it once the hand is there.
                .look(pos, shelf -> shelf.setValue(occupied, !put), TOUCH)
                .sounds(TOUCH, SOUNDS)
                .on(TOUCH, () -> dust(player, ShelfMath.middle(pos, facing, slot), facing))
                .landed(() -> {
                    BlockState now = player.level().getBlockState(pos);
                    return !put || !now.is(state.getBlock()) || now.getValue(occupied);
                })
                .play();
    }

    /**
     * The texture the shelf's model shows a book in the slot with (vanilla's, a resource pack's, another mod's shelf's own): of the
     * front's parts, the one its model has with a book there and not without. Null when the model does not tell. Asked of an
     * empty shelf: a book in another slot already shows that texture, and most shelves draw every slot's book from one.
     */
    private static TextureAtlasSprite books(BlockState state, int slot, Direction facing) {
        BlockState bare = state;
        for (BooleanProperty other : ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES) {
            bare = bare.setValue(other, false);
        }
        Set<TextureAtlasSprite> empty = sprites(bare, facing);
        BlockState one = bare.setValue(ChiseledBookShelfBlock.SLOT_OCCUPIED_PROPERTIES.get(slot), true);
        for (TextureAtlasSprite sprite : sprites(one, facing)) {
            if (!empty.contains(sprite)) {
                return sprite;
            }
        }
        return null;
    }

    private static Set<TextureAtlasSprite> sprites(BlockState state, Direction facing) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state).collectParts(RandomSource.create(42L), parts);
        Set<TextureAtlasSprite> all = new LinkedHashSet<>();
        for (BlockStateModelPart part : parts) {
            for (Direction side : new Direction[] {facing, null}) {
                for (BakedQuad quad : part.getQuads(side)) {
                    if (side != null || quad.direction() == facing) {
                        all.add(quad.materialInfo().sprite());
                    }
                }
            }
        }
        return all;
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
