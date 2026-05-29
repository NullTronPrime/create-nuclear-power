package com.nulltronprime.createnuclearpower.mixin;

import com.simibubi.create.content.fluids.tank.FluidTankBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlock;
import com.simibubi.create.content.kinetics.steamEngine.SteamEngineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SteamEngineBlockEntity.class)
public class SteamEngineBlockEntityMixin {

    @Inject(method = "isValid", at = @At("RETURN"), cancellable = true, remap = false)
    private void acceptNuclearTank(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue())
            return;

        SteamEngineBlockEntity self = (SteamEngineBlockEntity) (Object) this;
        Level level = self.getLevel();
        if (level == null)
            return;

        BlockState state = self.getBlockState();
        Direction dir = SteamEngineBlock.getConnectedDirection(state).getOpposite();
        BlockPos adjacentPos = self.getBlockPos().relative(dir);
        BlockState adjacentState = level.getBlockState(adjacentPos);

        if (adjacentState.getBlock() instanceof FluidTankBlock)
            cir.setReturnValue(true);
    }
}
