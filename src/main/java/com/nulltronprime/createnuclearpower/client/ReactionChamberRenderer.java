package com.nulltronprime.createnuclearpower.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

public class ReactionChamberRenderer extends SafeBlockEntityRenderer<ReactionChamberBlockEntity> {

    public ReactionChamberRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(ReactionChamberBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        if (!be.isController() || !be.hasWindow())
            return;

        List<FluidStack> gases = be.getGasContents();
        if (gases.isEmpty())
            return;

        float capHeight = 1 / 4f;
        float tankHullWidth = 1 / 16f + 1 / 128f;
        float xMin = tankHullWidth;
        float xMax = xMin + be.getWidth() - 2 * tankHullWidth;
        float zMin = tankHullWidth;
        float zMax = zMin + be.getWidth() - 2 * tankHullWidth;
        float yBottom = capHeight;
        float yTop = be.getHeight() - capHeight;
        float totalHeight = yTop - yBottom;
        int capacity = be.getCapacityMb();
        if (capacity <= 0 || totalHeight <= 0)
            return;

        CNPRenderHooks.gasTankPressure = be.getMaxPressure();
        CNPRenderHooks.gasTankMaxPressure = be.getMaxPressure();

        ms.pushPose();
        float currentY = yBottom;
        for (FluidStack gas : gases) {
            float layerHeight = totalHeight * (gas.getAmount() / (float) capacity);
            if (layerHeight <= 0)
                continue;
            float nextY = Math.min(yTop, currentY + layerHeight);
            NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(gas.copy(), xMin, currentY, zMin,
                    xMax, nextY, zMax, buffer, ms, light, false, true);
            currentY = nextY;
        }
        ms.popPose();

        CNPRenderHooks.gasTankPressure = 0f;
    }

    @Override
    public boolean shouldRenderOffScreen(ReactionChamberBlockEntity be) {
        return be.isController();
    }
}
