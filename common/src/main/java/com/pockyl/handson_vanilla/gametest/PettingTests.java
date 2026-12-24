package com.pockyl.handson_vanilla.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import com.pockyl.handson_vanilla.PettingRules;

import java.util.List;

/** Which animals a hand pets and which clicks are free for it, beside what the game itself does with an empty hand. */
public final class PettingTests {
    private PettingTests() {
    }

    public static void onlyCalmAnimalsArePetted(GameTestHelper helper) {
        for (EntityType<? extends Mob> type : List.of(EntityTypes.COW, EntityTypes.SHEEP, EntityTypes.PIG, EntityTypes.CHICKEN, EntityTypes.RABBIT,
                EntityTypes.CAT, EntityTypes.WOLF, EntityTypes.HORSE, EntityTypes.GOAT, EntityTypes.FOX)) {
            helper.assertTrue(PettingRules.canBePetted(spawn(helper, type)), type + " is petted");
        }
        for (EntityType<? extends Mob> type : List.of(EntityTypes.HOGLIN, EntityTypes.ZOMBIE_HORSE, EntityTypes.ZOMBIE, EntityTypes.VILLAGER,
                EntityTypes.COD, EntityTypes.HAPPY_GHAST, EntityTypes.NAUTILUS)) {
            helper.assertTrue(!PettingRules.canBePetted(spawn(helper, type)), type + " is not petted");
        }
        Animal calf = (Animal) spawn(helper, EntityTypes.COW);
        calf.setBaby(true);
        helper.assertTrue(PettingRules.canBePetted(calf), "a calf is petted");

        Wolf wolf = (Wolf) spawn(helper, EntityTypes.WOLF);
        wolf.setTimeToRemainAngry(200);
        helper.assertTrue(!PettingRules.canBePetted(wolf), "an angry wolf is not petted");
        Mob goat = spawn(helper, EntityTypes.GOAT);
        goat.setAggressive(true);
        helper.assertTrue(!PettingRules.canBePetted(goat), "an attacking animal is not petted");
        Mob horse = spawn(helper, EntityTypes.HORSE);
        spawn(helper, EntityTypes.CHICKEN).startRiding(horse, true, false);
        helper.assertTrue(!PettingRules.canBePetted(horse), "a ridden horse is not petted");
        helper.assertTrue(!PettingRules.canBePetted(horse.getFirstPassenger()), "nor its rider");
        helper.succeed();
    }

    public static void usedClicksNeverPet(GameTestHelper helper) {
        helper.assertTrue(PettingRules.isFree(true, true, false), "the game asked the animal and did nothing");
        helper.assertTrue(PettingRules.isFree(false, false, false), "a head beside the box, only air behind it");
        helper.assertTrue(!PettingRules.isFree(true, true, true), "the game used the click");
        helper.assertTrue(!PettingRules.isFree(true, false, false), "another mod took the click before the game asked");

        // The game's own answers to an empty hand, which the rule leans on.
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(!clicks(player, spawn(helper, EntityTypes.COW)), "a cow leaves the click free");
        helper.assertTrue(!clicks(player, spawn(helper, EntityTypes.WOLF)), "so does a wild wolf");
        helper.assertTrue(!clicks(player, spawn(helper, EntityTypes.CAT)), "and a stray cat");
        // The mock player is not in the level, where a pet looks its owner up by id: these two are told who it is.
        Wolf dog = new Wolf(EntityTypes.WOLF, helper.getLevel()) {
            @Override
            public LivingEntity getOwner() {
                return player;
            }
        };
        dog.tame(player);
        helper.assertTrue(clicks(player, dog) && dog.isOrderedToSit(), "the player's dog sits by it");
        Cat cat = new Cat(EntityTypes.CAT, helper.getLevel()) {
            @Override
            public LivingEntity getOwner() {
                return player;
            }
        };
        cat.tame(player);
        // A cat's server side sits it down but answers "pass"; the answer petting reads is the client's, which is "success".
        clicks(player, cat);
        helper.assertTrue(cat.isOrderedToSit(), "and the player's cat");

        // Those clicks pet instead, and are the order while sneaking.
        helper.assertTrue(PettingRules.isOwnPet(dog, player) && PettingRules.isOwnPet(cat, player), "both are the player's own");
        helper.assertTrue(!PettingRules.isOwnPet(dog, helper.makeMockPlayer(GameType.SURVIVAL)), "the dog is nobody else's");
        helper.assertTrue(!PettingRules.isOwnPet(spawn(helper, EntityTypes.WOLF), player), "a wild wolf is no pet");
        helper.assertTrue(!PettingRules.isOwnPet(spawn(helper, EntityTypes.HORSE), player), "a horse is for riding");
        helper.assertTrue(PettingRules.takesClick(false, false), "a click pets");
        helper.assertTrue(!PettingRules.takesClick(true, false), "a click while sneaking is the order");
        helper.assertTrue(PettingRules.takesClick(true, true), "the held key goes on petting");
        player.setShiftKeyDown(true);
        helper.assertTrue(clicks(player, dog) && !dog.isOrderedToSit(), "the game takes the order from a sneaking player");

        // So it does with any plain thing in the hand, which never pets: the way with a mod that takes the empty hand's Shift + click.
        player.setShiftKeyDown(false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        Parrot parrot = new Parrot(EntityTypes.PARROT, helper.getLevel()) {
            @Override
            public LivingEntity getOwner() {
                return player;
            }
        };
        parrot.tame(player);
        parrot.setOnGround(true);
        for (TamableAnimal pet : List.of(dog, cat, parrot)) {
            for (int click = 0; click < 2; click++) {
                boolean sat = pet.isOrderedToSit();
                clicks(player, pet);
                helper.assertTrue(pet.isOrderedToSit() != sat, "a stick in the hand gives the order to " + pet.getType());
            }
        }
        helper.succeed();
    }

    private static boolean clicks(Player player, Mob mob) {
        return mob.interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO).consumesAction();
    }

    private static Mob spawn(GameTestHelper helper, EntityType<? extends Mob> type) {
        Entity entity = type.create(helper.getLevel(), EntitySpawnReason.TRIGGERED);
        entity.setPos(helper.absoluteVec(new Vec3(1.5, 2.0, 1.5)));
        return (Mob) entity;
    }
}
