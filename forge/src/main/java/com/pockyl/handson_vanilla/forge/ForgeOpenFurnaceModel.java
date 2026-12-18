package com.pockyl.handson_vanilla.forge;

import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.ChunkRenderTypeSet;
import net.minecraftforge.client.event.ModelEvent;
import net.minecraftforge.client.model.BakedModelWrapper;
import net.minecraftforge.client.model.data.ModelData;

import com.pockyl.handson_vanilla.client.FurnaceKind;
import com.pockyl.handson_vanilla.client.OpenFurnaceModel;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;

/**
 * {@link OpenFurnaceModel} on Forge. Diegesis wraps the furnaces' models first (its mod comes before this one), to hide the block
 * while a station stands in for it: this model asks that one for the block's data and draws nothing while it hides the block. The
 * open model is drawn cut out, as this mod's furnace models say by their {@code render_type}.
 */
final class ForgeOpenFurnaceModel extends OpenFurnaceModel {
    private static final ChunkRenderTypeSet CUTOUT = ChunkRenderTypeSet.of(RenderType.cutout());
    private static final String HIDEABLE = "com.pockyl.diegesis.forge.HideableModel";

    private ForgeOpenFurnaceModel(BakedModel own, BlockState state, FurnaceKind kind, BakedModel open, OpenFurnaceModel.Bake bake) {
        super(own, state, kind, open, bake);
    }

    /** Puts the open model in place of other mods' furnaces' own, once the models are baked. */
    static void wrapAll(ModelEvent.ModifyBakingResult event) {
        Map<ResourceLocation, BakedModel> models = event.getModels();
        OpenFurnaceModel.Bake bake = OpenFurnaceModel.newBake();
        OpenFurnaceModel.candidates().forEach((id, state) -> {
            BakedModel own = models.get(id);
            BlockState vanilla = OpenFurnaceModel.vanilla(state);
            if (own != null && vanilla != null) {
                BakedModel open = models.get(BlockModelShaper.stateToModelLocation(vanilla));
                models.put(id, OpenFurnaceModel.wrap(bake, state, own, plain(own), open, ForgeOpenFurnaceModel::new));
            }
        });
    }

    /** The model under Diegesis' wrapper, which changes nothing but hides the block at a station. */
    private static BakedModel plain(BakedModel model) {
        if (model instanceof BakedModelWrapper<?> && model.getClass().getName().equals(HIDEABLE)) {
            try {
                Field original = BakedModelWrapper.class.getDeclaredField("originalModel");
                original.setAccessible(true);
                return (BakedModel) original.get(model);
            } catch (ReflectiveOperationException | RuntimeException e) {
                return model;
            }
        }
        return model;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return own().getModelData(level, pos, state, data);
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        // The own model draws its top (a full cube's) unless it hides the block.
        if (own().getQuads(state, Direction.UP, random, data, null).isEmpty()) {
            return List.of();
        }
        return getQuads(state, side, random);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return CUTOUT;
    }
}
