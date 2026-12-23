package com.pockyl.handson_vanilla.client;

import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;

/** On every entity's render state in the world: whose it is. The game draws an entity from its state alone. */
public interface DrawnEntity {
    Entity handson_vanilla$entity();

    void handson_vanilla$entity(Entity entity);

    /** Null for a state that was not read in the world, as the player's picture in the inventory. */
    static Entity of(EntityRenderState state) {
        return ((Object) state) instanceof DrawnEntity drawn ? drawn.handson_vanilla$entity() : null;
    }
}
