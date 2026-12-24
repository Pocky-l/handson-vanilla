package com.pockyl.handson_vanilla;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.parrot.Parrot;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/**
 * Which animals a hand pets, and which use clicks are free for it. Petting sends nothing and starts only where the game, and
 * every other mod, did nothing with the click. The one click it takes is the empty hand's on the player's own dog, cat or parrot:
 * that pets, and sneaking with it gives the game's order to sit or stand. Kept free of client classes for the game tests.
 */
public final class PettingRules {
    private PettingRules() {
    }

    /**
     * An animal that lets itself be petted now: a calm one, whoever owns it. Not one that attacks, an undead horse, an armadillo rolled
     * up, one in the air, a happy ghast or a nautilus, nor one ridden or riding. What only the server knows (whom a bear is about to go for) shows here once it attacks.
     */
    public static boolean canBePetted(Entity entity) {
        return entity instanceof Animal animal && animal.isAlive() && !animal.isInvisible() && animal.hurtTime == 0
                && !(animal instanceof Enemy) && !animal.is(EntityTypeTags.UNDEAD)
                && !animal.isAggressive() && !(animal instanceof NeutralMob neutral && neutral.isAngry())
                && !(animal instanceof PolarBear bear && bear.isStanding())
                && !(animal instanceof Armadillo armadillo && armadillo.isScared())
                && !(animal instanceof HappyGhast) && !(animal instanceof AbstractNautilus)
                && !(animal instanceof Bee bee && bee.isFlying()) && !(animal instanceof Parrot parrot && parrot.isFlying())
                && !animal.isVehicle() && !animal.isPassenger();
    }

    /**
     * The player's own dog, cat or parrot, which the game sits down or gets up by an empty hand. Another mod's animal is not
     * one: its click may do anything. Nor is a pet on the player's lead: the click takes the lead off.
     */
    public static boolean isOwnPet(Entity entity, Player player) {
        return entity instanceof TamableAnimal pet && (pet instanceof Wolf || pet instanceof Cat || pet instanceof Parrot)
                && BuiltInRegistries.ENTITY_TYPE.getKey(pet.getType()).getNamespace().equals(Identifier.DEFAULT_NAMESPACE)
                && pet.isTame() && pet.isOwnedBy(player) && pet.getLeashHolder() != player;
    }

    /**
     * Whether a click on the player's own pet pets it instead of giving the order.
     *
     * @param sneaking the player sneaks: the click is the order
     * @param petted   the key is still down from petting this very pet: its repeats are no orders, whatever else is pressed
     */
    public static boolean takesClick(boolean sneaking, boolean petted) {
        return !sneaking || petted;
    }

    /**
     * Whether a use click is free for petting.
     *
     * @param aimed something was under the game's crosshair, so the game had something to ask
     * @param asked the game did ask it: if not, another mod cancelled the click first and it is that mod's
     * @param used  something was done with the click
     */
    public static boolean isFree(boolean aimed, boolean asked, boolean used) {
        return !used && (asked || !aimed);
    }
}
