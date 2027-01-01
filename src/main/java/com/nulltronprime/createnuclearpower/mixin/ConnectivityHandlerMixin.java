package com.nulltronprime.createnuclearpower.mixin;

import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ConnectivityHandler.class, remap = false)
public class ConnectivityHandlerMixin {

    @Redirect(method = "tryToFormNewMultiOfWidth", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/FluidStack;isSameFluidSameComponents(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/FluidStack;)Z"))
    private static boolean cnp$ignoreGasTemperature(FluidStack first, FluidStack second) {
        return GasThermal.sameGas(first, second);
    }
}
