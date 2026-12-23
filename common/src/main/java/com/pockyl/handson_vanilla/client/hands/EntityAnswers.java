package com.pockyl.handson_vanilla.client.hands;

import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the server says an entity now looks like, held back until the hand is there: its answer to a click comes within a tick, and
 * the frame would hold its thing before the hand has brought it. Held for the own clicks only, two seconds at most, and told in the
 * order it came. Game thread only.
 */
public final class EntityAnswers {
    /** The longest an answer waits, ms: a motion that never came to its touch leaves nothing untold. */
    private static final long LONGEST = 2000L;
    private static final Map<Integer, Held> HELD = new HashMap<>();

    private static final class Held {
        private final long since = Util.getMillis();
        private final List<Runnable> answers = new ArrayList<>();
    }

    private EntityAnswers() {
    }

    /** From now on what comes for {@code entity} waits for {@link #tell}. */
    public static void hold(Entity entity) {
        tell(entity.getId());
        HELD.put(entity.getId(), new Held());
    }

    /** Whether a hand is on its way to the entity. */
    public static boolean isHeld(Entity entity) {
        return HELD.containsKey(entity.getId());
    }

    /** The hand is there: the entity becomes what the server said meanwhile, and what comes later is told at once. */
    public static void tell(int entity) {
        Held held = HELD.remove(entity);
        if (held != null) {
            held.answers.forEach(Runnable::run);
        }
    }

    /** Whether the answer for {@code entity} waits; {@code again} tells it then. */
    public static boolean waits(int entity, Runnable again) {
        Held held = HELD.isEmpty() ? null : HELD.get(entity);
        return held != null && held.answers.add(again);
    }

    /** Every tick: nothing waits longer than it may. */
    public static void tick() {
        if (HELD.isEmpty()) {
            return;
        }
        long now = Util.getMillis();
        for (int entity : List.copyOf(HELD.keySet())) {
            Held held = HELD.get(entity);
            if (held != null && now - held.since > LONGEST) {
                tell(entity);
            }
        }
    }

    /** Another world: what waited was said of entities that are gone. */
    public static void forget() {
        HELD.clear();
    }
}
