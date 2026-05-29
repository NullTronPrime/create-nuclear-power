package com.nulltronprime.createnuclearpower.mixin;

import com.simibubi.create.content.fluids.tank.BoilerData;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BoilerData.class)
public class BoilerDataMixin {

    @Shadow(remap = false)
    float waterSupply;

    @Inject(method = "getMaxHeatLevelForBoilerSize", at = @At("RETURN"), cancellable = true, remap = false)
    private void removeSizeCap(int boilerSize, CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() != 18)
            return;
        int uncapped = boilerSize / 4;
        if (uncapped > 18)
            cir.setReturnValue(uncapped);
    }

    @Inject(method = "getMaxHeatLevelForWaterSupply", at = @At("RETURN"), cancellable = true, remap = false)
    private void removeWaterCap(CallbackInfoReturnable<Integer> cir) {
        if (cir.getReturnValueI() != 18)
            return;
        int uncapped = Mth.ceil(waterSupply) / 10;
        if (uncapped > 18)
            cir.setReturnValue(uncapped);
    }
}
