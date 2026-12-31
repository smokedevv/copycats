package com.copycatsplus.copycats.foundation.copycat.model.kinetic.fabric;

import com.copycatsplus.copycats.foundation.copycat.ICopycatBlockEntity;
import com.copycatsplus.copycats.utility.fabric.ModelDataUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.model.ModelDataContext;
import com.simibubi.create.foundation.model.data.ModelData;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderHelper;
import dev.engine_room.flywheel.api.model.Model;
import dev.engine_room.flywheel.lib.model.baked.BakedModelBuilder;
import dev.engine_room.flywheel.lib.model.baked.VirtualBlockGetter;
import net.createmod.catnip.render.SuperByteBuffer;
import net.fabricmc.fabric.api.blockview.v2.FabricBlockView;
import net.fabricmc.fabric.api.rendering.data.v1.RenderAttachedBlockView;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.atomic.AtomicReference;

public class KineticCopycatRendererImpl {

    /**
     * Bakes the copycat model of a kinetic copycat into a buffer the block entity renderer can draw.
     * <p>
     * The model data is marked as virtual, because the kinetic copycat models only render their material
     * in a virtual (block entity) context - the terrain pass draws the static parts only.
     */
    public static SuperByteBuffer renderBuffer(BakedModel model, ICopycatBlockEntity be, PoseStack ms) {
        WrappedRenderWorldFabric renderWorld = new WrappedRenderWorldFabric(be);
        ModelData data = prepareModelData(renderWorld, model, be);

        return new BakedModelWithDataBuilder(model)
                .withRenderWorld(renderWorld)
                .withRenderPos(be.getBlockPos())
                .withReferenceState(be.getBlockState())
                .withPoseStack(ms)
                .withData(data)
                .build();
    }

    /**
     * Bakes the copycat model into a Flywheel instance, used by the visuals of the kinetic copycats.
     * <p>
     * Flywheel tessellates through the vanilla model renderer, which does not know about model data.
     * The data is therefore published through {@link ModelDataContext} for the duration of the bake.
     */
    public static Model instancedModel(BakedModel model, ICopycatBlockEntity be) {
        WrappedRenderWorldFabric renderWorld = new WrappedRenderWorldFabric(be);
        ModelData data = prepareModelData(renderWorld, model, be);

        AtomicReference<Model> instance = new AtomicReference<>();
        ModelDataContext.with(data, null, () -> instance.set(new BakedModelBuilder(model)
                .level(renderWorld)
                .pos(be.getBlockPos())
                .build()));
        return instance.get();
    }

    /**
     * Gathers the model data of the copycat, the same way the NeoForge implementation does: the block
     * entity's data is merged with the virtual marker, the model is asked to gather its own data, and the
     * result is marked as virtual.
     */
    private static ModelData prepareModelData(BlockAndTintGetter renderWorld, BakedModel model, ICopycatBlockEntity be) {
        ModelData blockEntityData = ModelDataUtils.mergeData(
                ((BlockEntity) be).getModelData(),
                VirtualRenderHelper.VIRTUAL_DATA
        ).build();
        ModelData renderData = model.getModelData(renderWorld, be.getBlockPos(), be.getBlockState(), blockEntityData);
        ModelData.Builder builder = ModelData.builder();
        ModelDataUtils.copyModelData(renderData, builder);
        builder.with(VirtualRenderHelper.VIRTUAL_PROPERTY, true);
        return builder.build();
    }

    @SuppressWarnings("deprecation")
    private static class WrappedRenderWorldFabric extends VirtualBlockGetter implements RenderAttachedBlockView, LevelHeightAccessor, FabricBlockView {
        private final ICopycatBlockEntity be;
        private final BlockAndTintGetter level;
        private final BlockPos targetPos;
        private final BlockState material;

        public WrappedRenderWorldFabric(ICopycatBlockEntity be) {
            super(p -> 0, p -> 0);
            this.be = be;
            this.level = be.getLevel();
            this.targetPos = be.getBlockPos();
            this.material = be.getMaterial();
        }

        public BlockAndTintGetter getWrappedLevel() {
            return this.level;
        }

        @Override
        @Nullable
        public BlockEntity getBlockEntity(@NotNull BlockPos pos) {
            if (!pos.equals(targetPos)) return null;
            return level.getBlockEntity(pos);
        }

        @Override
        public @NotNull BlockState getBlockState(@NotNull BlockPos pos) {
            if (!pos.equals(targetPos)) return material;
            return level.getBlockState(pos);
        }

        @Override
        public @NotNull FluidState getFluidState(@NotNull BlockPos pos) {
            if (!pos.equals(targetPos)) return Fluids.EMPTY.defaultFluidState();
            return level.getFluidState(pos);
        }

        @Override
        public float getShade(@NotNull Direction direction, boolean shade) {
            return 1;
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver resolver) {
            var connection = net.minecraft.client.Minecraft.getInstance().getConnection();
            if (connection == null) return -1;
            var registryAccess = connection.registryAccess();
            var biomeRegistry = registryAccess.registryOrThrow(Registries.BIOME);
            var plainsBiome = biomeRegistry.getOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS);
            return resolver.getColor(plainsBiome, pos.getX(), pos.getZ());
        }

        @Override
        @Nullable
        public Object getBlockEntityRenderAttachment(@NotNull BlockPos pos) {
            if (!pos.equals(targetPos)) return null;
            if (getWrappedLevel() instanceof RenderAttachedBlockView view) {
                return view.getBlockEntityRenderAttachment(pos);
            }
            return null;
        }

        /**
         * Exposes the copycat's model data as render data, so that models reading the data from the level
         * (the Fabric renderer API path) see the same data as the ones reading it from the context.
         */
        @Override
        @Nullable
        public Object getBlockEntityRenderData(@NotNull BlockPos pos) {
            if (!pos.equals(targetPos)) return null;
            return ((BlockEntity) be).getModelData();
        }

        @Override
        public int getMinBuildHeight() {
            return level instanceof LevelHeightAccessor accessor ? accessor.getMinBuildHeight() : 0;
        }

        @Override
        public int getMaxBuildHeight() {
            return level instanceof LevelHeightAccessor accessor ? accessor.getMaxBuildHeight() : 256;
        }

        @Override
        public int getHeight() {
            return level instanceof LevelHeightAccessor accessor ? accessor.getHeight() : 256;
        }
    }
}
