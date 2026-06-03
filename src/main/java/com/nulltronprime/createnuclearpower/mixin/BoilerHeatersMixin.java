package com.nulltronprime.createnuclearpower.mixin;

import com.simibubi.create.content.fluids.tank.BoilerHeaters;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BoilerHeaters.class)
public class BoilerHeatersMixin {
    @Inject(method = "blazeBurner", at = @At("RETURN"), cancellable = true, remap = false)
    private static void cnp$nuclearHeat(Level level, BlockPos pos, BlockState state,
                                         CallbackInfoReturnable<Integer> cir) {
        if (state.hasProperty(BlazeBurnerBlock.HEAT_LEVEL)
            && state.getValue(BlazeBurnerBlock.HEAT_LEVEL).name().equals("NUCLEAR")) {
            cir.setReturnValue(4);
        }
    }
}
