package com.nulltronprime.createnuclearpower.mixin;

import com.nulltronprime.createnuclearpower.client.CNPModels;
import com.nulltronprime.createnuclearpower.client.CNPRenderHooks;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock.HeatLevel;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerRenderer;
import com.simibubi.create.content.contraptions.behaviour.MovementContext;
import com.simibubi.create.content.contraptions.render.ContraptionMatrices;
import com.simibubi.create.foundation.virtualWorld.VirtualRenderWorld;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.createmod.catnip.animation.LerpedFloat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlazeBurnerRenderer.class)
public class BlazeBurnerRendererMixin {

    @Inject(method = "getBlazeModel", at = @At("RETURN"), cancellable = true, remap = false)
    private static void cnp$nuclearModel(HeatLevel heatLevel, boolean active,
                                          CallbackInfoReturnable<PartialModel> cir) {
        if (heatLevel.name().equals("NUCLEAR") || (CNPRenderHooks.isNuclearOverride() && heatLevel == HeatLevel.SEETHING)) {
            CNPRenderHooks.setNuclearOverride(false);
            cir.setReturnValue(active ? CNPModels.BLAZE_SUPER_NUCLEAR_ACTIVE : CNPModels.BLAZE_SUPER_NUCLEAR);
        }
    }

    @ModifyArg(method = "renderSafe", at = @At(value = "INVOKE", target = "Lcom/simibubi/create/content/processing/burner/BlazeBurnerRenderer;renderShared(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/block/state/BlockState;Lcom/simibubi/create/content/processing/burner/BlazeBurnerBlock$HeatLevel;FFZZLdev/engine_room/flywheel/lib/model/baked/PartialModel;I)V"), index = 5, remap = false)
    private static HeatLevel cnp$nuclearArgHeatLevel(HeatLevel heatLevel) {
        if (heatLevel.name().equals("NUCLEAR")) {
            CNPRenderHooks.setNuclearOverride(true);
            return HeatLevel.SEETHING;
        }
        return heatLevel;
    }
}
