package com.nulltronprime.createnuclearpower.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.createmod.catnip.render.CachedBuffers;
import net.createmod.catnip.render.SuperByteBuffer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;

public class CentrifugeCylinderRenderer extends KineticBlockEntityRenderer<CentrifugeCylinderBlockEntity> {

    private static final float SIDE = 3 / 16f;
    private static final float FLOOR = 1 / 16f;
    private static final float LID = 3 / 16f;

    public CentrifugeCylinderRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(CentrifugeCylinderBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        super.renderSafe(be, partialTicks, ms, buffer, light, overlay);
        FluidStack gas = be.getGas();
        if (!be.isController() || gas.isEmpty())
            return;

        CNPRenderHooks.gasTankPressure = be.getPressure();
        CNPRenderHooks.gasTankMaxPressure = CentrifugeCylinderBlockEntity.MAX_PRESSURE;
        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(gas, SIDE, FLOOR, SIDE,
                1 - SIDE, be.getHeight() - (be.hasLid() ? LID : 0), 1 - SIDE, buffer, ms, light, false, true);
        CNPRenderHooks.gasTankPressure = 0f;
    }

    @Override
    protected SuperByteBuffer getRotatedModel(CentrifugeCylinderBlockEntity be, BlockState state) {
        return CachedBuffers.partial(CNPModels.CENTRIFUGE_ROTOR, state);
    }

    @Override
    public boolean shouldRenderOffScreen(CentrifugeCylinderBlockEntity be) {
        return be.isController();
    }
}
