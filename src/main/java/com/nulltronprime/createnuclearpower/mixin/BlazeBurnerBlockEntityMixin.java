package com.nulltronprime.createnuclearpower.mixin;

import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BlazeBurnerBlockEntity.class)
public class BlazeBurnerBlockEntityMixin {
    @Unique
    private static BlazeBurnerBlock.HeatLevel cnp$GAS;

    @Unique
    private boolean cnp$wasSeething = false;

    @Unique
    private static BlazeBurnerBlock.HeatLevel cnp$gasLevel() {
        if (cnp$GAS == null) {
            cnp$GAS = java.lang.Enum.valueOf(BlazeBurnerBlock.HeatLevel.class, "NUCLEAR");
        }
        return cnp$GAS;
    }

    @Shadow(remap = false)
    protected void setBlockHeat(BlazeBurnerBlock.HeatLevel heat) {}

    @Inject(method = "applyCreativeFuel", at = @At("HEAD"), remap = false)
    private void cnp$beforeCreativeFuel(CallbackInfo ci) {
        BlazeBurnerBlockEntity self = (BlazeBurnerBlockEntity) (Object) this;
        cnp$wasSeething = self.getHeatLevelFromBlock() == BlazeBurnerBlock.HeatLevel.SEETHING;
    }

    @Inject(method = "applyCreativeFuel", at = @At("TAIL"), remap = false)
    private void cnp$afterCreativeFuel(CallbackInfo ci) {
        if (!cnp$wasSeething) return;
        setBlockHeat(cnp$gasLevel());
        ((BlazeBurnerBlockEntity) (Object) this).notifyUpdate();
    }
}
