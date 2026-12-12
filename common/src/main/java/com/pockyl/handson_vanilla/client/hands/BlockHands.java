package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.CaveVines;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.PumpkinBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RepeaterBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.pockyl.diegesis.api.client.motion.HandMotion;
import com.pockyl.diegesis.api.client.motion.WorldHooks;
import com.pockyl.handson_vanilla.HandsOnVanilla;
import com.pockyl.handson_vanilla.client.hands.MotionConfig.Kind;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The everyday things done to blocks by hand: doors, buttons, berries and the like. Every one is the game's own use, only shown;
 * modded blocks of the same kinds are done too, as they are told by their classes and properties. What the client hears of late
 * starts at the click, the rest when the block changes.
 */
public final class BlockHands {
    static final String TOUCH = "touch";
    /** How long (milliseconds) the server's answer to a click whose motion has begun may take. */
    private static final long ANSWERED = 1500L;

    /** How far a sprinting player gets in a tick, blocks. */
    private static final double SPRINT = 0.28;

    private static final Map<BlockPos, Long> CLICKED = new HashMap<>();
    private static AbstractClientPlayer lastPlayer;
    private static BlockPos lastPos = BlockPos.ZERO;
    private static long lastTime;

    private BlockHands() {
    }

    public static void init() {
        ShelfHands.init();
        doors();
        switches();
        harvest();
        flowerPots();
        composter();
        lighting();
        cake();
        jukebox();
        redstone();
        bells();
        cauldrons();
        lecterns();
        charging();
        beehives();
        pumpkins();
        boneMeal();
        CampfireHands.init();
        ChestHands.init();
        touches();
    }

    // ------------------------------------------------------------------------------------------------ shared

    /** A motion of {@code kind} as the player's config has it; null when it has none. */
    static HandMotion motion(Kind kind, String clip, AbstractClientPlayer player, InteractionHand hand, BlockState state, Vec3 target,
            Direction face) {
        if (!MotionConfig.allows(kind, player, state)) {
            return null;
        }
        return HandMotion.of(HandsOnVanilla.id(clip), player).target(target, face).hand(hand)
                .camera(MotionConfig.CAMERA.get().floatValue()).speed(MotionConfig.SPEED.get().floatValue())
                .ownHand(MotionConfig.FIRST_PERSON.get()).body(MotionConfig.THIRD_PERSON.get()).givesWay(MotionConfig.GIVE_WAY.get());
    }

    /**
     * {@link WorldHooks#onBlockUse} of what the block itself does: not of a block or an item that a player, sneaking past that, puts
     * against it.
     */
    static void onClick(Predicate<BlockState> which, WorldHooks.BlockUse listener) {
        WorldHooks.onBlockUse(which, (player, hand, hit, state) -> {
            if (!player.isSecondaryUseActive() || player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
                listener.used(player, hand, hit, state);
            }
        });
    }

    /** The local player's click at {@code pos} has begun its motion: the change it brings begins no other. */
    static void clicked(BlockPos pos) {
        long now = Util.getMillis();
        CLICKED.values().removeIf(time -> now - time > ANSWERED);
        CLICKED.put(pos.immutable(), now);
    }

    /** Whether a change is the answer to a click whose motion has begun. */
    static boolean answers(AbstractClientPlayer player, BlockPos pos) {
        Long time = player == Minecraft.getInstance().player ? CLICKED.get(pos) : null;
        return time != null && Util.getMillis() - time <= ANSWERED;
    }

    /** Whether a change is another part of what the player just did: the other half of a door, the second of a pair. */
    private static boolean again(AbstractClientPlayer player, BlockPos pos) {
        long now = player.level().getGameTime();
        boolean again = player == lastPlayer && Math.abs(now - lastTime) <= 2 && pos.distManhattan(lastPos) <= 1;
        lastPlayer = player;
        lastPos = pos.immutable();
        lastTime = now;
        return again;
    }

