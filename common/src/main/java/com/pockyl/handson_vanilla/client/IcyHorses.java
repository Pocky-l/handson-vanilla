package com.pockyl.handson_vanilla.client;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.Container;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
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
 * Its saddle, armour and the rest are models of their own, drawn by its layers: they move with the station's gestures
 * ({@link #poseLayer}), and a saddle or armour carried to the horse is drawn see-through by the layer that will draw it
 * ({@link #previewLayer}); its fading of a ridden horse is off for the horse at the station ({@link #atStation}).
 */
public final class IcyHorses {
    /** The namespace its breeds are registered under. */
    static final String NAMESPACE = "icys-better-horses";
    /** Its bond star's colours on the screen: gold from 100, silver from 40, bronze below. */
    private static final int BOND_GOLD = 0xFFD75A;
    private static final int BOND_SILVER = 0xC9D6EE;
    private static final int BOND_BRONZE = 0xE08A45;

    /** Its bond star's pictures, as its screen draws them. */
    static final net.minecraft.resources.ResourceLocation STAR_GOLD = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE,
            "textures/gui/bond/gold.png");
    static final net.minecraft.resources.ResourceLocation STAR_SILVER = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE,
            "textures/gui/bond/silver.png");
    static final net.minecraft.resources.ResourceLocation STAR_BRONZE = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE,
            "textures/gui/bond/bronze.png");
    /** The horse's head on its rider tab, 16 by 21, as its screen draws it beside the horse. */
    static final net.minecraft.resources.ResourceLocation RIDER_TAB = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE,
            "textures/gui/switcher/horse.png");
    /** Its storage grid's size in the menu, between its gear places and its banner's. */
    private static final int GRID = 54;

    /**
     * Its places in the animal's menu, in the station's order: five gear places (active with its upgraded saddle on) and the
     * banner's (active on an animal that wears armour, taking a banner once armour is on). Some it draws on the horse itself
     * (the chest on the rump, the Glidewing Harness, the carpet over the saddle, the banner); the horseshoe and the medkit it
     * does not draw, so the station shows them as the things themselves.
     */
    enum Place {
        CHEST(true), HOOVES(false), MEDKIT(false), HARNESS(true), CARPET(true), BANNER(true);

        /** Whether its own layers draw what this place holds on the horse. */
        final boolean drawn;

        Place(boolean drawn) {
            this.drawn = drawn;
        }
    }

    /** Why one of its places does not take a thing that belongs there now. */
    enum Lock {
        NONE,
        /** Its gear places are there only with its upgraded saddle on. */
        UPGRADED_SADDLE,
        /** The banner hangs from the armour. */
        ARMOUR,
        /** A hitched cart with a chest on it: the harness place (the cart) stays. */
        CART
    }

    private static final Class<?> LAYOUT;
    private static final MethodHandle CHEST_START;
    private static final MethodHandle GEAR_START;
    private static final MethodHandle BANNER_LOCKED;
    private static final MethodHandle CART_LOCKED;
    private static final MethodHandle SADDLE_LOCKED;
    private static final MethodHandle HAS_STORAGE;
    private static final MethodHandle UPGRADED;
    private static final MethodHandle DATA_OF;
    private static final MethodHandle BOND;
    private static final MethodHandle HAS_CART;
    private static final MethodHandle JUMP_BLOCKS;
    /** Whether a horse may pull a cart; null in its builds before 2.5.0, where every horse may. */
    private static final MethodHandle MAY_PULL_CART;
    /** Its gear places' kinds ({@code GearSlot}, in menu order) and what each takes. */
    private static final Object[] GEAR;
    private static final MethodHandle GEAR_ACCEPTS;
    /** What its banner place takes; null on its Fabric builds, whose place takes any banner item. */
    private static final MethodHandle BANNER_FITS;
    /** Its keys: the player's own inventory from the horse's, and the hitched cart's menu. */
    private static final Object RIDER_KEY;
    private static final Object CART_KEY;
    /** Its Fabric builds have no key of their own for the player's inventory: the game's inventory key does it there. */
    private static final boolean RIDER_IS_INVENTORY;
    /** Asking the server for the cart's menu: its message and how it sends one. */
    private static final MethodHandle CART_MENU;
    private static final MethodHandle SEND;
    /** The renderer a layer belongs to, and its model's parts. */
    private static final java.lang.reflect.Field LAYER_PARENT;
    private static final MethodHandle MODEL_ROOT;
    private static final MethodHandle MODEL_BODY;
    /** Its layers' texture for a horse (null: the layer draws nothing), its translucency for the layers drawn now. */
    private static final java.lang.reflect.Field TEXTURE_GETTER;
    /** Its layers' own models, a grown horse's and a foal's. */
    private static final java.lang.reflect.Field ADULT_MODEL;
    private static final java.lang.reflect.Field BABY_MODEL;
    private static final MethodHandle PUSH_OPACITY;
    private static final MethodHandle CURRENT_OPACITY;
    /**
     * What its saddle layer reads on this client for the upgraded saddle, synced from the server: a synced value of the horse's
     * (Fabric) or an attachment of it (NeoForge); null when neither is found (an upgraded saddle is then previewed as a plain one).
     * The armour its layers draw is the game's body armour ({@link MobBodyArmorAccessor}).
     */
    private static final UpgradedFlag UPGRADED_FLAG;
    /** The game's flag of a saddled animal. */
    private static final int SADDLED = 4;
    /** The animal the mount station is open at, or null. */
    private static Entity worked;
    /** A preview being drawn: its own layer call comes back here. */
    private static boolean previewing;
    private static boolean previewFailed;

    /** Where its model has the horse's body and the chest on it, as last drawn at the station: world positions. */
    private static final List<net.minecraft.world.phys.Vec3> bodyCorners = new ArrayList<>();
    private static final List<net.minecraft.world.phys.Vec3> chestCorners = new ArrayList<>();
    private static boolean measureFailed;
    /** The pose at the worked horse's feet undone, as its renderer began to draw it now; null until it has. */
    private static org.joml.Matrix4f feetInverse;

    static {
        Class<?> layout = null;
        MethodHandle chestStart = null;
        MethodHandle gearStart = null;
        MethodHandle bannerLocked = null;
        MethodHandle cartLocked = null;
        MethodHandle saddleLocked = null;
        MethodHandle hasStorage = null;
        MethodHandle upgraded = null;
        MethodHandle dataOf = null;
        MethodHandle bond = null;
        MethodHandle hasCart = null;
        MethodHandle jumpBlocks = null;
        MethodHandle mayPullCart = null;
        Object[] gear = null;
        MethodHandle gearAccepts = null;
        MethodHandle bannerFits = null;
        boolean riderIsInventory = false;
        java.lang.reflect.Field textureGetter = null;
        java.lang.reflect.Field adultModel = null;
        java.lang.reflect.Field babyModel = null;
        MethodHandle pushOpacity = null;
        MethodHandle currentOpacity = null;
        UpgradedFlag upgradedFlag = null;
        Object riderKey = null;
        Object cartKey = null;
        MethodHandle cartMenu = null;
        MethodHandle send = null;
        java.lang.reflect.Field layerParent = null;
        MethodHandle modelRoot = null;
        MethodHandle modelBody = null;
        try {
            ClassLoader loader = IcyHorses.class.getClassLoader();
            layout = Class.forName("icy.betterhorses.net.HorseInventoryLayoutAccess", false, loader);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            chestStart = lookup.findVirtual(layout, "bh_getChestStartIndex", MethodType.methodType(int.class));
            gearStart = lookup.findVirtual(layout, "bh_getGearStartIndex", MethodType.methodType(int.class));
            bannerLocked = lookup.findVirtual(layout, "bh_isBannerSlotLocked", MethodType.methodType(boolean.class));
            cartLocked = lookup.findVirtual(layout, "bh_isCartSlotLocked", MethodType.methodType(boolean.class));
            saddleLocked = lookup.findVirtual(layout, "bh_isSaddleSlotLocked", MethodType.methodType(boolean.class));
            hasStorage = lookup.findVirtual(layout, "bh_hasChestStorageLayout", MethodType.methodType(boolean.class));
            upgraded = lookup.findVirtual(layout, "bh_hasUpgradedSaddleLayout", MethodType.methodType(boolean.class));
            Class<?> data = Class.forName("icy.betterhorses.net.IHorseData", false, loader);
            dataOf = lookup.findStatic(data, "of", MethodType.methodType(data, AbstractHorse.class));
            bond = lookup.findVirtual(data, "bh_getBond", MethodType.methodType(int.class));
            hasCart = lookup.findVirtual(data, "bh_hasCartGear", MethodType.methodType(boolean.class));
            try {
                mayPullCart = lookup.findVirtual(data, "bh_mayPullCart", MethodType.methodType(boolean.class));
            } catch (NoSuchMethodException before250) {
                // Its menu refuses a cart to no horse there.
            }
            Class<?> jump = Class.forName("icy.betterhorses.net.BhJumpHeight", false, loader);
            jumpBlocks = lookup.findStatic(jump, "blocks", MethodType.methodType(double.class, double.class));
            Class<?> gearSlot = Class.forName("icy.betterhorses.net.inventory.GearSlot", false, loader);
            gear = gearSlot.getEnumConstants();
            gearAccepts = lookup.findVirtual(gearSlot, "accepts", MethodType.methodType(boolean.class, ItemStack.class));
            try {
                Class<?> banners = Class.forName("icy.betterhorses.net.BhBanners", false, loader);
                bannerFits = lookup.findStatic(banners, "fits", MethodType.methodType(boolean.class, ItemStack.class));
            } catch (ClassNotFoundException fabric) {
                // Its Fabric builds have none: their banner place takes any banner item ({@link #belongs}).
            }
            if (gear.length != Place.values().length - 1) {
                throw new NoSuchFieldException("GearSlot has " + gear.length + " kinds");
            }
            try {
                Class<?> client = Class.forName("icy.betterhorses.net.IcysBetterHorsesClient", false, loader);
                cartKey = client.getField("CART_MENU_KEY").get(null);
                try {
                    riderKey = client.getField("RIDER_PANEL_KEY").get(null);
                } catch (NoSuchFieldException fabric) {
                    // Its Fabric builds switch to the player's inventory with the game's inventory key.
                    riderIsInventory = true;
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError keys) {
                // Another loader's client class, or none on a dedicated server: its keys are not taken at the station.
            }
            try {
                Class<?> payload = Class.forName("icy.betterhorses.net.network.CartMenuPayload", false, loader);
                cartMenu = lookup.findConstructor(payload, MethodType.methodType(void.class, int.class));
                if (net.minecraft.network.protocol.common.custom.CustomPacketPayload.class.isAssignableFrom(payload)) {
                    // Its payload is the game's own kind: sent as the game sends one, the same on both loaders.
                    send = MethodHandles.lookup().findStatic(IcyHorses.class, "sendPayload",
                            MethodType.methodType(void.class, Object.class));
                } else {
                    Class<?> networking = Class.forName("icy.betterhorses.net.BhNetworking", false, loader);
                    send = lookup.findStatic(networking, "sendToServer", MethodType.methodType(void.class, Object.class));
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError cart) {
                // Its cart is not opened from the station.
            }
            try {
                for (java.lang.reflect.Field field : net.minecraft.client.renderer.entity.layers.RenderLayer.class.getDeclaredFields()) {
                    if (field.getType() == net.minecraft.client.renderer.entity.RenderLayerParent.class) {
                        field.setAccessible(true);
                        layerParent = field;
                    }
                }
                Class<?> model = Class.forName("icy.betterhorses.net.client.render.BhHorseModel", false, loader);
                modelRoot = lookup.findVirtual(model, "root", MethodType.methodType(net.minecraft.client.model.geom.ModelPart.class));
                modelBody = lookup.findVirtual(model, "bh_getBody",
                        MethodType.methodType(net.minecraft.client.model.geom.ModelPart.class));
            } catch (ReflectiveOperationException | RuntimeException | LinkageError measure) {
                // Its model as the station does not know it, or a dedicated server: places stand where a horse has them.
                modelBody = null;
            }
            try {
                Class<?> tack = Class.forName("icy.betterhorses.net.client.render.BhTackLayer", false, loader);
                textureGetter = tack.getDeclaredField("textureGetter");
                textureGetter.setAccessible(true);
                adultModel = tack.getDeclaredField("adultModel");
                adultModel.setAccessible(true);
                babyModel = tack.getDeclaredField("babyModel");
                babyModel.setAccessible(true);
                Class<?> visibility = Class.forName("icy.betterhorses.net.client.render.BhMountedHorseVisibility", false, loader);
                pushOpacity = lookup.findStatic(visibility, "pushOpacity", MethodType.methodType(void.class, float.class));
                currentOpacity = lookup.findStatic(visibility, "currentOpacity", MethodType.methodType(float.class));
                upgradedFlag = upgradedFlag(loader);
            } catch (ClassNotFoundException | LinkageError serverSide) {
                // No client classes (a dedicated server, where its layer's parent class is missing): nothing is drawn there.
            }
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
        GEAR_START = gearStart;
        BANNER_LOCKED = bannerLocked;
        CART_LOCKED = cartLocked;
        SADDLE_LOCKED = saddleLocked;
        HAS_STORAGE = hasStorage;
        UPGRADED = upgraded;
        DATA_OF = dataOf;
        BOND = bond;
        HAS_CART = hasCart;
        JUMP_BLOCKS = jumpBlocks;
        MAY_PULL_CART = mayPullCart;
        GEAR = gear;
        GEAR_ACCEPTS = gearAccepts;
        BANNER_FITS = bannerFits;
        RIDER_IS_INVENTORY = riderIsInventory;
        RIDER_KEY = riderKey;
        CART_KEY = cartKey;
        CART_MENU = cartMenu;
        SEND = send;
        LAYER_PARENT = layerParent;
        MODEL_ROOT = modelRoot;
        MODEL_BODY = modelBody;
        TEXTURE_GETTER = textureGetter;
        ADULT_MODEL = adultModel;
        BABY_MODEL = babyModel;
        PUSH_OPACITY = pushOpacity;
        CURRENT_OPACITY = currentOpacity;
        UPGRADED_FLAG = upgradedFlag;
    }

    /** Its upgraded saddle's flag on this client, read and set for a moment while a preview is drawn. */
    private interface UpgradedFlag {
        boolean get(AbstractHorse horse) throws Throwable;

        void set(AbstractHorse horse, boolean upgraded) throws Throwable;
    }

    @SuppressWarnings("unchecked")
    private static UpgradedFlag upgradedFlag(ClassLoader loader) {
        try {
            // Fabric: a synced value its mixin adds to the game's horse.
            java.lang.reflect.Field field;
            try {
                field = AbstractHorse.class.getDeclaredField("bh_DATA_UPGRADED_SADDLE");
            } catch (NoSuchFieldException renamed) {
                // Its name from 2.5.0 on.
                field = AbstractHorse.class.getDeclaredField("BH_UPGRADED_SADDLE_SYNCED");
            }
            field.setAccessible(true);
            EntityDataAccessor<Boolean> accessor = (EntityDataAccessor<Boolean>) field.get(null);
            return new UpgradedFlag() {
                @Override
                public boolean get(AbstractHorse horse) {
                    return horse.getEntityData().get(accessor);
                }

                @Override
                public void set(AbstractHorse horse, boolean upgraded) {
                    horse.getEntityData().set(accessor, upgraded);
                }
            };
        } catch (ReflectiveOperationException | RuntimeException notFabric) {
            // NeoForge keeps it in an attachment.
        }
        try {
            java.lang.reflect.Field field = Class.forName("icy.betterhorses.net.BhHorseAttachments", false, loader)
                    .getField("UPGRADED_SADDLE");
            Object type = field.get(null);
            MethodHandle get = MethodHandles.publicLookup().unreflect(Entity.class.getMethod("getData", field.getType()));
            MethodHandle set = MethodHandles.publicLookup().unreflect(Entity.class.getMethod("setData", field.getType(), Object.class));
            return new UpgradedFlag() {
                @Override
                public boolean get(AbstractHorse horse) throws Throwable {
                    return Boolean.TRUE.equals(get.invoke((Entity) horse, type));
                }

                @Override
                public void set(AbstractHorse horse, boolean upgraded) throws Throwable {
                    Object ignored = set.invoke((Entity) horse, type, (Object) upgraded);
                }
            };
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            HandsOnVanilla.LOGGER.warn("Icy's Better Horses keeps its upgraded saddle where the mount station does not look: a carried "
                    + "upgraded saddle is previewed as a plain one", e);
            return null;
        }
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
        net.minecraft.resources.ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return present() && NAMESPACE.equals(key.getNamespace()) && "upgraded_saddle".equals(key.getPath());
    }

    /** The mount station is open at {@code animal} now (null: closed). */
    static void working(Entity animal) {
        worked = animal;
        bodyCorners.clear();
        chestCorners.clear();
        measuredAt = Float.NaN;
        feetInverse = null;
    }

    /** Its renderer begins to draw {@code horse}, {@code pose} at its feet: what its layers draw is measured from there. */
    public static void drawing(com.mojang.blaze3d.vertex.PoseStack pose, Entity horse) {
        if (horse != null && horse == worked) {
            feetInverse = new org.joml.Matrix4f(pose.last().pose()).invert();
        }
    }

    /** Whether the mount station is open at {@code horse}: its fading of a ridden horse stays off for it. */
    public static boolean atStation(Entity horse) {
        return horse != null && horse == worked;
    }

    /**
     * One of its layers has just set its model up for {@code horse}: the model moves with the gesture the station plays, as the
     * horse's own model does.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void poseLayer(Object layer, com.mojang.blaze3d.vertex.PoseStack pose, Entity horse, float partialTick) {
        // Any horse playing a gesture, so the players around see its saddle move with it too (nothing happens otherwise).
        if (ADULT_MODEL == null || !(horse instanceof AbstractHorse animal)) {
            return;
        }
        try {
            Object model = (animal.isBaby() ? BABY_MODEL : ADULT_MODEL).get(layer);
            if (model instanceof net.minecraft.client.model.EntityModel<?> drawn) {
                com.pockyl.diegesis.api.client.DiegesisClient.poseEntityLayer(horse, drawn, partialTick);
            }
            if (horse == worked && pose != null && TEXTURE_GETTER != null) {
                // The chest's layer (its texture names a chest): where the chest stands on this breed's back.
                Object texture = ((java.util.function.Function) TEXTURE_GETTER.get(layer)).apply(horse);
                if (texture instanceof net.minecraft.resources.ResourceLocation id && id.getPath().contains("chest")) {
                    measureChest(layer, model, pose, animal, partialTick);
                    chestSeen = true;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            // A layer without its model at hand keeps its own pose.
        }
    }

    /** Whether the chest's layer drew the worked horse since its body was last measured (else it carries no chest). */
    private static boolean chestSeen;
    /** The moment of the worked horse's last measuring, so each frame measures it once. */
    private static float measuredAt = Float.NaN;

    /**
     * Before one of its layers draws {@code horse}: when the station shows a saddle or armour on it that this layer would draw
     * (it draws nothing now, and would with that thing on), the layer draws once more see-through as if it were on. What it reads
     * is set on this client for that moment only and put back at once.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    public static void previewLayer(Object layer, com.mojang.blaze3d.vertex.PoseStack pose,
            net.minecraft.client.renderer.MultiBufferSource buffers, int light, Entity entity, float limbSwing, float limbSwingAmount,
            float partialTick, float ageInTicks, float headYaw, float headPitch) {
        if (previewing || TEXTURE_GETTER == null || !(entity instanceof AbstractHorse horse) || entity != worked) {
            return;
        }
        float at = horse.tickCount + partialTick;
        if (at != measuredAt) {
            measuredAt = at;
            if (!chestSeen) {
                chestCorners.clear();
            }
            chestSeen = false;
            measureBody(layer, pose, horse, partialTick);
        }
        if (previewFailed) {
            return;
        }
        ItemStack stack = MountPreview.shownOn(entity);
        float alpha = MountPreview.alphaOn(entity);
        boolean saddle = stack.is(net.minecraft.world.item.Items.SADDLE) || isUpgradedSaddle(stack);
        boolean armour = MountPreview.isHorseArmor(stack);
        if (alpha <= 0.0F || !saddle && !armour) {
            return;
        }
        previewing = true;
        try {
            java.util.function.Function getter = (java.util.function.Function) TEXTURE_GETTER.get(layer);
            if (getter.apply(horse) != null) {
                return;
            }
            com.pockyl.handson_vanilla.mixin.AbstractHorseInvoker flags = (com.pockyl.handson_vanilla.mixin.AbstractHorseInvoker) horse;
            com.pockyl.handson_vanilla.mixin.MobBodyArmorAccessor body = (com.pockyl.handson_vanilla.mixin.MobBodyArmorAccessor) horse;
            boolean wasSaddled = flags.handson_vanilla$getFlag(SADDLED);
            Boolean wasUpgraded = UPGRADED_FLAG == null ? null : UPGRADED_FLAG.get(horse);
            ItemStack wasWorn = body.handson_vanilla$bodyArmor();
            try {
                if (saddle) {
                    flags.handson_vanilla$setFlag(SADDLED, true);
                    if (UPGRADED_FLAG != null) {
                        UPGRADED_FLAG.set(horse, isUpgradedSaddle(stack));
                    }
                } else {
                    body.handson_vanilla$setBodyArmor(stack.copyWithCount(1));
                }
                if (getter.apply(horse) == null) {
                    return;
                }
                float was = (float) CURRENT_OPACITY.invoke();
                PUSH_OPACITY.invoke(was * alpha);
                try {
                    ((net.minecraft.client.renderer.entity.layers.RenderLayer) layer).render(pose, buffers, light, horse, limbSwing,
                            limbSwingAmount, partialTick, ageInTicks, headYaw, headPitch);
                } finally {
                    PUSH_OPACITY.invoke(was);
                }
            } finally {
                flags.handson_vanilla$setFlag(SADDLED, wasSaddled);
                if (wasUpgraded != null) {
                    UPGRADED_FLAG.set(horse, wasUpgraded);
                }
                body.handson_vanilla$setBodyArmor(wasWorn);
            }
        } catch (Throwable e) {
            previewFailed = true;
            HandsOnVanilla.LOGGER.warn("The mount station's see-through saddle and armour on Icy's Better Horses' horses are off", e);
        } finally {
            previewing = false;
        }
    }

    /** Whether {@code kind} is one of the game's own kinds, whose model the station's previews know. */
    static boolean isVanilla(EntityType<?> kind) {
        return "minecraft".equals(BuiltInRegistries.ENTITY_TYPE.getKey(kind).getNamespace());
    }

    /**
     * The menu slots of its places in {@code menu}, in {@link Place} order (its gear places, then the banner's): empty for a menu
     * it did not change, or one laid out otherwise than it lays its menu.
     */
    public static List<Integer> places(AbstractContainerMenu menu) {
        if (!changed(menu)) {
            return List.of();
        }
        try {
            int gear = (int) GEAR_START.invoke(menu);
            int grid = (int) CHEST_START.invoke(menu);
            int banner = grid + GRID;
            if (gear < 2 || grid != gear + Place.values().length - 1 || banner >= menu.slots.size()) {
                return List.of();
            }
            List<Integer> places = new ArrayList<>();
            for (int i = 0; i < Place.values().length - 1; i++) {
                places.add(gear + i);
            }
            places.add(banner);
            return places;
        } catch (Throwable e) {
            return List.of();
        }
    }

    /**
     * Whether its place {@code place} on {@code horse} is for {@code stack}, whether or not it takes it now: its gear only with
     * its upgraded saddle on, the banner only over armour (a llama's never), its carpet only on its breeds, its Glidewing Harness
     * only on a horse, its cart only on a breed that pulls one; what its config turns off never.
     */
    static boolean belongs(AbstractHorse horse, Place place, ItemStack stack) {
        if (!present() || stack.isEmpty()) {
            return false;
        }
        try {
            if (place == Place.BANNER) {
                return horse.canUseSlot(net.minecraft.world.entity.EquipmentSlot.BODY) && !(horse instanceof net.minecraft.world.entity.animal.horse.Llama)
                        && (BANNER_FITS == null ? stack.getItem() instanceof net.minecraft.world.item.BannerItem
                                : (boolean) BANNER_FITS.invoke(stack));
            }
            if (place == Place.CARPET && !isBreed(horse.getType())) {
                return false;
            }
            if (place == Place.HARNESS && is(stack, "horse_stabilizer_gear")
                    && !(horse instanceof net.minecraft.world.entity.animal.horse.Horse)) {
                return false;
            }
            if (place == Place.HARNESS && MAY_PULL_CART != null && is(stack, "horse_cart_gear")
                    && !(boolean) MAY_PULL_CART.invoke(DATA_OF.invoke(horse))) {
                return false;
            }
            return (boolean) GEAR_ACCEPTS.invoke(GEAR[place.ordinal()], stack);
        } catch (Throwable e) {
            return false;
        }
    }

    /** What keeps its place {@code place} from taking or giving a thing now, as its menu tells. */
    static Lock lock(AbstractContainerMenu menu, Place place) {
        if (!changed(menu)) {
            return Lock.NONE;
        }
        if (place == Place.BANNER) {
            return call(BANNER_LOCKED, menu) ? Lock.ARMOUR : Lock.NONE;
        }
        if (!call(UPGRADED, menu)) {
            return Lock.UPGRADED_SADDLE;
        }
        return place == Place.HARNESS && call(CART_LOCKED, menu) ? Lock.CART : Lock.NONE;
    }

    /** Whether the saddle stays on: a cart is hitched to it. */
    static boolean saddleLocked(AbstractContainerMenu menu) {
        return changed(menu) && call(SADDLE_LOCKED, menu);
    }

    /** Whether its upgraded saddle is on (its gear places, stats and bond are there then). */
    static boolean upgraded(AbstractContainerMenu menu) {
        return changed(menu) && call(UPGRADED, menu);
    }

    /** Whether a cart is hitched to {@code horse}. */
    static boolean hasCart(AbstractHorse horse) {
        try {
            return present() && (boolean) HAS_CART.invoke(DATA_OF.invoke(horse));
        } catch (Throwable e) {
            return false;
        }
    }

    /** Whether {@code stack} is its item {@code path}. */
    static boolean is(ItemStack stack, String path) {
        net.minecraft.resources.ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return NAMESPACE.equals(key.getNamespace()) && path.equals(key.getPath());
    }

    /** Its upgraded saddle as a stack, for showing what its gear needs; empty when it is not there. */
    static ItemStack upgradedSaddle() {
        return own("upgraded_saddle");
    }

    /** Its horse cart's item, for showing that a hitched cart keeps a place; empty when it is not there. */
    static ItemStack cartItem() {
        return own("horse_cart_gear");
    }

    /** Its item {@code path} as a stack; empty when it is not there. */
    private static ItemStack own(String path) {
        net.minecraft.world.item.Item item = BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE, path));
        return item == net.minecraft.world.item.Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    /**
     * What goes to {@code place} on {@code horse}, one of each kind, as its screen's hints show them (the harness and the cart take
     * turns); empty when this horse has no such place (a carpet on a vanilla horse, a banner on a llama, gear its config turns off).
     */
    static List<ItemStack> samples(AbstractHorse horse, Place place) {
        List<ItemStack> candidates = switch (place) {
            case CHEST -> List.of(new ItemStack(net.minecraft.world.item.Items.CHEST),
                    new ItemStack(net.minecraft.world.item.Items.ENDER_CHEST));
            case HOOVES -> List.of(own("horse_hooves_gear"));
            case MEDKIT -> List.of(own("horse_medkit_gear"));
            case HARNESS -> List.of(own("horse_stabilizer_gear"), own("horse_cart_gear"));
            case CARPET -> List.of(new ItemStack(net.minecraft.world.item.Items.WHITE_CARPET));
            case BANNER -> List.of(new ItemStack(net.minecraft.world.item.Items.WHITE_BANNER));
        };
        List<ItemStack> fit = new java.util.ArrayList<>();
        for (ItemStack stack : candidates) {
            if (belongs(horse, place, stack)) {
                fit.add(stack);
            }
        }
        // One chest is enough to tell what goes there.
        return place == Place.CHEST && fit.size() > 1 ? fit.subList(0, 1) : fit;
    }

    /** Whether the key pressed is its key for the player's own inventory (from the horse's, as on its screen). */
    static boolean riderKey(int keyCode, int scanCode) {
        return riderMapping() instanceof net.minecraft.client.KeyMapping key && key.matches(keyCode, scanCode);
    }

    private static Object riderMapping() {
        return RIDER_IS_INVENTORY && present() ? net.minecraft.client.Minecraft.getInstance().options.keyInventory : RIDER_KEY;
    }

    /** Whether the key pressed is its key for the hitched cart's menu. */
    static boolean cartKey(int keyCode, int scanCode) {
        return CART_KEY instanceof net.minecraft.client.KeyMapping key && key.matches(keyCode, scanCode);
    }

    /** Its rider tab's tooltip on the horse's screen, with its key: "Open player inventory (I)". */
    static Component riderTabTip() {
        return Component.translatable("gui.icys-better-horses.rider_panel.to_rider", keyName(riderMapping()));
    }

    /** Its cart tab's tooltip, with its key: "Cart (C)". */
    static Component cartTabTip() {
        return Component.translatable("gui.icys-better-horses.cart.open", keyName(CART_KEY));
    }

    private static Component keyName(Object key) {
        return key instanceof net.minecraft.client.KeyMapping mapping ? mapping.getTranslatedKeyMessage() : Component.empty();
    }

    /** Sends its payload to the server as the game sends a mod's payload (its cart tab does the same through its loader). */
    private static void sendPayload(Object payload) {
        net.minecraft.client.multiplayer.ClientPacketListener connection = net.minecraft.client.Minecraft.getInstance().getConnection();
        if (connection != null) {
            connection.send(new net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket(
                    (net.minecraft.network.protocol.common.custom.CustomPacketPayload) payload));
        }
    }

    /** Asks the server for the menu of the cart hitched to {@code horse}, as its cart tab does; false when it cannot. */
    static boolean openCart(AbstractHorse horse) {
        if (CART_MENU == null || SEND == null || !hasCart(horse)) {
            return false;
        }
        try {
            SEND.invoke(CART_MENU.invoke(horse.getId()));
            return true;
        } catch (Throwable e) {
            HandsOnVanilla.LOGGER.warn("The mount station could not open the cart of Icy's Better Horses", e);
            return false;
        }
    }

    /** Its bond with {@code horse}, or -1 when it cannot be read. */
    static int bond(AbstractHorse horse) {
        try {
            return (int) BOND.invoke(DATA_OF.invoke(horse));
        } catch (Throwable e) {
            return -1;
        }
    }

    /**
     * Where its model last drew the worked horse's body, as the corners of its boxes (world positions); empty until it has been
     * drawn at the station, or for an animal it does not draw.
     */
    static List<net.minecraft.world.phys.Vec3> bodyCorners() {
        return bodyCorners;
    }

    /** Where it last drew the chest on the worked horse's back, as corners; empty while it carries none. */
    static List<net.minecraft.world.phys.Vec3> chestCorners() {
        return chestCorners;
    }

    /**
     * Before one of its layers draws the worked horse: where its model has the body now, relative to the horse's
     * feet (the pose at the feet undone, {@link #drawing}), so any camera or shader pass gives the same.
     */
    private static void measureBody(Object layer, com.mojang.blaze3d.vertex.PoseStack pose, AbstractHorse horse, float partialTick) {
        if (feetInverse == null || MODEL_BODY == null || LAYER_PARENT == null || measureFailed) {
            return;
        }
        try {
            Object parent = LAYER_PARENT.get(layer);
            Object model = ((net.minecraft.client.renderer.entity.RenderLayerParent<?, ?>) parent).getModel();
            com.mojang.blaze3d.vertex.PoseStack local = local(pose);
            net.minecraft.world.phys.Vec3 feet = horse.getPosition(partialTick);
            bodyCorners.clear();
            local.pushPose();
            ((net.minecraft.client.model.geom.ModelPart) MODEL_ROOT.invoke(model)).translateAndRotate(local);
            ((net.minecraft.client.model.geom.ModelPart) MODEL_BODY.invoke(model)).visit(local, (at, path, index, cube) -> {
                if (path.isEmpty()) {
                    corners(at, cube, feet, bodyCorners);
                }
            });
            local.popPose();
        } catch (Throwable e) {
            measureFailed = true;
            bodyCorners.clear();
            HandsOnVanilla.LOGGER.warn("The mount station cannot measure Icy's Better Horses' horses: their places stand where a "
                    + "horse has them", e);
        }
    }

    /** After its chest layer has set its model up for the worked horse: where the chest is drawn. */
    private static void measureChest(Object layer, Object model, com.mojang.blaze3d.vertex.PoseStack pose, AbstractHorse horse,
            float partialTick) {
        if (feetInverse == null || MODEL_BODY == null || LAYER_PARENT == null || measureFailed) {
            return;
        }
        try {
            com.mojang.blaze3d.vertex.PoseStack local = local(pose);
            net.minecraft.world.phys.Vec3 feet = horse.getPosition(partialTick);
            chestCorners.clear();
            ((net.minecraft.client.model.geom.ModelPart) MODEL_ROOT.invoke(model)).visit(local,
                    (at, path, index, cube) -> corners(at, cube, feet, chestCorners));
        } catch (Throwable e) {
            measureFailed = true;
            chestCorners.clear();
        }
    }

    /** {@code pose} with the pose at the horse's feet undone. */
    private static com.mojang.blaze3d.vertex.PoseStack local(com.mojang.blaze3d.vertex.PoseStack pose) {
        com.mojang.blaze3d.vertex.PoseStack local = new com.mojang.blaze3d.vertex.PoseStack();
        local.last().pose().set(feetInverse).mul(pose.last().pose());
        return local;
    }

    /** The eight corners of {@code cube} as drawn at {@code at}, added to {@code out} as world positions. */
    private static void corners(com.mojang.blaze3d.vertex.PoseStack.Pose at, net.minecraft.client.model.geom.ModelPart.Cube cube,
            net.minecraft.world.phys.Vec3 feet, List<net.minecraft.world.phys.Vec3> out) {
        for (int i = 0; i < 8; i++) {
            float x = ((i & 1) == 0 ? cube.minX : cube.maxX) / 16.0F;
            float y = ((i & 2) == 0 ? cube.minY : cube.maxY) / 16.0F;
            float z = ((i & 4) == 0 ? cube.minZ : cube.maxZ) / 16.0F;
            org.joml.Vector3f p = at.pose().transformPosition(x, y, z, new org.joml.Vector3f());
            out.add(feet.add(p.x(), p.y(), p.z()));
        }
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

    /** The chests whose storage is the horse's own (its tag {@code gear/chest}): taken off, it drops what the storage holds. */
    private static final net.minecraft.tags.TagKey<net.minecraft.world.item.Item> STORAGE_CHESTS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ITEM, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(NAMESPACE, "gear/chest"));

    /**
     * Whether taking {@code chest} off its chest place would spill things on the ground: a storage chest (not an ender chest,
     * whose grid is the player's own ender storage) while its storage grid in {@code menu} holds anything.
     */
    public static boolean chestSpills(AbstractContainerMenu menu, ItemStack chest) {
        if (!chest.is(STORAGE_CHESTS)) {
            return false;
        }
        for (int index : storageSlots(menu)) {
            if (!menu.slots.get(index).getItem().isEmpty()) {
                return true;
            }
        }
        return false;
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
