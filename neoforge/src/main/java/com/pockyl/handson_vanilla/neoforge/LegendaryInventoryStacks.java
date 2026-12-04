package com.pockyl.handson_vanilla.neoforge;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.IItemHandler;

import com.pockyl.diegesis.api.client.DiegesisClient;
import com.pockyl.diegesis.api.client.StackSource;
import com.pockyl.diegesis.api.client.StationView;
import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.AbstractList;
import java.util.List;

/**
 * Legendary Inventory keeps what does not fit the 36 slots in a store of its own: those stacks are offered at the stations beside
 * the inventory's, and a click on one sends Legendary Inventory's own pick, which brings the stack into the hotbar as its pick-block
 * does. Looked up by name: with a Legendary Inventory that has them elsewhere nothing of it shows at a station, logged once.
 */
final class LegendaryInventoryStacks implements StackSource {
    private static final String MOD_ID = "legendaryinventory";
    private static final String PACKAGE = "com.krampus.legendaryinventory.";

    /** {@code LegendaryInventoryApi.getExtendedInventory(Player)}: the store, an item handler; works on the client. */
    private final MethodHandle store;
    /** {@code new PickExtendedPacket(int)} and {@code LINet.toServer(CustomPacketPayload)}. */
    private final MethodHandle pick;
    private final MethodHandle send;

    private LegendaryInventoryStacks(MethodHandle store, MethodHandle pick, MethodHandle send) {
        this.store = store;
        this.pick = pick;
        this.send = send;
    }

    static void register() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return;
        }
        try {
            ClassLoader loader = LegendaryInventoryStacks.class.getClassLoader();
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> api = Class.forName(PACKAGE + "api.LegendaryInventoryApi", false, loader);
            Class<?> packet = Class.forName(PACKAGE + "net.PickExtendedPacket", false, loader);
            Class<?> net = Class.forName(PACKAGE + "net.LINet", false, loader);
            MethodHandle store = lookup.findStatic(api, "getExtendedInventory", MethodType.methodType(
                    Class.forName(PACKAGE + "api.IExtendedInventory", false, loader), Player.class));
            MethodHandle pick = lookup.findConstructor(packet, MethodType.methodType(void.class, int.class));
            MethodHandle send = lookup.findStatic(net, "toServer", MethodType.methodType(void.class, CustomPacketPayload.class));
            DiegesisClient.addStackSource(new LegendaryInventoryStacks(store, pick, send));
        } catch (ReflectiveOperationException | LinkageError changed) {
            HandsOnVanilla.LOGGER.warn("This Legendary Inventory keeps its store differently: its stacks are not offered at the stations",
                    changed);
        }
    }

    @Override
    public List<ItemStack> stacks(Player player) {
        IItemHandler handler;
        try {
            handler = (IItemHandler) store.invoke(player);
        } catch (Throwable failure) {
            throw new IllegalStateException("Legendary Inventory's store could not be read", failure);
        }
        if (handler == null) {
            return List.of();
        }
        // A view over the store, read once a frame: nothing is copied.
        return new AbstractList<>() {
            @Override
            public ItemStack get(int index) {
                return handler.getStackInSlot(index);
            }

            @Override
            public int size() {
                return handler.getSlots();
            }
        };
    }

    @Override
    public boolean click(StationView station, int index, int button, boolean shift) {
        try {
            send.invoke(pick.invoke(index));
        } catch (Throwable failure) {
            throw new IllegalStateException("Legendary Inventory's pick could not be sent", failure);
        }
        return true;
    }
}
