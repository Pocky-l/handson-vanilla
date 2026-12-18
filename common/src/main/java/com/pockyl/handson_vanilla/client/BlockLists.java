package com.pockyl.handson_vanilla.client;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;

import com.pockyl.handson_vanilla.HandsOnVanilla;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What the stations ({@link StationBlocks}) and the hand animations ({@code hands.HandBlocks}) share in telling other mods' blocks
 * of a kind: the tags they listen to and the player's lists of ids.
 */
public final class BlockLists {
    private BlockLists() {
    }

    /**
     * Our own tag first (a datapack fills it, and the server sends it even without the mod), then the tags mods share on 1.20.1
     * under each of {@code common}'s names: Fabric's {@code c:} and Forge's {@code forge:}.
     */
    public static List<TagKey<Block>> tags(String own, String... common) {
        List<TagKey<Block>> all = new ArrayList<>();
        all.add(tag(HandsOnVanilla.MOD_ID, own));
        for (String name : common) {
            for (String namespace : new String[] {"c", "forge"}) {
                all.add(tag(namespace, name));
            }
        }
        return List.copyOf(all);
    }

    public static TagKey<Block> tag(String namespace, String path) {
        return TagKey.create(Registries.BLOCK, new ResourceLocation(namespace, path));
    }

    /**
     * A player's list as a config file writes it ({@code key=...}): ids to add, {@code !}ids to leave out, separated by commas or
     * spaces. Lower case; what is no id is reported and left out.
     */
    public static Set<String> parse(String key, String value) {
        Set<String> ids = new HashSet<>();
        for (String part : value.split("[,\\s]+")) {
            String entry = part.trim().toLowerCase(Locale.ROOT);
            if (entry.isEmpty()) {
                continue;
            }
            String id = entry.startsWith("!") ? entry.substring(1) : entry;
            if (ResourceLocation.tryParse(id) == null || !id.contains(":")) {
                HandsOnVanilla.LOGGER.warn("{}: {} is no block id (namespace:path), left out", key, entry);
                continue;
            }
            ids.add(entry);
        }
        return Set.copyOf(ids);
    }

    /** What a player's list says of a block: true, added; false, left out ({@code !}); null, not named. */
    public static Boolean said(Set<String> list, ResourceLocation block) {
        if (list == null || list.isEmpty()) {
            return null;
        }
        String id = block.toString();
        if (list.contains("!" + id)) {
            return false;
        }
        return list.contains(id) ? Boolean.TRUE : null;
    }
}