    /** The hand for what needs no item: the one clicked with, or the other when only that one is free. */
    static InteractionHand free(AbstractClientPlayer player, InteractionHand hand) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return MotionConfig.FREE_HAND.get() && !player.getItemInHand(hand).isEmpty() && player.getItemInHand(other).isEmpty() ? other : hand;
    }

    record Spot(Vec3 point, Direction face) {
    }

    /** Where the player looks on a block; its middle, towards them, when they look past it. */
    static Spot aim(AbstractClientPlayer player, BlockPos pos, BlockState state) {
        VoxelShape shape = state.getShape(player.level(), pos, CollisionContext.of(player));
        Vec3 eyes = player.getEyePosition();
        BlockHitResult hit = shape.isEmpty() ? null : shape.clip(eyes, eyes.add(player.getLookAngle().scale(6.0)), pos);
        if (hit != null && hit.getType() != HitResult.Type.MISS && !hit.isInside()) {
            return new Spot(hit.getLocation(), hit.getDirection());
        }
        return new Spot(middle(pos, state, player), player.getDirection().getOpposite());
    }

    private static Vec3 middle(BlockPos pos, BlockState state, AbstractClientPlayer player) {
        VoxelShape shape = state.getShape(player.level(), pos, CollisionContext.of(player));
        return shape.isEmpty() ? Vec3.atCenterOf(pos) : shape.bounds().getCenter().add(Vec3.atLowerCornerOf(pos));
    }

    private static boolean turned(BlockState before, BlockState now, BooleanProperty property) {
        return now.is(before.getBlock()) && before.hasProperty(property) && before.getValue(property) != now.getValue(property);
    }

    // ------------------------------------------------------------------------------------------------ doors, switches

    private static void doors() {
        WorldHooks.onPlayerChange((before, now) -> isDoor(before.getBlock()) && turned(before, now, BlockStateProperties.OPEN),
                (player, hand, pos, before, now) -> {
                    if (again(player, pos)) {
                        return;
                    }
                    Spot spot = aim(player, pos, before);
                    DoorSwing swing = swing(player, pos, before, now, spot.point);
                    String clip = swing != null && swing.comesTo(player.getEyePosition(), spot.point) ? "pull" : "push";
                    HandMotion motion = motion(Kind.DOORS, clip, player, free(player, hand), before, spot.point, spot.face);
                    if (motion == null) {
                        return;
                    }
                    boolean open = before.getValue(BlockStateProperties.OPEN);
                    motion.look(pos, state -> before, TOUCH).sounds(TOUCH).speed(motion.speed() * hurry(player));
                    if (swing != null) {
                        motion.moves(share -> swing.at(spot.point, share));
                    }
                    if (before.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                        BlockPos other = before.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
                        motion.look(other, state -> state.hasProperty(BlockStateProperties.OPEN)
                                ? state.setValue(BlockStateProperties.OPEN, open) : state, TOUCH);
                    }
                    motion.play();
                });
    }

    /** How the leaf goes that the player has at {@code point}; null when its shape does not tell. */
    private static DoorSwing swing(AbstractClientPlayer player, BlockPos pos, BlockState before, BlockState now, Vec3 point) {
        if (before.getBlock() instanceof FenceGateBlock) {
            // It opens to where it faces, and only as it opens it is turned to the player.
            return DoorSwing.ofGate(Vec3.atCenterOf(pos), now.getValue(HorizontalDirectionalBlock.FACING), now.getValue(BlockStateProperties.OPEN), point);
        }
        VoxelShape from = before.getShape(player.level(), pos, CollisionContext.of(player));
        VoxelShape to = now.getShape(player.level(), pos, CollisionContext.of(player));
        return from.isEmpty() || to.isEmpty() ? null : DoorSwing.of(from.bounds().move(pos), to.bounds().move(pos));
    }

    /** How much quicker a hand is for a player who runs through. */
    private static float hurry(AbstractClientPlayer player) {
        double pace = Math.hypot(player.getX() - player.xo, player.getZ() - player.zo);
        return 1.0F + 0.4F * (float) Math.min(pace / SPRINT, 1.0);
    }

    private static boolean isDoor(Block block) {
        return block instanceof DoorBlock || block instanceof TrapDoorBlock || block instanceof FenceGateBlock;
    }

    private static void switches() {
        // The client hears of a lever's turn from the server only: the hand sets off at the click.
        onClick(state -> state.getBlock() instanceof LeverBlock, (player, hand, hit, state) -> {
            if (press(player, hand, hit.getBlockPos(), state)) {
                clicked(hit.getBlockPos());
            }
        });
        WorldHooks.onPlayerChange((before, now) -> (before.getBlock() instanceof LeverBlock || before.getBlock() instanceof ButtonBlock
                && !before.getValue(BlockStateProperties.POWERED)) && turned(before, now, BlockStateProperties.POWERED),
                (player, hand, pos, before, now) -> {
                    if (!answers(player, pos)) {
                        press(player, hand, pos, before);
                    }
                });
    }

    private static boolean press(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before) {
        Spot spot = aim(player, pos, before);
        if (before.hasProperty(FaceAttachedHorizontalDirectionalBlock.FACE) && before.hasProperty(FaceAttachedHorizontalDirectionalBlock.FACING)) {
            Direction face = switch (before.getValue(FaceAttachedHorizontalDirectionalBlock.FACE)) {
                case FLOOR -> Direction.UP;
                case CEILING -> Direction.DOWN;
                case WALL -> before.getValue(FaceAttachedHorizontalDirectionalBlock.FACING);
            };
            VoxelShape shape = before.getShape(player.level(), pos);
            if (!shape.isEmpty()) {
                AABB box = shape.bounds();
                double out = face.getAxis().choose(box.getXsize(), box.getYsize(), box.getZsize()) / 2.0;
                spot = new Spot(box.getCenter().add(Vec3.atLowerCornerOf(pos)).add(Vec3.atLowerCornerOf(face.getUnitVec3i()).scale(out)), face);
            }
        }
        HandMotion motion = motion(Kind.SWITCHES, "press", player, free(player, hand), before, spot.point, spot.face);
        return motion != null && motion.look(pos, state -> before, TOUCH).sounds(TOUCH).play();
    }

    // ------------------------------------------------------------------------------------------------ plants

    private static void harvest() {
        WorldHooks.onPlayerChange((before, now) -> now.is(before.getBlock()) && picked(before, now), (player, hand, pos, before, now) -> {
            Spot spot = aim(player, pos, before);
            HandMotion motion = motion(Kind.HARVEST, "pluck", player, free(player, hand), before, spot.point, spot.face);
            if (motion != null) {
                // The game lets what is picked fall: out of the hand, not into it.
                motion.look(pos, state -> before, TOUCH).sounds(TOUCH).drops(TOUCH).on(TOUCH, () -> leaves(player, before, spot.point)).play();
            }
        });
    }

    /** Whether a plant has lost what was ripe on it. */
    private static boolean picked(BlockState before, BlockState now) {
        Block block = before.getBlock();
        if (block instanceof CaveVines) {
            return before.getValue(CaveVines.BERRIES) && !now.getValue(CaveVines.BERRIES);
        }
        if (block instanceof CropBlock crop) {
            return crop.isMaxAge(before) && !crop.isMaxAge(now);
        }
        if (block instanceof SweetBerryBushBlock || block instanceof CocoaBlock || block instanceof NetherWartBlock) {
            for (Property<?> property : before.getProperties()) {
                if (property instanceof IntegerProperty age && property.getName().equals("age")) {
                    return now.getValue(age) < before.getValue(age);
                }
            }
        }
        return false;
    }

    private static void leaves(AbstractClientPlayer player, BlockState plant, Vec3 at) {
        var random = player.getRandom();
        for (int i = 0; i < 4; i++) {
            player.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, plant), at.x + (random.nextDouble() - 0.5) * 0.25,
                    at.y + (random.nextDouble() - 0.3) * 0.25, at.z + (random.nextDouble() - 0.5) * 0.25, 0.0, 0.05, 0.0);
        }
    }

    private static void flowerPots() {
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof FlowerPotBlock && now.getBlock() instanceof FlowerPotBlock
                && !now.is(before.getBlock()), (player, hand, pos, before, now) -> {
            Block plant = ((FlowerPotBlock) now.getBlock()).getPotted();
            boolean put = plant != Blocks.AIR;
            if (!put) {
                plant = ((FlowerPotBlock) before.getBlock()).getPotted();
            }
            HandMotion motion = motion(Kind.FLOWER_POTS, put ? "pot_put" : "pot_take", player, hand, before,
                    Vec3.atLowerCornerOf(pos).add(0.5, 0.375, 0.5), Direction.UP);
            if (motion != null) {
                motion.thing(ItemThing.of(new ItemStack(plant))).look(pos, state -> before, TOUCH).play();
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ things put in

    private static void composter() {
        onClick(state -> state.getBlock() instanceof ComposterBlock, (player, hand, hit, state) -> {
            int level = state.getValue(ComposterBlock.LEVEL);
            ItemStack stack = player.getItemInHand(hand);
            boolean take = level == ComposterBlock.READY;
            if ((take || level < ComposterBlock.MAX_LEVEL && stack.has(DataComponents.COMPOSTABLE))
                    && compost(player, hand, hit.getBlockPos(), state, take)) {
                clicked(hit.getBlockPos());
            }
        });
        // By itself it goes from full to ready.
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof ComposterBlock && now.is(before.getBlock())
                && now.getValue(ComposterBlock.LEVEL) != ComposterBlock.READY
                && now.getValue(ComposterBlock.LEVEL).intValue() != before.getValue(ComposterBlock.LEVEL), (player, hand, pos, before, now) -> {
            if (!answers(player, pos)) {
                compost(player, hand, pos, before, now.getValue(ComposterBlock.LEVEL) < before.getValue(ComposterBlock.LEVEL));
            }
        });
    }

    private static boolean compost(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, boolean take) {
        int level = Math.min(before.getValue(ComposterBlock.LEVEL), ComposterBlock.MAX_LEVEL);
        ItemStack stack = player.getItemInHand(hand);
        HandMotion motion = motion(Kind.COMPOSTER, take ? "pluck" : "drop", player, take ? free(player, hand) : hand, before,
                Vec3.atLowerCornerOf(pos).add(0.5, (2.0 + level * 2.0) / 16.0, 0.5), Direction.UP);
        if (motion == null) {
            return false;
        }
        if (take) {
            motion.drops(TOUCH);
        } else if (stack.has(DataComponents.COMPOSTABLE)) {
            motion.thing(ItemThing.of(stack));
        }
        return motion.look(pos, state -> before, TOUCH).sounds(TOUCH).play();
    }

    private static void jukebox() {
        onClick(state -> state.getBlock() instanceof JukeboxBlock, (player, hand, hit, state) -> {
            boolean full = state.getValue(JukeboxBlock.HAS_RECORD);
            if ((full || isDisc(player.getItemInHand(hand))) && disc(player, hand, hit.getBlockPos(), state, !full)) {
                clicked(hit.getBlockPos());
            }
        });
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof JukeboxBlock && turned(before, now, JukeboxBlock.HAS_RECORD),
                (player, hand, pos, before, now) -> {
                    if (!answers(player, pos)) {
                        disc(player, hand, pos, before, now.getValue(JukeboxBlock.HAS_RECORD));
                    }
                });
    }

    private static boolean isDisc(ItemStack stack) {
        return stack.has(DataComponents.JUKEBOX_PLAYABLE);
    }

    /** A disc into the jukebox's slot; the game throws it out again by itself, at a tap of the hand. */
    private static boolean disc(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, boolean put) {
        ItemStack stack = player.getItemInHand(hand);
        // The jukebox of Amendments has no slot: the disc lies on it.
        boolean flat = Minecraft.getInstance().getResourceManager().getNamespaces().contains("amendments");
        HandMotion motion = motion(Kind.JUKEBOX, !put ? "press" : flat ? "disc_flat" : "disc", player, put ? hand : free(player, hand), before,
                Vec3.atLowerCornerOf(pos).add(0.5, 1.0, 0.5), Direction.UP);
        if (motion == null) {
            return false;
        }
        if (put && isDisc(stack)) {
            // Along the slot, which lies from north to south.
            motion.thing(ItemThing.of(stack)).yaw(Mth.wrapDegrees(player.getYRot()) < 0.0F ? -90.0F : 90.0F);
        } else if (!put) {
            motion.drops(TOUCH);
        }
        return motion.look(pos, state -> before, TOUCH).sounds(TOUCH).play();
    }

    // ------------------------------------------------------------------------------------------------ fire, cake

    private static void lighting() {
        // Struck before the flame is there.
        WorldHooks.holdSounds(() -> MotionConfig.isOn(Kind.LIGHTING), SoundEvents.FLINTANDSTEEL_USE);
        WorldHooks.onPlayerChange((before, now) -> (before.getBlock() instanceof AbstractCandleBlock || before.getBlock() instanceof CampfireBlock)
                && turned(before, now, BlockStateProperties.LIT), (player, hand, pos, before, now) -> {
            ItemStack stack = player.getItemInHand(hand);
            Vec3 wick = middle(pos, before, player);
            Direction face = player.getDirection().getOpposite();
            if (now.getValue(BlockStateProperties.LIT)) {
                if (!stack.is(Items.FLINT_AND_STEEL) && !stack.is(Items.FIRE_CHARGE)) {
                    return;
                }
                HandMotion motion = motion(Kind.LIGHTING, "strike", player, hand, before, wick, face);
                if (motion != null) {
                    motion.thing(ItemThing.of(stack)).look(pos, state -> before, TOUCH).sounds(TOUCH)
                            .on(TOUCH, () -> sparks(player, wick, face)).play();
                }
            } else if (before.getBlock() instanceof AbstractCandleBlock && stack.isEmpty()) {
                HandMotion motion = motion(Kind.LIGHTING, "press", player, hand, before, wick, face);
                if (motion != null) {
                    motion.look(pos, state -> before, TOUCH).sounds(TOUCH).play();
                }
            }
        });
    }

    private static void sparks(AbstractClientPlayer player, Vec3 at, Direction face) {
        var random = player.getRandom();
        for (int i = 0; i < 3; i++) {
            player.level().addParticle(ParticleTypes.SMALL_FLAME, at.x + face.getStepX() * 0.15, at.y + 0.1, at.z + face.getStepZ() * 0.15,
                    (random.nextDouble() - 0.5) * 0.02, random.nextDouble() * 0.02, (random.nextDouble() - 0.5) * 0.02);
        }
    }

    private static void cake() {
        WorldHooks.onPlayerChange((before, now) -> now.getBlock() instanceof CakeBlock && (before.getBlock() instanceof CandleCakeBlock
                || now.is(before.getBlock()) && now.getValue(CakeBlock.BITES) > before.getValue(CakeBlock.BITES)), (player, hand, pos, before, now) -> {
            Spot spot = aim(player, pos, before);
            HandMotion motion = motion(Kind.CAKE, "eat", player, free(player, hand), before, spot.point, player.getDirection().getOpposite());
            if (motion != null) {
                motion.thing(new CakeSlice()).look(pos, state -> before, TOUCH).on("bite", () -> crumbs(player)).play();
            }
        });
    }

    private static void crumbs(AbstractClientPlayer player) {
        var random = player.getRandom();
        Vec3 look = player.getLookAngle();
        // Where the game lets an eater's crumbs fall.
        Vec3 mouth = player.getEyePosition().add(look.scale(0.6)).add(0.0, -0.35, 0.0);
        for (int i = 0; i < 4; i++) {
            player.level().addParticle(new ItemParticleOption(ParticleTypes.ITEM, Items.CAKE), mouth.x + (random.nextDouble() - 0.5) * 0.3,
                    mouth.y + (random.nextDouble() - 0.5) * 0.2, mouth.z + (random.nextDouble() - 0.5) * 0.3,
                    (random.nextDouble() - 0.5) * 0.08 + look.x * 0.04, random.nextDouble() * 0.06, (random.nextDouble() - 0.5) * 0.08 + look.z * 0.04);
        }
        if (player.level() instanceof ClientLevel level) {
            level.playLocalSound(mouth.x, mouth.y, mouth.z, SoundEvents.GENERIC_EAT.value(), SoundSource.PLAYERS, 0.35F,
                    0.95F + random.nextFloat() * 0.15F, false);
        }
    }

    // ------------------------------------------------------------------------------------------------ redstone, bells

    private static void redstone() {
        // Its click comes before its change.
        WorldHooks.holdSounds(() -> MotionConfig.isOn(Kind.REDSTONE), SoundEvents.COMPARATOR_CLICK);
        // Other mods' are known by the same properties.
        WorldHooks.onPlayerChange((before, now) -> now.is(before.getBlock()) && isSet(before, now), (player, hand, pos, before, now) -> {
            if (!answers(player, pos)) {
                redstone(player, hand, pos, before, now);
            }
        });
        // What the client hears of from the server only.
        onClick(state -> state.getBlock() instanceof DaylightDetectorBlock || state.getBlock() instanceof NoteBlock,
                (player, hand, hit, state) -> {
                    // A head goes onto a note block.
                    if (!(state.getBlock() instanceof NoteBlock && hit.getDirection() == Direction.UP
                            && player.getItemInHand(hand).is(ItemTags.NOTE_BLOCK_TOP_INSTRUMENTS))
                            && redstone(player, hand, hit.getBlockPos(), state, state)) {
                        clicked(hit.getBlockPos());
                    }
                });
    }

    /** Whether a redstone part was set by hand, not only powered. */
    private static boolean isSet(BlockState before, BlockState now) {
        return differs(before, now, BlockStateProperties.DELAY) || differs(before, now, BlockStateProperties.MODE_COMPARATOR)
                || before.getBlock() instanceof DaylightDetectorBlock && differs(before, now, BlockStateProperties.INVERTED)
                || before.getBlock() instanceof NoteBlock && differs(before, now, BlockStateProperties.NOTE)
                || before.getBlock() instanceof RedstoneWireBlock && isDot(before) != isDot(now);
    }

    private static boolean differs(BlockState before, BlockState now, Property<?> property) {
        return before.hasProperty(property) && now.hasProperty(property) && !before.getValue(property).equals(now.getValue(property));
    }

    private static boolean isDot(BlockState wire) {
        return !wire.getValue(RedstoneWireBlock.NORTH).isConnected() && !wire.getValue(RedstoneWireBlock.SOUTH).isConnected()
                && !wire.getValue(RedstoneWireBlock.EAST).isConnected() && !wire.getValue(RedstoneWireBlock.WEST).isConnected();
    }

    private static boolean redstone(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, BlockState now) {
        Spot spot = aim(player, pos, before);
        HandMotion motion;
        if (before.getBlock() instanceof RepeaterBlock) {
            // The torch is slid to where it goes.
            Vec3 from = repeaterTorch(pos, before);
            Vec3 to = repeaterTorch(pos, now);
            motion = motion(Kind.REDSTONE, "slide", player, free(player, hand), before, from, Direction.UP);
            if (motion != null) {
                motion.moves(share -> from.lerp(to, share));
            }
        } else if (before.getBlock() instanceof ComparatorBlock) {
            // The torch in front is pressed in or out.
            Vec3 torch = along(pos, before, -5.0, 4.0);
            motion = motion(Kind.REDSTONE, "tap", player, free(player, hand), before, torch, Direction.UP);
        } else {
            motion = motion(Kind.REDSTONE, before.getBlock() instanceof NoteBlock ? "press" : "tap", player, free(player, hand), before,
                    spot.point, spot.face);
        }
        return motion != null && motion.look(pos, state -> before, TOUCH).sounds(TOUCH).play();
    }

    private static Vec3 repeaterTorch(BlockPos pos, BlockState repeater) {
        return along(pos, repeater, 2.0 * repeater.getValue(RepeaterBlock.DELAY) - 3.0, 6.0);
    }

    /** A point of a repeater or comparator: so many pixels from its middle to where it faces, and up. */
    private static Vec3 along(BlockPos pos, BlockState state, double pixels, double up) {
        Vec3 facing = Vec3.atLowerCornerOf(state.getValue(HorizontalDirectionalBlock.FACING).getUnitVec3i());
        return Vec3.atLowerCornerOf(pos).add(0.5, up / 16.0, 0.5).add(facing.scale(pixels / 16.0));
    }

    private static void bells() {
        onClick(state -> state.getBlock() instanceof BellBlock, (player, hand, hit, state) -> {
            HandMotion motion = motion(Kind.SWITCHES, "press", player, free(player, hand), state, hit.getLocation(), hit.getDirection());
            if (motion != null) {
                // It swings and rings at the touch.
                motion.look(hit.getBlockPos(), bell -> bell, TOUCH).sounds(TOUCH).play();
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ cauldrons, books, charges

    private static void cauldrons() {
        onClick(state -> state.getBlock() instanceof AbstractCauldronBlock, (player, hand, hit, state) -> {
            if (cauldron(player, hand, hit.getBlockPos(), state, isPoured(player.getItemInHand(hand)))) {
                clicked(hit.getBlockPos());
            }
        });
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof AbstractCauldronBlock
                && now.getBlock() instanceof AbstractCauldronBlock, (player, hand, pos, before, now) -> {
            if (!answers(player, pos)) {
                cauldron(player, hand, pos, before, fill(now) > fill(before));
            }
        });
    }

    /** Whether a thing is emptied into a cauldron, as far as the client can tell before it is done. */
    private static boolean isPoured(ItemStack stack) {
        return stack.is(Items.WATER_BUCKET) || stack.is(Items.LAVA_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET) || stack.is(Items.POTION);
    }

    private static int fill(BlockState cauldron) {
        return cauldron.hasProperty(BlockStateProperties.LEVEL_CAULDRON) ? cauldron.getValue(BlockStateProperties.LEVEL_CAULDRON)
                : cauldron.is(Blocks.CAULDRON) ? 0 : 3;
    }

    private static boolean cauldron(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, boolean pour) {
        ItemStack stack = player.getItemInHand(hand);
        double level = pour ? 14.0 : fill(before) == 0 ? 8.0 : 6.0 + fill(before) * 3.0;
        Vec3 at = Vec3.atLowerCornerOf(pos).add(0.5, level / 16.0, 0.5);
        HandMotion motion = stack.isEmpty() ? null : motion(Kind.CAULDRON, pour ? "pour" : "dip", player, hand, before, at, Direction.UP);
        if (motion == null) {
            return false;
        }
        boolean[] done = {false};
        return motion.thing(ItemThing.of(stack, () -> done[0] ? player.getItemInHand(hand) : ItemStack.EMPTY))
                .look(pos, state -> state.getBlock() instanceof AbstractCauldronBlock, state -> before, TOUCH).sounds(TOUCH)
                .on(TOUCH, () -> done[0] = true).play();
    }

    private static void lecterns() {
        WorldHooks.onBlockUse(state -> state.getBlock() instanceof LecternBlock && !state.getValue(LecternBlock.HAS_BOOK),
                (player, hand, hit, state) -> {
                    if (lectern(player, hand, hit.getBlockPos(), state)) {
                        clicked(hit.getBlockPos());
                    }
                });
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof LecternBlock && turned(before, now, LecternBlock.HAS_BOOK)
                && now.getValue(LecternBlock.HAS_BOOK), (player, hand, pos, before, now) -> {
            if (!answers(player, pos)) {
                lectern(player, hand, pos, before);
            }
        });
    }

    private static boolean lectern(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before) {
        ItemStack book = player.getItemInHand(hand);
        // The game takes the use of an empty lectern without a book too, and does nothing.
        if (player == Minecraft.getInstance().player && !book.is(ItemTags.LECTERN_BOOKS)) {
            return false;
        }
        HandMotion motion = motion(Kind.LECTERN, "disc_flat", player, hand, before, Vec3.atLowerCornerOf(pos).add(0.5, 1.05, 0.5), Direction.UP);
        if (motion == null) {
            return false;
        }
        return motion.thing(ItemThing.of(book.isEmpty() ? new ItemStack(Items.BOOK) : book)).look(pos, state -> before, TOUCH).sounds(TOUCH).play();
    }

    /** Eyes of ender into end portal frames, glowstone into respawn anchors. */
    private static void charging() {
        WorldHooks.onBlockUse(state -> state.getBlock() instanceof EndPortalFrameBlock && !state.getValue(EndPortalFrameBlock.HAS_EYE),
                (player, hand, hit, state) -> {
                    if (player.getItemInHand(hand).is(Items.ENDER_EYE) && charge(player, hand, hit.getBlockPos(), state, Items.ENDER_EYE, 13.0)) {
                        clicked(hit.getBlockPos());
                    }
                });
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof EndPortalFrameBlock
                && turned(before, now, EndPortalFrameBlock.HAS_EYE) && now.getValue(EndPortalFrameBlock.HAS_EYE), (player, hand, pos, before, now) -> {
            if (!answers(player, pos)) {
                charge(player, hand, pos, before, Items.ENDER_EYE, 13.0);
            }
        });
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof RespawnAnchorBlock && now.is(before.getBlock())
                && now.getValue(RespawnAnchorBlock.CHARGE) > before.getValue(RespawnAnchorBlock.CHARGE),
                (player, hand, pos, before, now) -> charge(player, hand, pos, before, Items.GLOWSTONE, 16.0));
    }

    private static boolean charge(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, Item what, double height) {
        HandMotion motion = motion(Kind.CHARGING, "pot_put", player, hand, before, Vec3.atLowerCornerOf(pos).add(0.5, height / 16.0, 0.5),
                Direction.UP);
        return motion != null && motion.thing(ItemThing.of(new ItemStack(what))).look(pos, state -> before, TOUCH).sounds(TOUCH).play();
    }

    // ------------------------------------------------------------------------------------------------ shears, bottles, bone meal

    private static void beehives() {
        // Heard at the player, before the change.
        WorldHooks.holdSounds(() -> MotionConfig.isOn(Kind.BEEHIVES), SoundEvents.BEEHIVE_SHEAR, SoundEvents.BOTTLE_FILL);
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof BeehiveBlock && now.is(before.getBlock())
                && now.getValue(BeehiveBlock.HONEY_LEVEL) < before.getValue(BeehiveBlock.HONEY_LEVEL), (player, hand, pos, before, now) -> {
            ItemStack stack = player.getItemInHand(hand);
            boolean sheared = stack.is(Items.SHEARS);
            Spot spot = aim(player, pos, before);
            HandMotion motion = motion(Kind.BEEHIVES, sheared ? "snip" : "fill", player, hand, before, spot.point, spot.face);
            if (motion == null) {
                return;
            }
            motion.look(pos, state -> before, TOUCH).sounds(TOUCH, SoundEvents.BEEHIVE_SHEAR, SoundEvents.BOTTLE_FILL);
            if (sheared) {
                motion.thing(ItemThing.of(stack)).drops(TOUCH).play();
            } else {
                // The bottle of the click is used up already.
                boolean[] done = {false};
                motion.thing(ItemThing.of(new ItemStack(Items.GLASS_BOTTLE), () -> done[0] ? new ItemStack(Items.HONEY_BOTTLE) : ItemStack.EMPTY))
                        .on(TOUCH, () -> done[0] = true).play();
            }
        });
    }

    private static void pumpkins() {
        onClick(state -> state.getBlock() instanceof PumpkinBlock, (player, hand, hit, state) -> {
            if (player.getItemInHand(hand).is(Items.SHEARS) && carve(player, hand, hit.getBlockPos(), state, hit.getLocation(), hit.getDirection())) {
                clicked(hit.getBlockPos());
            }
        });
        WorldHooks.onPlayerChange((before, now) -> before.getBlock() instanceof PumpkinBlock && now.getBlock() instanceof CarvedPumpkinBlock,
                (player, hand, pos, before, now) -> {
                    if (!answers(player, pos)) {
                        Spot spot = aim(player, pos, before);
                        carve(player, hand, pos, before, spot.point, spot.face);
                    }
                });
    }

    private static boolean carve(AbstractClientPlayer player, InteractionHand hand, BlockPos pos, BlockState before, Vec3 at, Direction face) {
        HandMotion motion = motion(Kind.PUMPKINS, "snip", player, hand, before, at, face);
        return motion != null && motion.thing(ItemThing.of(player.getItemInHand(hand)))
                .look(pos, state -> state.getBlock() instanceof CarvedPumpkinBlock, state -> before, TOUCH).sounds(TOUCH).drops(TOUCH).play();
    }

    private static void boneMeal() {
        // The server says what grows.
        WorldHooks.onBlockUse(state -> state.getBlock() instanceof BonemealableBlock, (player, hand, hit, state) -> {
            ItemStack stack = player.getItemInHand(hand);
            BlockPos pos = hit.getBlockPos();
            if (!stack.is(Items.BONE_MEAL) || !((BonemealableBlock) state.getBlock()).isValidBonemealTarget(player.level(), pos, state,
                    BonemealSource.INTERACTION)) {
                return;
            }
            HandMotion motion = motion(Kind.BONE_MEAL, "drop", player, hand, state, hit.getLocation(), Direction.UP);
            if (motion != null && motion.thing(ItemThing.of(stack)).look(pos, plant -> state, TOUCH).sounds(TOUCH).play()) {
                clicked(pos);
            }
        });
    }

    // ------------------------------------------------------------------------------------------------ machines, beds

    private static void touches() {
        // Only the own hand: what opens at them shows nothing to others.
        onClick(state -> state.getBlock() instanceof HopperBlock || state.getBlock() instanceof DispenserBlock, (player, hand, hit, state) -> {
            HandMotion motion = motion(Kind.MACHINES, "press", player, free(player, hand), state, hit.getLocation(), hit.getDirection());
            if (motion != null) {
                // Their screen is there already.
                motion.camera(0.0F).play();
            }
        });
    }
}
