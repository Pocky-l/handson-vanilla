package com.pockyl.handson_vanilla.neoforge;

import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockModelPart;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.block.model.SimpleModelWrapper;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.QuadCollection;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;

import com.pockyl.handson_vanilla.client.FurnaceKind;
import com.pockyl.handson_vanilla.client.OpenFurnaceModel;

import java.util.Map;
import java.util.function.Supplier;

/**
 * {@link OpenFurnaceModel} on NeoForge: its quads keep NeoForge's own data (normals, colours, shading) and its parts are drawn cut
 * out, as this mod's furnace models say by their {@code render_type}. Diegesis hides a block at a station while the chunk is
 * built, so nothing of the model's is asked for that.
 */
final class NeoForgeOpenFurnaceModel extends OpenFurnaceModel {
    private NeoForgeOpenFurnaceModel(BlockStateModel own, BlockState state, FurnaceKind kind, Supplier<BlockStateModel> open,
            OpenFurnaceModel.Bake bake) {
        super(own, state, kind, open, bake);
    }

    /** Puts the open model in place of other mods' furnaces' own, once the models are baked. */
    static void wrapAll(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        OpenFurnaceModel.Bake bake = OpenFurnaceModel.newBake();
        for (BlockState state : OpenFurnaceModel.candidates()) {
            BlockStateModel own = models.get(state);
            BlockState vanilla = OpenFurnaceModel.vanilla(state);
            BlockStateModel open = vanilla == null ? null : models.get(vanilla);
            if (own != null && open != null) {
                models.put(state, OpenFurnaceModel.wrap(bake, state, own, own, () -> open, NeoForgeOpenFurnaceModel::new));
            }
        }
    }

    @Override
    protected BakedQuad retextured(BakedQuad quad, TextureAtlasSprite to, long[] uvs) {
        return new BakedQuad(quad.position0(), quad.position1(), quad.position2(), quad.position3(), uvs[0], uvs[1], uvs[2], uvs[3],
                quad.tintIndex(), quad.direction(), to, quad.shade(), quad.lightEmission(), quad.bakedNormals(), quad.bakedColors(),
                quad.hasAmbientOcclusion());
    }

    @Override
    protected BlockModelPart part(QuadCollection quads, boolean ambientOcclusion, TextureAtlasSprite particle) {
        return new SimpleModelWrapper(quads, ambientOcclusion, particle, ChunkSectionLayer.CUTOUT);
    }
}
