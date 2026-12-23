package com.pockyl.handson_vanilla.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;

import com.pockyl.handson_vanilla.client.hands.EntityAnswers;

import java.util.ArrayList;
import java.util.List;

/** What the server says of a frame or stand waits for the hand: only for the one it is on its way to, in order, and told once. */
public final class EntityAnswerTests {
    private EntityAnswerTests() {
    }

    public static void answersWaitForTheHand(GameTestHelper helper) {
        Entity stand = EntityTypes.ARMOR_STAND.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        Entity other = EntityTypes.ARMOR_STAND.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        List<String> told = new ArrayList<>();
        helper.assertTrue(!EntityAnswers.waits(stand.getId(), () -> told.add("early")), "nothing waits before a click");
        EntityAnswers.hold(stand);
        helper.assertTrue(EntityAnswers.isHeld(stand) && !EntityAnswers.isHeld(other), "only the clicked one is held");
        helper.assertTrue(!EntityAnswers.waits(other.getId(), () -> told.add("other")), "another's answer does not wait");
        helper.assertTrue(EntityAnswers.waits(stand.getId(), () -> told.add("first")), "the answer waits");
        helper.assertTrue(EntityAnswers.waits(stand.getId(), () -> told.add("second")), "the next waits too");
        EntityAnswers.tick();
        helper.assertTrue(told.isEmpty(), "nothing is told before the hand is there");
        EntityAnswers.tell(stand.getId());
        helper.assertTrue(told.equals(List.of("first", "second")), "told in order: " + told);
        helper.assertTrue(!EntityAnswers.waits(stand.getId(), () -> told.add("late")), "what comes later is told at once");
        EntityAnswers.tell(stand.getId());
        helper.assertTrue(told.size() == 2, "nothing is told twice");
        helper.succeed();
    }
}
