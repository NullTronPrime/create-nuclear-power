package com.nulltronprime.createnuclearpower.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

public class ReactionChamberRenderer extends SafeBlockEntityRenderer<ReactionChamberBlockEntity> {

    public ReactionChamberRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    protected void renderSafe(ReactionChamberBlockEntity be, float partialTicks, PoseStack ms,
                              MultiBufferSource buffer, int light, int overlay) {
        if (!be.isController() || !be.hasWindow())
            return;

        List<FluidStack> fluids = new ArrayList<>(be.getFluidContents());
        if (fluids.isEmpty())
            return;

        List<FluidStack> liquids = new ArrayList<>();
        List<FluidStack> gases = new ArrayList<>();
        long liquidMb = 0;
        long gasMb = 0;
        for (FluidStack fluid : fluids) {
            if (isGas(fluid)) {
                gases.add(fluid);
                gasMb += fluid.getAmount();
            } else {
                liquids.add(fluid);
                liquidMb += fluid.getAmount();
            }
        }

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
        float liquidFraction = Math.min(1f, liquidMb / (float) capacity);
        float liquidTop = Math.min(yTop, yBottom + totalHeight * liquidFraction);

        // Liquids fill from the bottom up and take up real volume.
        float currentY = yBottom;
        for (FluidStack liquid : liquids) {
            float nextY = Math.min(liquidTop,
                    currentY + totalHeight * (liquid.getAmount() / (float) capacity));
            if (nextY > currentY) {
                NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(liquid.copy(), xMin, currentY, zMin,
                        xMax, nextY, zMax, buffer, ms, light, false, true);
            }
            currentY = nextY;
        }

        // Gases are compressible and always fill all space above the liquids,
        // split between the gas types by their amounts.
        if (gasMb > 0 && liquidTop < yTop) {
            float gasSpace = yTop - liquidTop;
            currentY = liquidTop;
            for (FluidStack gas : gases) {
                float gasLayer = gasSpace * (gas.getAmount() / (float) gasMb);
                float nextY = Math.min(yTop, currentY + gasLayer);
                if (nextY > currentY) {
                    NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(gas.copy(), xMin, currentY, zMin,
                            xMax, nextY, zMax, buffer, ms, light, false, true);
                }
                currentY = nextY;
            }
        }
        ms.popPose();

        CNPRenderHooks.gasTankPressure = 0f;
    }

    private static boolean isGas(FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid().builtInRegistryHolder().is(ModFluidTags.GASES);
    }

    @Override
    public boolean shouldRenderOffScreen(ReactionChamberBlockEntity be) {
        return be.isController();
    }
}
