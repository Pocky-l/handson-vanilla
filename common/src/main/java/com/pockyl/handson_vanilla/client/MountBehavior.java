package com.pockyl.handson_vanilla.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.HorseInventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractChestedHorse;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Llama;
import net.minecraft.world.entity.animal.equine.Mule;
import net.minecraft.world.entity.animal.equine.SkeletonHorse;
import net.minecraft.world.entity.animal.equine.ZombieHorse;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.HorseInventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.MenuAccess;
import com.pockyl.diegesis.api.client.StationBehavior;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.diegesis.api.event.SceneEvent;
import com.pockyl.diegesis.api.station.MenuBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * A ridden animal's saddle, armour and chest, put on by hand at the animal itself. The scene's places are written for a horse
 * seen from its left; they are moved here onto the body of the animal worked at (its kind's size and shape), those it does not
 * use are hidden (a llama has no saddle, a donkey no armour, a horse no chest), and the camera and places go to the animal's
 * right when the player stands there, or looks there from the saddle. The saddle and the armour are the animal's own: the slots
 * draw nothing, and as the game puts them on the model, the saddle drops onto the back and the animal shakes under the armour.
 * A click on the chest opens the game's own screen of the animal's inventory over the same menu: up to fifteen slots read best
 * as a grid on a screen. Places other mods add to the inventory (a lead, a banner, horseshoes) are worked the same way: what
 * they hold hangs on the flank as the thing itself and a click takes it off; what fits them goes on by a click on the body.
 * Icy's Better Horses: its breeds are sized by their height, its gear and banner hang as other mods' places do, its storage
 * opens with the chest on its own screen, and what its screen writes about the horse is the head's tooltip ({@link IcyHorses}).
 * Nothing goes on by itself; every click is vanilla's.
 */
final class MountBehavior implements StationBehavior {
    static final String SADDLE = "saddle";
    static final String ARMOR = "armor";
    static final String CHEST = "chest";
    /** The places other mods add to the animal's inventory ({@link MenuBinding#addedMountSlots}), {@code extra_0} on. */
    static final String EXTRA = "extra";
    /** The head: its tooltip is what another mod's screen writes about the animal (Icy's Better Horses' speed, jump, bond). */
    static final String INFO = "info";
    /** Behind the rump, where Icy's Better Horses' hitched cart is: a click opens the cart's menu, as its cart tab does. */
    static final String CART = "cart";
    /** The ending of the saddle's and the armour's icons on Icy's board ({@code saddle_icon}, {@code armor_icon}). */
    static final String ICON = "_icon";
    /** Icy's two tabs beside the horse on its screen, on the board: the rider's own inventory, the hitched cart's menu. */
    static final String RIDER_TAB = "rider_tab";
    static final String CART_TAB = "cart_tab";
    /** A thing carried to a place that takes it, as it will be there; and to one that does not take it yet. */
    private static final int GHOST = 0x99FFFFFF;
    private static final int GHOST_LOCKED = 0xA6FF4A3A;
    /** An empty place of Icy's board while nothing is carried: what goes there, faint; red where it waits for something. */
    private static final int GHOST_IDLE = 0x80FFFFFF;
    private static final int GHOST_IDLE_LOCKED = 0x99FFE0DA;
    /** The scene node whose painter draws the board's lines: at the scene's origin, unturned, so it paints in scene pixels. */
    private static final String LINES = "gear_lines";
    /** How far the board's icons float up and down, in the animal's pixels. */
    private static final float ICON_FLOAT = 0.35F;
    /** The board's colours: what is on (gold), what waits for something (red); white is for what may go on. */
    private static final int WORN_RGB = 0xF2C55C;
    private static final int LOCKED_RGB = 0xFF3A2A;
    /**
     * The board's own icons for the saddle and the armour, after the added places' in its arrays; how many places have a line to
     * the body; Icy's two tabs after them; and how many icons there are.
     */
    private static final int SADDLE_ICON = MountCompat.MAX_EXTRAS;
    private static final int ARMOR_ICON = MountCompat.MAX_EXTRAS + 1;
    private static final int PLACES = MountCompat.MAX_EXTRAS + 2;
    private static final int RIDER_ICON = MountCompat.MAX_EXTRAS + 2;
    private static final int CART_ICON = MountCompat.MAX_EXTRAS + 3;
    private static final int BOARD = MountCompat.MAX_EXTRAS + 4;
    /** Seconds the line of the icon in focus takes to run from the icon to the body. */
    private static final float LINE_RUN = 0.22F;
    /** Seconds a tab of the board looks pressed. */
    private static final float PRESS = 0.16F;
    /**
     * The band at the bottom of the screen the board keeps clear of, in GUI pixels: the hotbar and the station's row of stacks
     * over it, high, and half as wide as the hotbar with a little room.
     */
    private static final float HOTBAR_BAND = 50.0F;
    private static final float HOTBAR_HALF = 96.0F;
    /** The nodes that show a slot of the animal: over them the cursor points at the animal, not at a stack of the inventory. */
    private static final List<String> SLOT_NODES = slotNodes();
    /** The thin ring round an icon: its radius and how high its middle is over the icon's foot, in the icon's pixels. */
    private static final float DISC_RADIUS = 2.7F;
    private static final float DISC_MIDDLE = 2.2F;
    private static final float RING_WIDTH = 0.14F;
    /** The size of the speed and jump under Icy's bond star: the info node's pixels per pixel of the font. */
    private static final float STATS_TEXT = 0.22F;
    /** How much larger than the animal's pixels the board's icons are drawn. */
    private static final float ICON_SCALE = 1.15F;
    /** Two icons whose centres come closer on screen than this many ring widths are pushed apart. */
    private static final float SPREAD = 1.4F;
    /** Seconds a refused place and what it waits for blink. */
    private static final float REFUSED_FOR = 0.7F;
    /** Places hung side by side in a row on the flank; more go in a second row above. */
    private static final int HOOKS_PER_ROW = 4;
    /** Seconds a hung thing takes to move along when another is put on or taken off before it. */
    private static final float HOOK_SHIFT = 0.15F;
    /** Frames between two readings of the head's tooltip. */
    private static final int INFO_EVERY = 10;
    /** The height of the game's horse, which the scene file's horse stands for. */
    private static final float HORSE_HEIGHT = 1.6F;
    /** The horse the scene file is written for: the camera follows the back of another kind by this share of the difference. */
    private static final Shape HORSE = Shape.horse(1.1F);
    /** How much farther the camera stands per unit of the animal's size than a horse's, in pixels. */
    private static final float CAMERA_FOLLOW = 84.0F;
    /** Pixels the camera stands farther back, and looks higher, when the player opens the station from the saddle. */
    private static final float RIDER_BACK = 26.0F;
    private static final float RIDER_RISE = 9.0F;
    /** The scene shot's direction, from its position to its target. */
    private static final float[] SHOT_DIR = {70.0F / 83.8F, -33.0F / 83.8F, 32.0F / 83.8F};
    /** The saddle is thrown from the camera's side: the model's +x is that side when the camera is on the animal's right. */
    private static final boolean SADDLE_FROM_PLUS_ON_RIGHT = false;

    /** Where things are on one kind's body, scene pixels for its left side; x is the distance out from the middle line. */
    private record Shape(float backTop, float saddleZ, float flankOut, float flankY, float flankZ, float chestOut, float chestY,
            float chestZ) {
        /** Vanilla's horse model at a render scale: body 10 wide, its top 21 pixels up, the saddle on its middle. */
        static Shape horse(float scale) {
            return new Shape(21.0F * scale, 0.5F * scale, 5.05F * scale, 16.0F * scale, -1.0F * scale, 8.0F * scale, 17.0F * scale,
                    5.0F * scale);
        }
    }

    private static final Shape LLAMA = new Shape(22.0F, 1.0F, 6.0F, 17.0F, 1.0F, 8.5F, 17.0F, 2.0F);
    /** The camel's saddle sits between its hump and neck, high up. */
    private static final Shape CAMEL = new Shape(37.0F, -0.5F, 7.5F, 26.0F, -0.5F, 7.5F, 26.0F, -0.5F);

    private Shape shape = HORSE;
    /** Whether the camera and the places are on the animal's right (mirrored across its middle line). */
    private boolean right;
    /** The animal's look as the model draws it last frame: saddled, armour or carpet on. */
    private boolean wasSaddled;
    private boolean wasDressed;
    /** Which of the added places held something last frame. */
    private final boolean[] wasHung = new boolean[MountCompat.MAX_EXTRAS];
    private boolean known;
    /** The animal's size against the scene file's horse. */
    private float size = 1.0F;
    /** Which places hang where now, in order along the flank; null until laid out. */
    private List<Integer> hooks;
    private List<Component> info = List.of();
    private int infoIn;
    /** How many of the added places are Icy's Better Horses' (its {@link IcyHorses.Place}s, first in order), 0 without it. */
    private int icy;
    /**
     * The body as the scene sees it: x across (the camera's side is the larger x on the right), y up, z from the head back. Measured
     * from Icy's model while it draws the horse, else as the kind's {@link Shape} has it.
     */
    private float x0, x1, y0, y1, z0, z1;
    /** What the places show, see-through, and in which colour (white: it goes there; red: not yet); empty for none. */
    private final ItemStack[] ghosts = new ItemStack[BOARD];
    private final int[] ghostColours = new int[BOARD];
    /** What a locked place of Icy's waits for (its upgraded saddle, armour, the cart unhitched), shown at its icon; empty for none. */
    private final ItemStack[] badges = new ItemStack[BOARD];
    /**
     * Icy's board, by its index (Icy's places, then {@link #SADDLE_ICON} and {@link #ARMOR_ICON}): where each icon stands and
     * where on the body its line ends, in the scene.
     */
    private final float[][] icons = new float[BOARD][3];
    /** The icons framed this frame: their nodes and float phases, settled together once all are placed. */
    private final String[] framed = new String[BOARD];
    private final float[] phases = new float[BOARD];
    private final float[][] anchors = new float[BOARD][3];
    /** Each icon's ring and line colour, 0 for none; the icon the carried or pointed-at thing goes to, -1 for none. */
    private final int[] lineColours = new int[BOARD];
    private int target = -1;
    /** What each place of the board holds, drawn by its icon (the slots draw nothing); empty for none. */
    private final ItemStack[] wornItems = new ItemStack[BOARD];
    /** Each place's state this frame, for its colour once the focus is known: shown, holding something, waiting for something. */
    private final boolean[] onBoard = new boolean[BOARD];
    private final boolean[] hung = new boolean[BOARD];
    private final boolean[] locked = new boolean[BOARD];
    /**
     * The icon that stands out, its line running to the body: where the carried thing goes, where the stack under the cursor in
     * the inventory would go, or the icon under the cursor; -1 for none. Since when, in {@link #age}.
     */
    private int focus = -1;
    private float focusAt;
    /** Whether the hand carries something now (not only points at it in the inventory). */
    private boolean carrying;
    /** When each tab was last clicked, in {@link #age}. */
    private final float[] pressedAt = new float[BOARD];
    /** Whether the cursor is over each tab, ready to click it. */
    private final boolean[] tabOver = new boolean[BOARD];
    /** Seconds left of the blink after a refusal. */
    private float refused;
    /** Icy's bond star over the neck, or null while its screen would show none. */
    private net.minecraft.resources.Identifier star;
    private float age;

    @Override
    public void onSceneReady(StationView view) {
        view.setInventoryFilter(stack -> usable(view, stack));
        // Icy's board is drawn over everything, as Diegesis draws a smooth painter: no block, grass, rider or the horse itself
        // hides an icon, a line or the star, and a shader pack does not light it. Other mods' places hang on the flank with the
        // scene. The slots draw nothing of their own (hidden in the scene): what a place holds is drawn here.
        for (int i = 0; i < MountCompat.MAX_EXTRAS; i++) {
            int index = i;
            view.node(EXTRA + "_" + i).ifPresent(node -> node.setPainter(painter(() -> index < icy,
                    (pose, buffers, light) -> {
                        if (index < icy) {
                            paintIcon(index, pose, buffers, light);
                        } else {
                            paintHung(wornItems[index], pose, buffers, light);
                        }
                    })));
        }
        view.node(SADDLE + ICON).ifPresent(node -> node.setPainter(painter(() -> true,
                (pose, buffers, light) -> paintIcon(SADDLE_ICON, pose, buffers, light))));
        view.node(ARMOR + ICON).ifPresent(node -> node.setPainter(painter(() -> true,
                (pose, buffers, light) -> paintIcon(ARMOR_ICON, pose, buffers, light))));
        view.node(RIDER_TAB).ifPresent(node -> node.setPainter(painter(() -> true,
                (pose, buffers, light) -> paintTab(RIDER_ICON, pose, buffers, light))));
        view.node(CART_TAB).ifPresent(node -> node.setPainter(painter(() -> true,
                (pose, buffers, light) -> paintTab(CART_ICON, pose, buffers, light))));
        view.node(LINES).ifPresent(node -> node.setPainter(painter(() -> true, this::paintLines)));
        view.node(INFO).ifPresent(node -> node.setPainter(painter(() -> true, this::paintStar)));
    }

    /** {@code paint}, drawn over everything while {@code smooth} says so (asked every frame). */
    private static com.pockyl.diegesis.api.client.NodePainter painter(java.util.function.BooleanSupplier smooth,
            com.pockyl.diegesis.api.client.NodePainter paint) {
        return new com.pockyl.diegesis.api.client.NodePainter() {
            @Override
            public void paint(com.mojang.blaze3d.vertex.PoseStack pose, com.pockyl.diegesis.api.client.SceneBuffers buffers,
                    int light) {
                paint.paint(pose, buffers, light);
            }

            @Override
            public boolean smooth() {
                return smooth.getAsBoolean();
            }
        };
    }

    private static List<String> slotNodes() {
        List<String> ids = new ArrayList<>(List.of(SADDLE, ARMOR, SADDLE + ICON, ARMOR + ICON));
        for (int i = 0; i < MountCompat.MAX_EXTRAS; i++) {
            ids.add(EXTRA + "_" + i);
        }
        return List.copyOf(ids);
    }

    @Override
    public void onOpen(StationView view) {
        AbstractHorse animal = animal(view);
        if (animal == null) {
            return;
        }
        shape = shapeOf(animal);
        right = onRight(view, animal);
        IcyHorses.working(animal);
        view.mirrorCamera(right ? 8.0F : Float.NaN);
        // The scene's shot frames a horse; another kind is looked at in its middle and from as far as its size asks.
        size = shape.flankY() / HORSE.flankY();
        // In the saddle the rider is in the picture too: a little farther back and higher.
        boolean ridden = Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() == animal;
        float farther = (size - 1.0F) * CAMERA_FOLLOW + (ridden ? RIDER_BACK : 0.0F);
        float sideways = -SHOT_DIR[0] * farther;
        view.moveCamera(right ? -sideways : sideways,
                shape.flankY() - HORSE.flankY() - SHOT_DIR[1] * farther + (ridden ? RIDER_RISE : 0.0F), -SHOT_DIR[2] * farther);
        boolean llama = animal instanceof Llama;
        float[] back = {0.0F, shape.backTop() + 0.9F, shape.saddleZ()};
        float[] body = {0.0F, shape.flankY(), shape.flankZ()};
        boolean saddleable = canWear(animal, EquipmentSlot.SADDLE);
        boolean armourable = canWear(animal, EquipmentSlot.BODY);
        place(view, SADDLE, back, size, saddleable);
        // A llama's carpet lies on its back where a horse's saddle would; a horse's armour covers its body.
        place(view, ARMOR, llama ? back : body, size, armourable);
        place(view, SADDLE + "_zone", body, size, saddleable);
        place(view, ARMOR + "_zone", body, size, armourable);
        // The chest hanging on the flank: a click opens the inventory's own screen (shown in frame while there is one).
        place(view, CHEST, new float[] {shape.chestOut(), shape.chestY(), shape.chestZ()}, size, hasChest(view, animal));
        // What other mods' places hold hangs on the flank, laid out in frame as it changes.
        for (int i = 0; i < MountCompat.MAX_EXTRAS; i++) {
            place(view, EXTRA + "_" + i, hook(i), size, false);
            view.node(EXTRA + "_" + i).ifPresent(node -> node.rotateTo(0.0F, right ? 180.0F : 0.0F, 0.0F, 0.0F));
        }
        place(view, EXTRA + "_zone", body, size, true);
        // The head, for what another mod's screen writes about the animal; enabled in frame while there is something to read.
        place(view, INFO, new float[] {0.0F, shape.backTop() + 1.0F * size, -16.0F * size}, size, true);
        place(view, CART, body, size, false);
        place(view, SADDLE + ICON, body, size, false);
        place(view, ARMOR + ICON, body, size, false);
        place(view, RIDER_TAB, body, size, false);
        place(view, CART_TAB, body, size, false);
        place(view, CHEST + ICON, body, size, false);
        hooks = null;
        info = List.of();
        infoIn = 0;
        known = false;
        icy = 0;
        star = null;
        refused = 0.0F;
        java.util.Arrays.fill(ghosts, ItemStack.EMPTY);
        java.util.Arrays.fill(badges, ItemStack.EMPTY);
        java.util.Arrays.fill(lineColours, 0);
        java.util.Arrays.fill(wornItems, ItemStack.EMPTY);
        java.util.Arrays.fill(pressedAt, -1.0F);
        target = -1;
        focus = -1;
        carrying = false;
        bodyFromShape();
    }

    /** The body's box as the kind's {@link Shape} has it: a horse's body, 10 by 10 by 22 of its pixels, at the animal's size. */
    private void bodyFromShape() {
        x0 = 8.0F - shape.flankOut();
        x1 = 8.0F + shape.flankOut();
        y1 = shape.backTop();
        y0 = y1 - 11.0F * size;
        z0 = 8.0F + shape.flankZ() - 12.1F * size;
        z1 = 8.0F + shape.flankZ() + 12.1F * size;
    }

    /** {@code world} as a position in the scene: the inverse of {@link StationView#toWorld}, whose axes are square to each other. */
    private static Vector3f toScene(StationView view, Vec3 world, Vec3 origin, Vec3 ex, Vec3 ey, Vec3 ez) {
        Vec3 d = world.subtract(origin);
        return new Vector3f((float) (d.dot(ex) / ex.lengthSqr()), (float) (d.dot(ey) / ey.lengthSqr()),
                (float) (d.dot(ez) / ez.lengthSqr()));
    }

    /** The box around {@code corners} in the scene: {x0, x1, y0, y1, z0, z1}; null for none. */
    private static float[] sceneBox(StationView view, List<Vec3> corners, Vec3 origin, Vec3 ex, Vec3 ey, Vec3 ez) {
        if (corners.isEmpty()) {
            return null;
        }
        float[] box = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        for (Vec3 corner : corners) {
            Vector3f p = toScene(view, corner, origin, ex, ey, ez);
            box[0] = Math.min(box[0], p.x());
            box[1] = Math.max(box[1], p.x());
            box[2] = Math.min(box[2], p.y());
            box[3] = Math.max(box[3], p.y());
            box[4] = Math.min(box[4], p.z());
            box[5] = Math.max(box[5], p.z());
        }
        return box;
    }

    /**
     * Icy's Better Horses' places as a board: an icon for each in the open space around the horse, each with a line to where its
     * thing is on the horse (measured from its model as it draws the horse, else where
     * a horse of this size has it): the horseshoe at the front hoof, the carpet over the saddle, the Glidewing Harness's canister
     * and the medkit on the flank, the banner and the chest on the rump. The chest's box where its chest is, the cart behind the
     * rump, Icy's bond star over the neck.
     */
    private void placeIcy(StationView view, AbstractHorse animal) {
        Vec3 origin = view.toWorld(0.0F, 0.0F, 0.0F);
        Vec3 ex = view.toWorld(1.0F, 0.0F, 0.0F).subtract(origin);
        Vec3 ey = view.toWorld(0.0F, 1.0F, 0.0F).subtract(origin);
        Vec3 ez = view.toWorld(0.0F, 0.0F, 1.0F).subtract(origin);
        float[] measured = sceneBox(view, IcyHorses.bodyCorners(), origin, ex, ey, ez);
        if (measured != null) {
            x0 = measured[0];
            x1 = measured[1];
            y0 = measured[2];
            y1 = measured[3];
            z0 = measured[4];
            z1 = measured[5];
        }
        float out = right ? 1.0F : -1.0F;
        float side = right ? x1 : x0;
        float length = z1 - z0;
        float height = y1 - y0;
        float s = size;
        float[] chest = sceneBox(view, IcyHorses.chestCorners(), origin, ex, ey, ez);
        float chestZ = chest != null ? (chest[4] + chest[5]) * 0.5F : z0 + 0.8F * length;
        setAnchor(IcyHorses.Place.CHEST.ordinal(), 8.0F, y1, chestZ);
        setAnchor(IcyHorses.Place.HOOVES.ordinal(), side - out * 1.5F * s, 0.6F * s, z0 + 0.12F * length);
        setAnchor(IcyHorses.Place.MEDKIT.ordinal(), side + out * 0.2F, y0 + 0.3F * height, z0 + 0.7F * length);
        setAnchor(IcyHorses.Place.HARNESS.ordinal(), side + out * 0.2F, y0 + 0.45F * height, z0 + 0.45F * length);
        setAnchor(IcyHorses.Place.CARPET.ordinal(), side + out * 0.2F, y1 - 0.15F * height, z0 + 0.55F * length);
        setAnchor(IcyHorses.Place.BANNER.ordinal(), 8.0F, y1, z0 + 0.76F * length);
        setAnchor(SADDLE_ICON, (8.0F + side) * 0.5F, y1, z0 + 0.35F * length);
        setAnchor(ARMOR_ICON, side + out * 0.2F, y0 + 0.65F * height, z0 + 0.15F * length);
        // The icons around the horse, each in the open space next to its place, as a gear screen frames them: before the chest the
        // armour, before the front hoof the horseshoe, under the belly the harness, behind the rump the medkit and the chest (low,
        // high), over the back the saddle, the carpet and the banner. At a few depths towards the camera, floating a little,
        // turned to the camera.
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().position();
        Vector3f eye = toScene(view, camera, origin, ex, ey, ez);
        java.util.Arrays.fill(framed, null);
        float[] hoof = anchors[IcyHorses.Place.HOOVES.ordinal()];
        float[] harness = anchors[IcyHorses.Place.HARNESS.ordinal()];
        frameIcon(view, animal, IcyHorses.Place.HOOVES, out * 10.0F, hoof[1] + 6.0F * s, hoof[2] - 16.0F * s, eye, 0.0F);
        frameIcon(view, animal, IcyHorses.Place.HARNESS, out * 12.0F, y0 - 6.0F * s, harness[2] + 2.0F * s, eye, 1.1F);
        frameIcon(view, animal, IcyHorses.Place.MEDKIT, out * 8.0F, y0 + 0.15F * height, z1 + 15.0F * s, eye, 2.3F);
        frameIcon(view, animal, IcyHorses.Place.CHEST, out * 6.0F, y1 + 3.0F * s, z1 + 15.0F * s, eye, 3.4F);
        frameIcon(view, animal, IcyHorses.Place.BANNER, out * 7.0F, y1 + 13.0F * s, z1 + 5.0F * s, eye, 4.6F);
        frameIcon(view, animal, IcyHorses.Place.CARPET, out * 9.0F, y1 + 16.0F * s, z0 + 0.62F * length, eye, 5.7F);
        if (canWear(animal, EquipmentSlot.SADDLE)) {
            frameIcon(view, SADDLE + ICON, SADDLE_ICON, out * 9.0F, y1 + 13.0F * s, z0 + 0.3F * length, eye, 6.8F);
        }
        if (canWear(animal, EquipmentSlot.BODY)) {
            frameIcon(view, ARMOR + ICON, ARMOR_ICON, out * 11.0F, y0 + 0.55F * height, z0 - 15.0F * s, eye, 7.9F);
        }
        // Its screen's two tabs, as it has them beside the horse under its bond star: before the star, the rider's inventory
        // over the cart's menu.
        frameIcon(view, RIDER_TAB, RIDER_ICON, out * 2.0F, y1 + 16.0F * s, z0 - 23.0F * s, eye, 9.0F);
        frameIcon(view, CART_TAB, CART_ICON, out * 2.0F, y1 + 9.5F * s, z0 - 23.0F * s, eye, 10.1F);
        settleIcons(view, eye);
        // The chest's box, its face on the camera's side where the chest's side is; the cart behind the rump.
        float chestFace = chest != null ? (right ? chest[1] : chest[0]) : 8.0F + out * 4.5F * s;
        float chestY = chest != null ? (chest[2] + chest[3]) * 0.5F : y1 + 3.0F * s;
        float chestSize = chest != null ? Math.max(1.0F, Math.max(chest[3] - chest[2], chest[5] - chest[4]) / 8.0F) : s;
        // Its chest on the back is its breeds' own; another kind's chest (a donkey's) stays on the flank, where the game has it.
        if (IcyHorses.isBreed(animal.getType())) {
            moveTo(view, CHEST, chestFace - out * 1.5F * chestSize, chestY, chestZ, chestSize);
        }
        moveTo(view, CART, 8.0F, y0 + 0.5F * height, z1 + 6.0F * s, s);
        moveTo(view, INFO, 8.0F + out * 1.0F * s, y1 + 17.0F * s, z0 - 16.0F * s, 0.6F * s);
    }

    /** {@link #frameIcon(StationView, String, int, float, float, float, Vector3f, float)} for one of Icy's places this horse has. */
    private void frameIcon(StationView view, AbstractHorse animal, IcyHorses.Place place, float outward, float y, float z, Vector3f eye,
            float phase) {
        if (place.ordinal() < icy && !IcyHorses.samples(animal, place).isEmpty()) {
            frameIcon(view, EXTRA + "_" + place.ordinal(), place.ordinal(), outward, y, z, eye, phase);
        }
    }

    /**
     * Puts the board's icon {@code board} (node {@code id}) at {@code (outward, y, z)}: {@code outward} out from the flank on the
     * camera's side, floating gently with its own {@code phase}. {@link #settleIcons} moves it there once all are placed.
     */
    private void frameIcon(StationView view, String id, int board, float outward, float y, float z, Vector3f eye, float phase) {
        float[] icon = icons[board];
        icon[0] = (right ? x1 : x0) + outward * size;
        icon[1] = y;
        icon[2] = z;
        framed[board] = id;
        phases[board] = phase;
    }

    /**
     * Floats the framed icons, keeps them apart on screen and off the hotbar, then moves their nodes there, each turned about the
     * vertical to face {@code eye}. Their places are fixed offsets round the body: on a small breed, or seen from the front or
     * from above, two of them can come onto the same spot of the screen (the armour's over the horseshoe's, owner 2026-12-14).
     */
    private void settleIcons(StationView view, Vector3f eye) {
        for (int board = 0; board < BOARD; board++) {
            if (framed[board] != null) {
                icons[board][1] += ICON_FLOAT * size * (float) Math.sin(age * 1.3F + phases[board]);
            }
        }
        for (int pass = 0; pass < 4; pass++) {
            spread(view, eye);
            // Drawn over everything, an icon must keep off the hotbar and the station's stacks over it (a low camera from the saddle).
            for (int board = 0; board < BOARD; board++) {
                if (framed[board] != null) {
                    icons[board][1] += hotbarLift(view, icons[board]);
                }
            }
        }
        for (int board = 0; board < BOARD; board++) {
            String id = framed[board];
            if (id == null) {
                continue;
            }
            float[] icon = icons[board];
            moveTo(view, id, icon[0], icon[1], icon[2], size * ICON_SCALE);
            // The scene turns it a quarter round to face the -x side, and half round more on the right; from there towards the eye.
            float dx = eye.x() - icon[0];
            float dz = eye.z() - icon[2];
            float turn = (float) Math.toDegrees(right ? Math.atan2(-dz, dx) : Math.atan2(dz, -dx));
            view.node(id).ifPresent(node -> node.rotateTo(0.0F, (right ? 180.0F : 0.0F) + turn, 0.0F, 0.0F));
            if (board == IcyHorses.Place.CHEST.ordinal()) {
                // The chest's icon has a twin over it that opens the storage while the chest holds things (frame).
                moveTo(view, CHEST + ICON, icon[0], icon[1], icon[2], size * ICON_SCALE);
                view.node(CHEST + ICON).ifPresent(node -> node.rotateTo(0.0F, (right ? 180.0F : 0.0F) + turn, 0.0F, 0.0F));
            }
        }
    }

    /**
     * One pass pushing apart, half each, every two framed icons whose rings come closer on screen (as the last frame was drawn)
     * than {@link #SPREAD} ring widths. They move in the plane facing the camera, so only where they show changes; their lines
     * still end on their places.
     */
    private void spread(StationView view, Vector3f eye) {
        float middle = DISC_MIDDLE * size * ICON_SCALE;
        float radius = (DISC_RADIUS + 0.6F) * size * ICON_SCALE;
        float[][] screen = new float[BOARD][];
        // Per icon: its centre on screen, its ring's radius there, the horizontal across the view, the screen motion of a step
        // along it and of a step up.
        float[][] step = new float[BOARD][];
        for (int board = 0; board < BOARD; board++) {
            if (framed[board] == null) {
                continue;
            }
            float[] icon = icons[board];
            float centre = icon[1] + middle;
            float vx = icon[0] - eye.x();
            float vz = icon[2] - eye.z();
            float length = (float) Math.sqrt(vx * vx + vz * vz);
            if (length < 0.001F) {
                continue;
            }
            float hx = vz / length;
            float hz = -vx / length;
            java.util.Optional<org.joml.Vector2f> at = DiegesisClient.toScreen(view.toWorld(icon[0], centre, icon[2]));
            java.util.Optional<org.joml.Vector2f> across = DiegesisClient.toScreen(view.toWorld(icon[0] + hx, centre, icon[2] + hz));
            java.util.Optional<org.joml.Vector2f> up = DiegesisClient.toScreen(view.toWorld(icon[0], centre + 1.0F, icon[2]));
            if (at.isEmpty() || across.isEmpty() || up.isEmpty()) {
                continue;
            }
            float upX = up.get().x() - at.get().x();
            float upY = up.get().y() - at.get().y();
            screen[board] = new float[] {at.get().x(), at.get().y(), radius * (float) Math.sqrt(upX * upX + upY * upY)};
            step[board] = new float[] {hx, hz, across.get().x() - at.get().x(), across.get().y() - at.get().y(), upX, upY};
        }
        for (int a = 0; a < BOARD; a++) {
            for (int b = a + 1; b < BOARD && screen[a] != null; b++) {
                if (screen[b] == null) {
                    continue;
                }
                float need = SPREAD * (screen[a][2] + screen[b][2]);
                float dx = screen[a][0] - screen[b][0];
                float dy = screen[a][1] - screen[b][1];
                float apart = (float) Math.sqrt(dx * dx + dy * dy);
                if (apart >= need) {
                    continue;
                }
                // On the same spot, the higher of the two goes up.
                float ux = apart < 0.5F ? 0.0F : dx / apart;
                float uy = apart < 0.5F ? (icons[a][1] >= icons[b][1] ? -1.0F : 1.0F) : dy / apart;
                float push = (need - apart) * 0.5F;
                nudge(a, screen[a], step[a], ux * push, uy * push);
                nudge(b, screen[b], step[b], -ux * push, -uy * push);
            }
        }
    }

    /** Moves the icon {@code board} by {@code (sx, sy)} GUI pixels on screen, in the plane facing the camera. */
    private void nudge(int board, float[] screen, float[] step, float sx, float sy) {
        float det = step[2] * step[5] - step[4] * step[3];
        if (Math.abs(det) < 1.0E-6F) {
            return;
        }
        float along = (sx * step[5] - step[4] * sy) / det;
        float rise = (step[2] * sy - step[3] * sx) / det;
        float[] icon = icons[board];
        icon[0] += along * step[0];
        icon[2] += along * step[1];
        icon[1] += rise;
        screen[0] += sx;
        screen[1] += sy;
    }

    /**
     * How far up an icon at {@code icon} (scene pixels) must go for its ring to stay above the band at the bottom of the screen
     * where the hotbar and the station's stacks are, as the last frame was drawn; 0 when it is clear of it.
     */
    private float hotbarLift(StationView view, float[] icon) {
        float radius = (DISC_RADIUS + 0.6F) * size * ICON_SCALE;
        float foot = icon[1] + DISC_MIDDLE * size * ICON_SCALE - radius;
        java.util.Optional<org.joml.Vector2f> low = DiegesisClient.toScreen(
                view.toWorld(icon[0], foot, icon[2]));
        java.util.Optional<org.joml.Vector2f> high = DiegesisClient.toScreen(
                view.toWorld(icon[0], foot + 1.0F, icon[2]));
        if (low.isEmpty() || high.isEmpty()) {
            return 0.0F;
        }
        com.mojang.blaze3d.platform.Window window = Minecraft.getInstance().getWindow();
        float perPixel = low.get().y() - high.get().y();
        float over = low.get().y() - (window.getGuiScaledHeight() - HOTBAR_BAND);
        float across = Math.abs(low.get().x() - window.getGuiScaledWidth() * 0.5F) - perPixel * radius;
        return over <= 0.0F || perPixel < 0.01F || across > HOTBAR_HALF ? 0.0F : over / perPixel;
    }

    private void setAnchor(int board, float x, float y, float z) {
        float[] at = anchors[board];
        at[0] = x;
        at[1] = y;
        at[2] = z;
    }

    /** Moves node {@code id} to the scene position {@code (x, y, z)} at {@code scale}, at once. */
    private static void moveTo(StationView view, String id, float x, float y, float z, float scale) {
        view.node(id).ifPresent(node -> {
            Vector3fc rest = node.definition().transform().pos();
            node.moveTo(x - rest.x(), y - rest.y(), z - rest.z(), 0.0F);
            node.scaleTo(scale, 0.0F);
        });
    }

    /**
     * Where the {@code k}th hung thing hangs: low on the flank, from the middle forward and clear of a chest, facing the camera;
     * past {@link #HOOKS_PER_ROW} a second row above.
     */
    private float[] hook(int k) {
        float first = Math.min(shape.flankZ() - 2.5F * size, shape.chestZ() - 4.0F * size - 1.5F);
        int row = k / HOOKS_PER_ROW;
        return new float[] {shape.flankOut() + 0.3F, shape.flankY() - 3.5F + 5.0F * size * row,
                first - 3.5F * size * (k % HOOKS_PER_ROW)};
    }

    /** Whether the animal carries a chest the station opens: the game's (a donkey's, a mule's, a llama's) or Icy's storage. */
    private static boolean hasChest(StationView view, AbstractHorse animal) {
        if (animal instanceof AbstractChestedHorse chested && chested.hasChest()) {
            return true;
        }
        AbstractContainerMenu handle = view.menu() == null ? null : view.menu().handle();
        return handle != null && IcyHorses.hasStorage(handle);
    }

    /**
     * Moves a place from where the scene file has it to {@code at} on this animal ({@code x} out from the middle line on the
     * camera's side, {@code y} up, {@code z} along), sized to its body, and keeps it only where the animal uses it.
     */
    private void place(StationView view, String id, float[] at, float size, boolean used) {
        view.node(id).ifPresent(node -> {
            Vector3fc rest = node.definition().transform().pos();
            float x = right ? 8.0F + at[0] : 8.0F - at[0];
            node.moveTo(x - rest.x(), at[1] - rest.y(), 8.0F + at[2] - rest.z(), 0.0F);
            node.scaleTo(size, 0.0F);
            node.setVisible(used);
            node.setEnabled(used);
        });
    }

    @Override
    public void frame(StationView view, float dt) {
        AbstractHorse animal = animal(view);
        if (animal == null) {
            return;
        }
        age += dt;
        refused = Math.max(0.0F, refused - dt);
        AbstractContainerMenu menu = view.menu() == null ? null : view.menu().handle();
        int icyNow = menu == null ? 0 : IcyHorses.places(menu).size();
        if (icyNow != icy) {
            icy = icyNow;
            hooks = null;
            if (icy > 0) {
                // Its tabs' own tooltips, with its keys.
                view.node(RIDER_TAB).ifPresent(node -> node.setTooltip(IcyHorses.riderTabTip()));
                view.node(CART_TAB).ifPresent(node -> node.setTooltip(IcyHorses.cartTabTip()));
            }
        }
        if (icy > 0) {
            placeIcy(view, animal);
        }
        preview(view, animal);
        boolean saddled = animal.isSaddled();
        // A llama's carpet is its body armour here.
        boolean dressed = animal.isWearingBodyArmor();
        if (known && view.isFocused()) {
            if (saddled && !wasSaddled) {
                // The game put the saddle on the model just now (its sound is the server's): it drops onto the back from where
                // the hand let it go.
                view.playEntityGesture(gesture(animal, right == SADDLE_FROM_PLUS_ON_RIGHT ? "saddle_on_plus" : "saddle_on_minus"));
            } else if (!saddled && wasSaddled) {
                view.playEntityGesture(gesture(animal, "unburdened"));
                StationHands.play(view, SoundEvents.ARMOR_EQUIP_LEATHER.value(), SADDLE, 0.6F, 0.9F);
            }
            if (dressed && !wasDressed) {
                view.playEntityGesture(gesture(animal, "armor_on"));
            } else if (!dressed && wasDressed) {
                view.playEntityGesture(gesture(animal, "unburdened"));
                StationHands.play(view, animal instanceof Llama ? SoundEvents.WOOL_BREAK : SoundEvents.ARMOR_EQUIP_IRON.value(), ARMOR, 0.6F,
                        0.9F);
            }
        }
        List<Integer> added = added(view);
        AbstractContainerMenu handle = view.menu() == null ? null : view.menu().handle();
        layOut(view, handle, added);
        boolean chest = hasChest(view, animal);
        view.node(CHEST).ifPresent(node -> {
            node.setVisible(chest);
            node.setEnabled(chest);
        });
        if (--infoIn <= 0) {
            infoIn = INFO_EVERY;
            List<Component> read = handle == null ? List.of() : IcyHorses.info(handle, animal);
            // Its bond star, as its screen shows it beside the horse: gold from 100, silver from 40, bronze below.
            int bond = read.isEmpty() ? -1 : IcyHorses.bond(animal);
            star = bond < 0 ? null : bond >= 100 ? IcyHorses.STAR_GOLD : bond >= 40 ? IcyHorses.STAR_SILVER : IcyHorses.STAR_BRONZE;
            if (!read.equals(info)) {
                info = read;
                MutableComponent text = Component.empty();
                for (int i = 0; i < read.size(); i++) {
                    text.append(i == 0 ? Component.empty() : Component.literal("\n")).append(read.get(i));
                }
                view.node(INFO).ifPresent(node -> node.setTooltip(read.isEmpty() ? null : text));
            }
        }
        boolean reads = !info.isEmpty() && (handle == null || handle.getCarried().isEmpty());
        view.node(INFO).ifPresent(node -> node.setEnabled(reads));
        for (int i = 0; i < MountCompat.MAX_EXTRAS; i++) {
            boolean hung = handle != null && i < added.size() && handle.getSlot(added.get(i)).hasItem();
            if (known && view.isFocused() && hung != wasHung[i]) {
                // Tied on or untied: a soft strap's sound where it hangs (the other mod's own sound, if any, is the server's).
                StationHands.play(view, SoundEvents.ARMOR_EQUIP_LEATHER.value(), EXTRA + "_" + i, 0.45F, hung ? 1.15F : 0.95F);
            }
            wasHung[i] = hung;
        }
        wasSaddled = saddled;
        wasDressed = dressed;
        known = true;
    }

    /**
     * Hangs what the places hold side by side, in their order and without gaps: one put on or taken off moves the others along.
     */
    private void layOut(StationView view, AbstractContainerMenu handle, List<Integer> added) {
        List<Integer> hung = new ArrayList<>();
        // Icy's Better Horses' places stand where its things are on the horse ({@link #placeIcy}); the others hang in a row.
        for (int i = icy; i < added.size(); i++) {
            if (handle != null && handle.getSlot(added.get(i)).isActive() && handle.getSlot(added.get(i)).hasItem()) {
                hung.add(i);
            }
        }
        if (hung.equals(hooks)) {
            return;
        }
        float seconds = hooks == null ? 0.0F : HOOK_SHIFT;
        hooks = hung;
        for (int k = 0; k < hung.size(); k++) {
            float[] at = hook(k);
            view.node(EXTRA + "_" + hung.get(k)).ifPresent(node -> {
                Vector3fc rest = node.definition().transform().pos();
                float x = right ? 8.0F + at[0] : 8.0F - at[0];
                node.moveTo(x - rest.x(), at[1] - rest.y(), 8.0F + at[2] - rest.z(), seconds);
            });
        }
    }

    @Override
    public void onEvent(StationView view, SceneEvent event) {
        if (!(event instanceof SceneEvent.Click click) || view.menu() == null) {
            return;
        }
        AbstractHorse animal = animal(view);
        LocalPlayer player = Minecraft.getInstance().player;
        AbstractContainerMenu handle = view.menu().handle();
        if (animal == null || player == null || handle == null) {
            return;
        }
        String node = click.node();
        if (CHEST.equals(node) || (CHEST + ICON).equals(node)) {
            // The chest on the body, or its icon while the storage holds things: the storage, on the game's screen (Icy's).
            StationHands.play(view, SoundEvents.ARMOR_EQUIP_LEATHER.value(), CHEST, 0.5F, 1.2F);
            view.menu().showScreen(menu -> menu instanceof HorseInventoryMenu horseMenu
                    ? new HorseInventoryScreen(horseMenu, player.getInventory(), animal, animal.getInventoryColumns()) : null);
        } else if (CART.equals(node)) {
            if (IcyHorses.openCart(animal)) {
                StationHands.play(view, SoundEvents.WOODEN_TRAPDOOR_OPEN, CART, 0.5F, 1.0F);
            }
        } else if (RIDER_TAB.equals(node) && handle.getCarried().isEmpty()) {
            // Icy's rider tab: the player's own inventory, as from its screen.
            pressedAt[RIDER_ICON] = age;
            openRider(view, animal, player);
        } else if (CART_TAB.equals(node) && handle.getCarried().isEmpty()) {
            // Icy's cart tab: the hitched cart's menu.
            pressedAt[CART_ICON] = age;
            if (IcyHorses.openCart(animal)) {
                clickSound();
            }
        } else if ((SADDLE.equals(node) || (SADDLE + ICON).equals(node)) && handle.getCarried().isEmpty()
                && IcyHorses.saddleLocked(handle)) {
            // Icy's: the saddle stays while a cart is hitched to it; its own words, as its screen says them.
            refuse(view, node, "message.icys-better-horses.saddle_cart_attached");
        } else if ((ARMOR.equals(node) || (ARMOR + ICON).equals(node)) && handle.getCarried().isEmpty() && handle.getSlot(1).hasItem()
                && !handle.getSlot(1).mayPickup(player)) {
            // Armour that does not come off (Icy's enchanted barding, a curse): the horse shakes it, the armour stays.
            refuse(view, node, null);
        } else if (icy > IcyHorses.Place.HARNESS.ordinal() && (EXTRA + "_" + IcyHorses.Place.HARNESS.ordinal()).equals(node)
                && handle.getCarried().isEmpty() && IcyHorses.lock(handle, IcyHorses.Place.HARNESS) == IcyHorses.Lock.CART) {
            // The hitched cart's icon: its menu, as Icy's cart tab opens it.
            if (IcyHorses.openCart(animal)) {
                StationHands.play(view, SoundEvents.WOODEN_TRAPDOOR_OPEN, node, 0.5F, 1.0F);
            }
        }
    }

    @Override
    public boolean onItemClick(StationView view, String node, ItemStack stack, int button, boolean shift) {
        // A thing for one of Icy's places that waits for something (its upgraded saddle, armour under the banner): refused, and
        // what it waits for blinks at the place's icon. What goes on now is put on as any place's click.
        AbstractHorse animal = animal(view);
        AbstractContainerMenu handle = view.menu() == null ? null : view.menu().handle();
        if (animal == null || handle == null) {
            return false;
        }
        if ((SADDLE + ICON).equals(node) || (ARMOR + ICON).equals(node)) {
            // Brought to the saddle's or the armour's icon: on if its slot takes it, else refused there.
            int slot = node.startsWith(SADDLE) ? 0 : 1;
            if (fitsSlot(handle, slot, stack)) {
                return false;
            }
            refuse(view, node, null);
            return true;
        }
        int icon = iconIndex(node);
        if (icon >= 0) {
            // Brought to an icon of the board: on if the place takes it, else refused there.
            net.minecraft.world.inventory.Slot slot = handle.getSlot(added(view).get(icon));
            if (slot.isActive() && slot.mayPlace(stack)) {
                return false;
            }
            IcyHorses.Place place = IcyHorses.Place.values()[icon];
            refuse(view, node, IcyHorses.belongs(animal, place, stack) ? refusal(IcyHorses.lock(handle, place)) : null);
            return true;
        }
        if (!(EXTRA + "_zone").equals(node) || fitsSlot(handle, 0, stack)
                || fitsSlot(handle, 1, stack)) {
            return false;
        }
        List<Integer> added = added(view);
        // The first place that takes it now: the zone's own choice would be the first empty place, whether it takes it or not.
        for (int menuSlot : added) {
            net.minecraft.world.inventory.Slot slot = handle.getSlot(menuSlot);
            if (slot.isActive() && !slot.hasItem() && slot.mayPlace(stack)) {
                view.menu().click(menuSlot, 0, net.minecraft.world.inventory.ClickType.PICKUP);
                return true;
            }
        }
        if (icy == 0) {
            return false;
        }
        String waiting = null;
        IcyHorses.Lock lock = IcyHorses.Lock.NONE;
        for (int i = 0; i < Math.min(icy, added.size()); i++) {
            net.minecraft.world.inventory.Slot slot = handle.getSlot(added.get(i));
            IcyHorses.Place place = IcyHorses.Place.values()[i];
            if (slot.hasItem() || !IcyHorses.belongs(animal, place, stack)) {
                continue;
            }
            if (slot.isActive() && slot.mayPlace(stack)) {
                return false;
            }
            waiting = EXTRA + "_" + i;
            lock = IcyHorses.lock(handle, place);
        }
        if (waiting == null) {
            return false;
        }
        refuse(view, waiting, refusal(lock));
        return true;
    }

    /** Which of Icy's places node {@code node} is the icon of; -1 for none. */
    private int iconIndex(String node) {
        if (!node.startsWith(EXTRA + "_") || node.equals(EXTRA + "_zone")) {
            return -1;
        }
        try {
            int index = Integer.parseInt(node.substring(EXTRA.length() + 1));
            return index < icy ? index : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** Icy's own message for a place that waits for something; none for its upgraded saddle, whose icon shows it. */
    private static String refusal(IcyHorses.Lock lock) {
        return lock == IcyHorses.Lock.ARMOUR ? "message.icys-better-horses.banner_needs_armor"
                : lock == IcyHorses.Lock.CART ? "message.icys-better-horses.cart_chest_locked" : null;
    }

    @Override
    public boolean onKey(StationView view, int keyCode, int scanCode, int modifiers) {
        AbstractHorse animal = animal(view);
        LocalPlayer player = Minecraft.getInstance().player;
        if (animal == null || player == null || view.menu() == null || icy == 0) {
            return false;
        }
        if (IcyHorses.cartKey(keyCode, scanCode)) {
            // Icy's cart key: the hitched cart's menu, as its cart tab opens it.
            return IcyHorses.openCart(animal);
        }
        if (IcyHorses.riderKey(keyCode, scanCode)) {
            openRider(view, animal, player);
            return true;
        }
        return false;
    }

    /**
     * Icy's rider tab and key: the horse's inventory closes and the player's opens, as from its screen; its tab and key there
     * come back to the horse, at the station.
     */
    private static void openRider(StationView view, AbstractHorse animal, LocalPlayer player) {
        view.menu().showScreen(menu -> menu instanceof HorseInventoryMenu horseMenu
                ? new HorseInventoryScreen(horseMenu, player.getInventory(), animal, animal.getInventoryColumns()) : null);
        player.closeContainer();
        Minecraft.getInstance().setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(player));
        clickSound();
    }

    private static void clickSound() {
        Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    /**
     * A place refuses: it shakes, the horse snorts, what it waits for blinks; with Icy's own words for it where its screen has
     * some ({@code message}, as it sends them).
     */
    private void refuse(StationView view, String node, String message) {
        refused = REFUSED_FOR;
        view.node(node).ifPresent(shaken -> shaken.shake(0.6F, 0.35F));
        StationHands.play(view, SoundEvents.HORSE_BREATHE, node, 0.8F, 0.8F);
        LocalPlayer player = Minecraft.getInstance().player;
        if (message != null && player != null) {
            player.displayClientMessage(Component.translatable(message), false);
        }
    }

    @Override
    public void onClose(StationView view) {
        MountPreview.clear();
        IcyHorses.working(null);
    }

    /**
     * What the hand carries over the animal: a saddle, armour or carpet it would take is shown on it see-through; the places for
     * taking off are out of the cursor's way meanwhile, unless the carried thing swaps with what is there (as vanilla's click does).
     */
    private void preview(StationView view, AbstractHorse animal) {
        MenuAccess menu = view.menu();
        AbstractContainerMenu handle = menu == null ? null : menu.handle();
        ItemStack carried = handle == null ? ItemStack.EMPTY : handle.getCarried();
        if (handle != null && carried.isEmpty() && view.trackedHand().isPresent()) {
            // Tracked hands (VR) have no cursor: what a fist took out of the inventory is carried to the animal, the one that
            // fits first.
            for (InteractionHand hand : InteractionHand.values()) {
                ItemStack fist = view.inFist(hand);
                if (!fist.isEmpty() && (carried.isEmpty() || !fits(handle, carried) && fits(handle, fist))) {
                    carried = fist;
                }
            }
        }
        ItemStack shown = ItemStack.EMPTY;
        if (handle != null && MountPreview.previewed(carried)) {
            for (int slot = 0; slot < 2; slot++) {
                if (handle.getSlot(slot).isActive() && !handle.getSlot(slot).hasItem() && handle.getSlot(slot).mayPlace(carried)) {
                    shown = carried;
                }
            }
        }
        MountPreview.show(view.isFocused() ? animal : null, shown);
        for (int slot = 0; slot < 2; slot++) {
            boolean active = handle != null && handle.getSlot(slot).isActive();
            boolean swaps = active && handle.getSlot(slot).hasItem() && handle.getSlot(slot).mayPlace(carried);
            boolean takes = active && (carried.isEmpty() || swaps);
            view.node(slot == 0 ? SADDLE : ARMOR).ifPresent(node -> node.setEnabled(takes));
            // Both zones cover the whole body: only the one whose slot takes what the hand carries is there for the click, or
            // the saddle's would catch armour carried to an unsaddled horse and refuse it.
            boolean fits = active && !carried.isEmpty() && handle.getSlot(slot).mayPlace(carried);
            view.node((slot == 0 ? SADDLE : ARMOR) + "_zone").ifPresent(node -> node.setEnabled(fits));
        }
        // Other mods' places: what they hold hangs on the flank and is taken off by a click; what fits them goes on by a click on
        // the body, unless the saddle's or the armour's zone takes it.
        List<Integer> added = handle == null ? List.of() : added(view);
        // What the board answers to: the carried thing; with an empty hand, the stack the cursor is over in the inventory, so the
        // place it goes to stands out before it is picked up. A thing that goes nowhere changes nothing.
        ItemStack thing = carried.isEmpty() && icy > 0 && handle != null ? pointed(view) : carried;
        boolean worn = handle != null && !thing.isEmpty() && (fitsSlot(handle, 0, thing) || fitsSlot(handle, 1, thing));
        boolean tiesOn = false;
        target = -1;
        java.util.Arrays.fill(onBoard, false);
        ItemStack fullChest = ItemStack.EMPTY;
        for (int i = 0; i < MountCompat.MAX_EXTRAS; i++) {
            net.minecraft.world.inventory.Slot slot = i < added.size() ? handle.getSlot(added.get(i)) : null;
            boolean active = slot != null && slot.isActive();
            boolean hung = active && slot.hasItem();
            boolean takes = hung && (carried.isEmpty() || slot.mayPlace(carried));
            boolean visible = hung;
            ghosts[i] = ItemStack.EMPTY;
            badges[i] = ItemStack.EMPTY;
            wornItems[i] = hung ? slot.getItem() : ItemStack.EMPTY;
            if (i < icy) {
                // Icy's places are a board over the back: every place this horse has shows its icon, what it holds as it is,
                // an empty one what goes there see-through (red while it waits for something, which shows small beside it).
                IcyHorses.Place place = IcyHorses.Place.values()[i];
                List<ItemStack> samples = IcyHorses.samples(animal, place);
                IcyHorses.Lock lock = IcyHorses.lock(handle, place);
                boolean locked = lock != IcyHorses.Lock.NONE;
                boolean goes = !worn && !thing.isEmpty() && slot != null && !slot.hasItem()
                        && IcyHorses.belongs(animal, place, thing);
                visible = !samples.isEmpty();
                if (visible && !hung && slot != null && !slot.hasItem()) {
                    ghosts[i] = goes ? thing.copyWithCount(1)
                            : samples.get((int) (age / 1.5F) % samples.size());
                    ghostColours[i] = goes ? (locked ? GHOST_LOCKED : GHOST) : (locked ? GHOST_IDLE_LOCKED : GHOST_IDLE);
                }
                if (visible && locked && (goes || refused > 0.0F)) {
                    badges[i] = lock == IcyHorses.Lock.UPGRADED_SADDLE ? IcyHorses.upgradedSaddle()
                            : lock == IcyHorses.Lock.ARMOUR ? new ItemStack(net.minecraft.world.item.Items.IRON_HORSE_ARMOR)
                            : IcyHorses.cartItem();
                }
                if (goes) {
                    target = i;
                    tiesOn |= !carried.isEmpty();
                }
                // The chest comes off its icon as any place's thing while its storage is empty (or it is an ender chest). With things
                // in the storage it stays, and its icon opens the storage instead (its twin, chest_icon): taking it off spills them
                // on the ground, which Icy's own screen does on a click.
                if (place == IcyHorses.Place.CHEST && hung && IcyHorses.chestSpills(handle, slot.getItem())) {
                    takes = false;
                    fullChest = slot.getItem();
                }
                onBoard[i] = visible;
                this.hung[i] = hung;
                this.locked[i] = locked;
                // Over an empty icon: what goes there, or what it waits for, in the words of Icy's own items and messages.
                boolean empty = visible && !hung;
                ItemStack tip = !empty ? ItemStack.EMPTY : lock == IcyHorses.Lock.UPGRADED_SADDLE ? badges[i] : samples.get(0);
                String refusal = refusal(lock);
                Component text = empty && refusal != null ? Component.translatable(refusal) : null;
                view.node(EXTRA + "_" + i).ifPresent(node -> {
                    node.setTooltipItem(text == null ? tip : ItemStack.EMPTY);
                    node.setTooltip(text);
                });
                takes |= empty;
            }
            boolean seen = visible;
            boolean enabled = takes;
            view.node(EXTRA + "_" + i).ifPresent(node -> {
                node.setVisible(seen);
                node.setEnabled(enabled);
            });
            tiesOn |= active && !carried.isEmpty() && !slot.hasItem() && slot.mayPlace(carried);
        }
        boolean chestFull = !fullChest.isEmpty();
        boolean chestOpens = chestFull && carried.isEmpty();
        ItemStack chestTip = fullChest;
        view.node(CHEST + ICON).ifPresent(node -> {
            node.setVisible(chestFull);
            node.setEnabled(chestOpens);
            node.setTooltipItem(chestTip);
        });
        // The saddle's and the armour's icons on Icy's board, as its screen has their slots beside its gear.
        LocalPlayer player = Minecraft.getInstance().player;
        for (int slot = 0; slot < 2; slot++) {
            int board = slot == 0 ? SADDLE_ICON : ARMOR_ICON;
            boolean has = icy > 0 && handle != null && player != null
                    && canWear(animal, slot == 0 ? EquipmentSlot.SADDLE : EquipmentSlot.BODY);
            ghosts[board] = ItemStack.EMPTY;
            badges[board] = ItemStack.EMPTY;
            wornItems[board] = ItemStack.EMPTY;
            ItemStack tip = ItemStack.EMPTY;
            if (has) {
                net.minecraft.world.inventory.Slot menuSlot = handle.getSlot(slot);
                boolean hung = menuSlot.hasItem();
                // The saddle stays while a cart is hitched to it; armour that does not come off (Icy's enchanted barding).
                boolean locked = slot == 0 ? IcyHorses.saddleLocked(handle) : hung && !menuSlot.mayPickup(player);
                boolean goes = !thing.isEmpty() && menuSlot.isActive() && !hung && menuSlot.mayPlace(thing);
                List<ItemStack> samples = samples(menuSlot, slot == 0 ? SADDLES : ARMOURS);
                if (!hung && (goes || !samples.isEmpty())) {
                    ghosts[board] = goes ? thing.copyWithCount(1) : samples.get((int) (age / 1.5F) % samples.size());
                    ghostColours[board] = goes ? GHOST : GHOST_IDLE;
                    tip = goes && !carried.isEmpty() ? ItemStack.EMPTY : samples.isEmpty() ? ItemStack.EMPTY : samples.get(0);
                }
                if (locked && slot == 0 && refused > 0.0F) {
                    badges[board] = IcyHorses.cartItem();
                }
                if (goes) {
                    target = board;
                }
                wornItems[board] = hung ? menuSlot.getItem() : ItemStack.EMPTY;
                onBoard[board] = true;
                this.hung[board] = hung;
                this.locked[board] = locked;
            }
            ItemStack tipNow = tip;
            view.node((slot == 0 ? SADDLE : ARMOR) + ICON).ifPresent(node -> {
                node.setVisible(has);
                node.setEnabled(has);
                node.setTooltipItem(tipNow);
            });
        }
        // The icon that stands out: where the thing goes, else the one under the cursor (its line and its place on the body).
        int now = target >= 0 ? target : carried.isEmpty() ? hoveredIcon(view) : -1;
        if (now != focus) {
            focus = now;
            focusAt = age;
        }
        carrying = !carried.isEmpty();
        boolean answering = target >= 0;
        for (int board = 0; board < PLACES; board++) {
            lineColours[board] = !onBoard[board] ? 0 : lineColour(hung[board], locked[board], board == focus, focus < 0 ? 0 : answering ? 2 : 1);
        }
        // Icy's tabs, as its screen has them: the rider's inventory always, the cart's menu while a cart is hitched.
        boolean riderTab = icy > 0 && handle != null;
        boolean cartTab = riderTab && IcyHorses.hasCart(animal);
        boolean handFree = carried.isEmpty();
        view.node(RIDER_TAB).ifPresent(node -> {
            node.setVisible(riderTab);
            node.setEnabled(riderTab && handFree);
        });
        view.node(CART_TAB).ifPresent(node -> {
            node.setVisible(cartTab);
            node.setEnabled(cartTab && handFree);
        });
        tabOver[RIDER_ICON] = riderTab && handFree && view.node(RIDER_TAB).map(node -> node.isHovered()).orElse(false);
        tabOver[CART_ICON] = cartTab && handFree && view.node(CART_TAB).map(node -> node.isHovered()).orElse(false);
        if (icy > IcyHorses.Place.CARPET.ordinal() && handle != null) {
            // Icy's carpet covers the saddle: a click on the back takes the carpet first.
            boolean carpet = handle.getSlot(added.get(IcyHorses.Place.CARPET.ordinal())).isActive()
                    && handle.getSlot(added.get(IcyHorses.Place.CARPET.ordinal())).hasItem();
            if (carpet && carried.isEmpty()) {
                view.node(SADDLE).ifPresent(node -> node.setEnabled(false));
            }
        }
        boolean cart = icy > 0 && IcyHorses.hasCart(animal) && carried.isEmpty();
        view.node(CART).ifPresent(node -> node.setEnabled(cart));
        boolean zone = tiesOn && !worn;
        view.node(EXTRA + "_zone").ifPresent(node -> node.setEnabled(zone));
    }

    /**
     * A board line's colour: gold to what is on, faint white to an empty place, red to one that waits for something; the icon in
     * focus bright, and the rest faint while it is there ({@code dim} 1: the cursor is over an icon; 2: a thing goes there).
     */
    private static int lineColour(boolean hung, boolean locked, boolean focused, int dim) {
        int rgb = hung ? WORN_RGB : locked ? LOCKED_RGB : 0xFFFFFF;
        int alpha = focused ? 0xE6 : dim == 2 ? 0x40 : dim == 1 ? 0x66 : hung ? 0xB3 : locked ? 0xD9 : 0x99;
        return alpha << 24 | rgb;
    }

    /**
     * The stack the cursor is over in the station's inventory, empty while it is over the animal or the board (whose slots show
     * what the animal holds, not something to bring).
     */
    private static ItemStack pointed(StationView view) {
        for (String id : SLOT_NODES) {
            if (view.node(id).map(node -> node.isVisible() && node.isHovered()).orElse(false)) {
                return ItemStack.EMPTY;
            }
        }
        return DiegesisClient.hoveredStack();
    }

    /** The place of the board whose icon is under the cursor; -1 for none. */
    private int hoveredIcon(StationView view) {
        for (int board = 0; board < PLACES; board++) {
            if (board >= icy && board < MountCompat.MAX_EXTRAS || !onBoard[board]) {
                continue;
            }
            String id = board < MountCompat.MAX_EXTRAS ? EXTRA + "_" + board : board == SADDLE_ICON ? SADDLE + ICON : ARMOR + ICON;
            if (view.node(id).map(node -> node.isHovered()).orElse(false)) {
                return board;
            }
            if (board == IcyHorses.Place.CHEST.ordinal() && view.node(CHEST + ICON).map(node -> node.isHovered()).orElse(false)) {
                return board;
            }
        }
        return -1;
    }

    /** What the saddle's and the armour's icons show while empty: those of {@code candidates} the slot takes, one at a time. */
    private static final List<ItemStack> SADDLES = List.of(new ItemStack(net.minecraft.world.item.Items.SADDLE));
    private static final List<ItemStack> ARMOURS = List.of(new ItemStack(net.minecraft.world.item.Items.IRON_HORSE_ARMOR),
            new ItemStack(net.minecraft.world.item.Items.DIAMOND_HORSE_ARMOR), new ItemStack(net.minecraft.world.item.Items.WHITE_CARPET));

    private static List<ItemStack> samples(net.minecraft.world.inventory.Slot slot, List<ItemStack> candidates) {
        List<ItemStack> fit = new java.util.ArrayList<>();
        ItemStack upgraded = slot.index == 0 ? IcyHorses.upgradedSaddle() : ItemStack.EMPTY;
        if (!upgraded.isEmpty() && slot.mayPlace(upgraded)) {
            fit.add(upgraded);
        }
        for (ItemStack stack : candidates) {
            if (slot.mayPlace(stack)) {
                fit.add(stack);
            }
        }
        return fit;
    }

    /** The colour of what a locked place waits for: a slow breath, a quick blink right after a refusal. */
    private int needColour() {
        float wave = refused > 0.0F ? 0.5F + 0.5F * (float) Math.abs(Math.sin(refused / REFUSED_FOR * Math.PI * 2.0))
                : 0.5F + 0.2F * (float) Math.sin(age * 3.0F);
        return Math.round(255.0F * Math.min(1.0F, wave * 1.25F)) << 24 | 0xFFFFFF;
    }

    /**
     * Draws {@code stack} see-through at a node, tinted {@code argb}: standing and turned to the camera as a hung thing is, or,
     * {@code hovering}, over the node and turning slowly, as a thing that is still to come.
     */
    private void paintItem(ItemStack stack, int argb, boolean hovering, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers buffers, int light) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        paintItem(stack, hovering, pose, DiegesisClient.tinted(buffers, argb), light);
    }

    /**
     * What a place holds, drawn by its icon as the thing itself (solid, its glint and its durability bar too), as a slot draws it
     * standing; a carpet face-on.
     */
    private void paintWorn(ItemStack stack, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers buffers, int light) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        paintItem(stack, false, pose, DiegesisClient.items(buffers), light);
        paintBar(stack, stack.getItem() instanceof net.minecraft.world.item.BlockItem, pose, buffers);
    }

    /** What another mod's place holds, hanging on the flank with the scene, as its slot drew it before: standing, with its bar. */
    private void paintHung(ItemStack stack, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers buffers, int light) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        boolean block = ItemLook.isGui3d(stack, net.minecraft.world.item.ItemDisplayContext.FIXED, minecraft.level);
        pose.pushPose();
        pose.translate(0.0F, block ? 1.25F : 2.5F, 0.0F);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
        pose.scale(5.0F, 5.0F, 5.0F);
        submitItem(stack, pose, DiegesisClient.items(buffers), light);
        pose.popPose();
        paintBar(stack, block, pose, buffers);
    }

    /**
     * A worn item's durability bar, as a slot shows it: under the item standing in an icon (5 of its pixels wide, a block's half),
     * a little before it.
     */
    private static void paintBar(ItemStack stack, boolean block, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers buffers) {
        if (!stack.isBarVisible()) {
            return;
        }
        float drawn = block ? 2.5F : 5.0F;
        float middle = block ? 1.25F : 2.5F;
        float unit = drawn / 16.0F;
        float left = -6.5F * unit;
        float filled = left + stack.getBarWidth() * unit;
        float right = 6.5F * unit;
        float top = middle - 5.0F * unit;
        float split = middle - 6.0F * unit;
        float bottom = middle - 7.0F * unit;
        float z = -1.2F;
        com.mojang.blaze3d.vertex.VertexConsumer quads = buffers.getBuffer(
                net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads());
        org.joml.Matrix4f matrix = pose.last().pose();
        int colour = 0xFF000000 | stack.getBarColor();
        // Side by side, none over another: the filled part, the rest of its row, the dark row under both.
        if (filled > left) {
            quad(quads, matrix, colour, left, split, z, filled, split, z, filled, top, z, left, top, z);
        }
        if (right > filled) {
            quad(quads, matrix, 0xFF000000, filled, split, z, right, split, z, right, top, z, filled, top, z);
        }
        quad(quads, matrix, 0xFF000000, left, bottom, z, right, bottom, z, right, split, z, left, split, z);
    }

    /** Draws {@code stack} at an icon through {@code source}: see {@link #paintItem(ItemStack, int, boolean, ...)}. */
    private void paintItem(ItemStack stack, boolean hovering, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers source, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        pose.pushPose();
        if (hovering) {
            pose.translate(0.0F, 6.0F + 0.4F * (float) Math.sin(age * 2.2F), 0.0F);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(age * 40.0F));
            pose.scale(6.0F, 6.0F, 6.0F);
        } else {
            boolean block = stack.getItem() instanceof net.minecraft.world.item.BlockItem;
            if (block && ((net.minecraft.world.item.BlockItem) stack.getItem()).getBlock()
                    instanceof net.minecraft.world.level.block.CarpetBlock) {
                // Flat: stood on its edge, its face to the camera, in the middle of the icon.
                pose.translate(0.0F, DISC_MIDDLE, 0.0F);
                pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(90.0F));
            } else {
                pose.translate(0.0F, block ? 1.25F : 2.5F, 0.0F);
            }
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
            pose.scale(5.0F, 5.0F, 5.0F);
        }
        submitItem(stack, pose, source, light);
        pose.popPose();
    }

    /**
     * What a locked place of Icy's waits for, small at the lower edge of its icon's ring while the hand brings it something,
     * blinking right after a refusal.
     */
    private void paintBadge(ItemStack stack, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers buffers, int light) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        pose.pushPose();
        pose.translate(2.2F, DISC_MIDDLE - 2.0F, -0.6F);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(180.0F));
        pose.scale(2.4F, 2.4F, 2.4F);
        submitItem(stack, pose, DiegesisClient.tinted(buffers, needColour()), light);
        pose.popPose();
    }

    /**
     * The thin ring round an icon of the board, in {@code colour} (a place's: gold on, white may go on, red waits for something),
     * breathing while it is in focus; bolder for red, the one colour that must read at a glance.
     */
    private void paintRing(int colour, boolean pulsing, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers buffers) {
        if (colour == 0) {
            return;
        }
        com.mojang.blaze3d.vertex.VertexConsumer quads = buffers.getBuffer(
                net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads());
        org.joml.Matrix4f matrix = pose.last().pose();
        float pulse = pulsing ? 0.2F * (float) Math.sin(age * 6.0F) : 0.0F;
        float outer = DISC_RADIUS + ((colour & 0xFFFFFF) == LOCKED_RGB ? 2.2F : 1.0F) * RING_WIDTH + pulse;
        // Just behind the icon: the scene turns the node's -z to the camera.
        float back = 0.9F;
        int segments = 24;
        for (int k = 0; k < segments; k++) {
            float a0 = (float) (Math.PI * 2.0 * k / segments);
            float a1 = (float) (Math.PI * 2.0 * (k + 1) / segments);
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);
            float y = DISC_MIDDLE;
            quad(quads, matrix, colour, DISC_RADIUS * c0, y + DISC_RADIUS * s0, back - 0.01F, outer * c0, y + outer * s0, back - 0.01F,
                    outer * c1, y + outer * s1, back - 0.01F, DISC_RADIUS * c1, y + DISC_RADIUS * s1, back - 0.01F);
        }
    }

    /**
     * The board's lines, in scene pixels: from each icon to where its thing is on the horse, a diamond where it ends. The icon in
     * focus has its line run from the icon to the body, brighter and a little bolder, and its diamond beats once it is there;
     * with the hand carrying a thing, that thing shows see-through where it goes on the body.
     */
    private void paintLines(com.mojang.blaze3d.vertex.PoseStack pose, com.pockyl.diegesis.api.client.SceneBuffers buffers,
            int light) {
        if (icy == 0) {
            return;
        }
        com.mojang.blaze3d.vertex.VertexConsumer quads = buffers.getBuffer(
                net.minecraft.client.renderer.rendertype.RenderTypes.debugQuads());
        org.joml.Matrix4f matrix = pose.last().pose();
        float half = 0.06F * size;
        float dot = 0.4F * size;
        float out = right ? 0.25F : -0.25F;
        // Eased out: quick from the icon, settling at the body.
        float run = Math.min(1.0F, (age - focusAt) / LINE_RUN);
        run = 1.0F - (1.0F - run) * (1.0F - run);
        for (int board = 0; board < PLACES; board++) {
            int colour = lineColours[board];
            if (board >= icy && board < MountCompat.MAX_EXTRAS || colour == 0) {
                continue;
            }
            float[] icon = icons[board];
            float[] to = anchors[board];
            // From the rim of the icon's disc to the place on the body.
            float cy = icon[1] + DISC_MIDDLE * size * ICON_SCALE;
            float dy = to[1] - cy;
            float dz = to[2] - icon[2];
            float length = (float) Math.sqrt(dy * dy + dz * dz);
            float rim = (DISC_RADIUS + RING_WIDTH + 0.3F) * size * ICON_SCALE;
            if (length < rim + 0.5F) {
                continue;
            }
            float fx = icon[0];
            float fy = cy + dy / length * rim;
            float fz = icon[2] + dz / length * rim;
            float tx = to[0] + out;
            boolean focused = board == focus;
            float width = focused ? 1.6F : 1.0F;
            // A ribbon across the line of sight, in the plane of the flank the camera looks at.
            float py = -dz / length * half * width;
            float pz = dy / length * half * width;
            float reach = focused ? run : 1.0F;
            float ex = fx + (tx - fx) * reach;
            float ey = fy + (to[1] - fy) * reach;
            float ez = fz + (to[2] - fz) * reach;
            if (focused && reach < 1.0F) {
                // Still running: the rest of the way faint, as the other lines are.
                int faint = 0x40 << 24 | colour & 0xFFFFFF;
                quad(quads, matrix, faint, ex, ey + py / width, ez + pz / width, ex, ey - py / width, ez - pz / width,
                        tx, to[1] - py / width, to[2] - pz / width, tx, to[1] + py / width, to[2] + pz / width);
            }
            quad(quads, matrix, colour, fx, fy + py, fz + pz, fx, fy - py, fz - pz, ex, ey - py, ez - pz, ex, ey + py, ez + pz);
            // A diamond where it ends, larger and beating once the focused line is there.
            float d = focused ? reach < 1.0F ? dot * reach : dot * (1.4F + 0.25F * (float) Math.sin(age * 6.0F)) : dot;
            float x = to[0] + out * 1.2F;
            quad(quads, matrix, colour | 0xFF000000, x, to[1] - d, to[2], x, to[1], to[2] + d, x, to[1] + d, to[2], x, to[1],
                    to[2] - d);
        }
        if (carrying && target >= 0 && target < icy && !ghosts[target].isEmpty()) {
            float[] to = anchors[target];
            pose.pushPose();
            pose.translate(to[0], to[1], to[2]);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(right ? 270.0F : 90.0F));
            pose.scale(size, size, size);
            paintItem(ghosts[target], ghostColours[target], false, pose, buffers, light);
            pose.popPose();
        }
    }

    /** Draws {@code stack} as an item frame shows it, through {@code buffers}. */
    private static void submitItem(ItemStack stack, com.mojang.blaze3d.vertex.PoseStack pose,
            com.pockyl.diegesis.api.client.SceneBuffers buffers, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        net.minecraft.client.renderer.item.ItemStackRenderState state = new net.minecraft.client.renderer.item.ItemStackRenderState();
        minecraft.getItemModelResolver().updateForTopItem(state, stack, net.minecraft.world.item.ItemDisplayContext.FIXED, minecraft.level,
                null, 0);
        state.submit(pose, buffers.submits(), light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, 0);
    }

    private static void quad(com.mojang.blaze3d.vertex.VertexConsumer quads, org.joml.Matrix4f matrix, int argb, float... corners) {
        int a = argb >>> 24;
        int r = argb >> 16 & 0xFF;
        int g = argb >> 8 & 0xFF;
        int b = argb & 0xFF;
        for (int i = 0; i < 12; i += 3) {
            quads.addVertex(matrix, corners[i], corners[i + 1], corners[i + 2]).setColor(r, g, b, a);
        }
    }

    /**
     * An icon of Icy's board ({@code board}, see {@link #icons}): its ring, what the place holds, or what goes there see-through,
     * and what it waits for.
     */
    private void paintIcon(int board, com.mojang.blaze3d.vertex.PoseStack pose, com.pockyl.diegesis.api.client.SceneBuffers buffers,
            int light) {
        paintRing(lineColours[board], board == focus, pose, buffers);
        paintWorn(wornItems[board], pose, buffers, light);
        paintItem(ghosts[board], ghostColours[board], false, pose, buffers, light);
        paintBadge(badges[board], pose, buffers, light);
    }

    /**
     * One of Icy's tabs on the board: a white ring, brighter under the cursor, round its picture (the horse's head of its rider
     * tab, the cart); it gives a little when clicked.
     */
    private void paintTab(int board, com.mojang.blaze3d.vertex.PoseStack pose, com.pockyl.diegesis.api.client.SceneBuffers buffers,
            int light) {
        boolean over = tabOver[board];
        float since = age - pressedAt[board];
        float give = pressedAt[board] >= 0.0F && since < PRESS ? 0.88F + 0.12F * since / PRESS : over ? 1.06F : 1.0F;
        pose.pushPose();
        pose.translate(0.0F, DISC_MIDDLE, 0.0F);
        pose.scale(give, give, give);
        pose.translate(0.0F, -DISC_MIDDLE, 0.0F);
        paintRing((over ? 0xE6 : 0x99) << 24 | 0xFFFFFF, false, pose, buffers);
        if (board == CART_ICON) {
            paintWorn(IcyHorses.cartItem(), pose, buffers, light);
        } else {
            // Its picture, 16 by 21, standing in the ring and facing the camera, unlit as its screen draws it.
            float h = 2.1F;
            float w = h * 16.0F / 21.0F;
            com.mojang.blaze3d.vertex.VertexConsumer picture = buffers.getBuffer(
                    net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(IcyHorses.RIDER_TAB));
            org.joml.Matrix4f matrix = pose.last().pose();
            com.mojang.blaze3d.vertex.PoseStack.Pose normal = pose.last();
            float[][] corners = {{-w, -h, 1.0F, 1.0F}, {w, -h, 0.0F, 1.0F}, {w, h, 0.0F, 0.0F}, {-w, h, 1.0F, 0.0F}};
            for (float[] c : corners) {
                picture.addVertex(matrix, c[0], DISC_MIDDLE + c[1], 0.0F).setColor(255, 255, 255, 255).setUv(c[2], c[3])
                        .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                        .setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(normal, 0.0F, 0.0F, -1.0F);
            }
        }
        pose.popPose();
    }

    /** Icy's bond star, standing over the neck facing the camera's side, breathing a little as its screen's does. */
    private void paintStar(com.mojang.blaze3d.vertex.PoseStack pose, com.pockyl.diegesis.api.client.SceneBuffers buffers,
            int light) {
        if (star == null) {
            return;
        }
        float half = 3.0F * (1.0F + 0.04F * (float) Math.sin(age * 2.0F));
        com.mojang.blaze3d.vertex.VertexConsumer quad = buffers.getBuffer(
                net.minecraft.client.renderer.rendertype.RenderTypes.entityCutoutNoCull(star));
        org.joml.Matrix4f matrix = pose.last().pose();
        com.mojang.blaze3d.vertex.PoseStack.Pose normal = pose.last();
        float bob = 0.3F * (float) Math.sin(age * 1.6F);
        float[][] corners = {{-half, -half, 0.0F, 1.0F}, {half, -half, 1.0F, 1.0F}, {half, half, 1.0F, 0.0F}, {-half, half, 0.0F, 0.0F}};
        for (float[] c : corners) {
            quad.addVertex(matrix, 0.0F, c[1] + bob, right ? -c[0] : c[0]).setColor(255, 255, 255, 255).setUv(c[2], c[3])
                    .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY)
                    .setLight(net.minecraft.client.renderer.LightTexture.FULL_BRIGHT).setNormal(normal, right ? 1.0F : -1.0F, 0.0F, 0.0F);
        }
        // Under it, what Icy's screen writes beside the horse: its speed and jump, small, in its own words.
        if (info.size() < 3) {
            return;
        }
        net.minecraft.client.gui.Font font = Minecraft.getInstance().font;
        pose.pushPose();
        pose.translate(0.0F, bob - half - 0.6F, 0.0F);
        pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(right ? -90.0F : 90.0F));
        pose.scale(-STATS_TEXT, -STATS_TEXT, STATS_TEXT);
        for (int line = 1; line <= 2; line++) {
            String text = info.get(line).getString();
            font.drawInBatch(text, -font.width(text) * 0.5F, (line - 1) * 10.0F, 0xFFF0F0F0, true, pose.last().pose(), buffers::getBuffer,
                    net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, net.minecraft.client.renderer.LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    /** Whether the menu's slot {@code slot} is in use and takes {@code stack}. */
    private static boolean fitsSlot(AbstractContainerMenu handle, int slot, ItemStack stack) {
        return handle.getSlot(slot).isActive() && handle.getSlot(slot).mayPlace(stack);
    }

    /** The menu slots of the places other mods add to the animal's inventory, at most as many as the station shows. */
    private static List<Integer> added(StationView view) {
        MenuAccess menu = view.menu();
        AbstractContainerMenu handle = menu == null ? null : menu.handle();
        if (handle == null) {
            return List.of();
        }
        List<Integer> added = MountCompat.places(handle);
        return added.size() > MountCompat.MAX_EXTRAS ? added.subList(0, MountCompat.MAX_EXTRAS) : added;
    }

    /** Whether the saddle's, the armour's or another mod's place on the animal takes {@code stack}. */
    private static boolean fits(AbstractContainerMenu handle, ItemStack stack) {
        for (int slot = 0; slot < 2; slot++) {
            if (fitsSlot(handle, slot, stack)) {
                return true;
            }
        }
        List<Integer> added = MountCompat.places(handle);
        for (int i = 0; i < Math.min(added.size(), MountCompat.MAX_EXTRAS); i++) {
            if (fitsSlot(handle, added.get(i), stack)) {
                return true;
            }
        }
        return false;
    }

    /**
     * What the animal wears, by the menu's own slots: a saddle, its armour or carpet, and what other mods' places take (a lead,
     * a banner, horseshoes); the chest has its own screen. In the saddle everything the player carries
     * ({@link MountCompat#isOnlyInventory}).
     */
    private static boolean usable(StationView view, ItemStack stack) {
        MenuAccess menu = view.menu();
        AbstractContainerMenu handle = menu == null ? null : menu.handle();
        if (stack.isEmpty() || handle == null) {
            return false;
        }
        if (MountCompat.isOnlyInventory(Minecraft.getInstance().player, animal(view)) || fits(handle, stack)) {
            return true;
        }
        // Icy's gear and banner even while their places wait (its upgraded saddle, armour): carried to the horse, they show where
        // they go and what they wait for.
        AbstractHorse animal = animal(view);
        if (animal != null && !IcyHorses.places(handle).isEmpty()) {
            for (IcyHorses.Place place : IcyHorses.Place.values()) {
                if (IcyHorses.belongs(animal, place, stack)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The scene's gesture {@code name} for this kind: a llama's and a camel's head is their part {@code head}; a horse's head is
     * {@code head_parts}, its {@code head} only the skull inside, which turned alone parts from the muzzle. Icy's Better Horses'
 * breeds have gestures of their own ({@code _icy}): its parts are named otherwise and its saddle is a layer's model.
     */
    private static String gesture(AbstractHorse animal, String name) {
        if (IcyHorses.isBreed(animal.getType())) {
            // Icy's Better Horses' model: its neck holds the head, its saddle is drawn by a layer and does not fly.
            return name + "_icy";
        }
        return animal instanceof Llama || animal instanceof Camel ? name + "_head" : name;
    }

    private static AbstractHorse animal(StationView view) {
        Entity entity = view.entity().orElse(null);
        return entity instanceof AbstractHorse horse ? horse : null;
    }

    private static Shape shapeOf(AbstractHorse animal) {
        if (!IcyHorses.isVanilla(animal.getType()) && !(animal instanceof Camel) && !(animal instanceof Llama)) {
            // Another mod's breed (Icy's Better Horses': a draught horse to a pony): a horse as tall as it is.
            return Shape.horse(Math.max(0.75F, Math.min(1.6F, HORSE.flankY() / 16.0F * animal.getBbHeight() / HORSE_HEIGHT)));
        }
        if (animal instanceof Camel) {
            return CAMEL;
        }
        if (animal instanceof Llama) {
            return LLAMA;
        }
        if (animal instanceof Donkey) {
            return Shape.horse(0.87F);
        }
        if (animal instanceof Mule) {
            return Shape.horse(0.92F);
        }
        if (animal instanceof SkeletonHorse || animal instanceof ZombieHorse) {
            return Shape.horse(1.0F);
        }
        return HORSE;
    }

    /**
     * Whether the player is on the animal's right (scene +x): where they stand, or, in its saddle, where they look. The scene's
     * x runs across the animal, its middle line at 8.
     */
    private static boolean onRight(StationView view, AbstractHorse animal) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return false;
        }
        Vec3 middle = view.toWorld(8.0F, 0.0F, 8.0F);
        Vec3 across = view.toWorld(9.0F, 0.0F, 8.0F).subtract(middle);
        Vec3 toward = player.getVehicle() == animal ? player.getLookAngle() : player.position().subtract(middle);
        return across.x * toward.x + across.z * toward.z > 0.0;
    }

    /**
     * Whether {@code animal} takes a saddle ({@code SADDLE}) or armour or a carpet ({@code BODY}) now, as the game's menu shows
     * that slot: a tamed grown animal of a kind that wears it.
     */
    static boolean canWear(AbstractHorse animal, EquipmentSlot slot) {
        if (!animal.canUseSlot(slot)) {
            return false;
        }
        return slot == EquipmentSlot.SADDLE ? animal.getType().is(net.minecraft.tags.EntityTypeTags.CAN_EQUIP_SADDLE)
                : animal.getType().is(net.minecraft.tags.EntityTypeTags.CAN_WEAR_HORSE_ARMOR) || animal instanceof Llama;
    }
}
