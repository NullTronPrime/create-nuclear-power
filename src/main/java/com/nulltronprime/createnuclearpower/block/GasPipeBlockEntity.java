package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.FluidPropagator;
import com.simibubi.create.content.fluids.FluidTransportBehaviour;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.*;

public class GasPipeBlockEntity extends FluidPipeBlockEntity {

    private static final float PASSIVE_FLOW_RATE = 1.0f;
    private static final int PASSIVE_INTERVAL = 5;

    public GasPipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public GasPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.GAS_PIPE.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        super.addBehaviours(behaviours);
        behaviours.removeIf(b -> b instanceof FluidTransportBehaviour);
        behaviours.add(new GasPipeFluidTransferBehaviour(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide)
            return;
        if (level.getGameTime() % PASSIVE_INTERVAL != 0)
            return;
        passiveEqualize();
    }

    private void passiveEqualize() {
        List<GasTankBlockEntity> tanks = findNetworkTanks();
        if (tanks.size() < 2)
            return;

        for (int i = 0; i < tanks.size(); i++) {
            for (int j = i + 1; j < tanks.size(); j++) {
                tryEqualize(tanks.get(i), tanks.get(j));
            }
        }
    }

    private void tryEqualize(GasTankBlockEntity tankA, GasTankBlockEntity tankB) {
        if (tankA == tankB) return;

        IFluidHandler handlerA = tankA.getTankInventory();
        IFluidHandler handlerB = tankB.getTankInventory();

        FluidStack fluidA = handlerA.getFluidInTank(0);
        FluidStack fluidB = handlerB.getFluidInTank(0);

        if (fluidA.isEmpty() && fluidB.isEmpty()) return;
        if (!fluidA.isEmpty() && !fluidB.isEmpty() && !FluidStack.isSameFluidSameComponents(fluidA, fluidB)) return;

        float pressureA = tankA.getGasHandler().getPressure();
        float pressureB = tankB.getGasHandler().getPressure();
        if (Math.abs(pressureA - pressureB) < 0.01f) return;

        GasTankBlockEntity source = pressureA > pressureB ? tankA : tankB;
        GasTankBlockEntity target = pressureA > pressureB ? tankB : tankA;

        FluidStack sourceFluid = pressureA > pressureB ? fluidA : fluidB;
        if (sourceFluid.isEmpty()) return;

        float pressureDiff = Math.abs(pressureA - pressureB);
        int sourceBlocks = source.getTotalTankSize();
        int targetBlocks = target.getTotalTankSize();
        if (sourceBlocks <= 0 || targetBlocks <= 0)
            return;

        double sourcePerBlock = (double) source.getGasHandler().getGasAmountDm3() / sourceBlocks;
        double targetPerBlock = (double) target.getGasHandler().getGasAmountDm3() / targetBlocks;
        double equilibriumDm3 = (sourcePerBlock - targetPerBlock)
                / (1.0 / sourceBlocks + 1.0 / targetBlocks);
        if (equilibriumDm3 <= 0)
            return;

        int transferAmount = (int) Math.min(equilibriumDm3 * 1000.0,
                pressureDiff * PASSIVE_FLOW_RATE * 1000.0);
        if (transferAmount <= 0)
            return;

        FluidStack drain = source.getTankInventory().drain(transferAmount, IFluidHandler.FluidAction.SIMULATE);
        if (drain.isEmpty()) return;

        FluidStack toInsert = drain.copy();
        int canAccept = target.getTankInventory().fill(toInsert, IFluidHandler.FluidAction.SIMULATE);
        if (canAccept <= 0) return;

        int actual = Math.min(drain.getAmount(), canAccept);
        toInsert.setAmount(actual);
        FluidStack drained = source.getTankInventory().drain(toInsert, IFluidHandler.FluidAction.EXECUTE);
        if (!drained.isEmpty()) {
            target.getTankInventory().fill(drained, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private List<GasTankBlockEntity> findNetworkTanks() {
        Set<BlockPos> visited = new HashSet<>();
        Set<BlockPos> tankControllers = new HashSet<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(worldPosition);

        while (!frontier.isEmpty()) {
            BlockPos pos = frontier.poll();
            if (!visited.add(pos)) continue;
            if (!level.isLoaded(pos)) continue;

            BlockState state = level.getBlockState(pos);
            boolean isPipe = state.getBlock() instanceof GasPipeBlock;
            if (!isPipe) continue;

            GasPipeBlockEntity pipeBE = (GasPipeBlockEntity) level.getBlockEntity(pos);
            if (pipeBE == null) continue;

            FluidTransportBehaviour ftb = pipeBE.getBehaviour(FluidTransportBehaviour.TYPE);
            if (ftb == null) continue;

            for (Direction dir : Direction.values()) {
                if (!ftb.canHaveFlowToward(state, dir)) continue;
                BlockPos neighbor = pos.relative(dir);
                if (visited.contains(neighbor)) continue;
                if (!level.isLoaded(neighbor)) continue;

                BlockEntity be = level.getBlockEntity(neighbor);
                if (be instanceof GasTankBlockEntity gte) {
                    GasTankBlockEntity controller = (GasTankBlockEntity) gte.getControllerBE();
                    if (controller != null) {
                        tankControllers.add(controller.getBlockPos());
                    }
                } else if (be instanceof GasPipeBlockEntity) {
                    frontier.add(neighbor);
                }
            }
        }

        List<GasTankBlockEntity> result = new ArrayList<>();
        for (BlockPos p : tankControllers) {
            BlockEntity be = level.getBlockEntity(p);
            if (be instanceof GasTankBlockEntity gte) {
                result.add(gte);
            }
        }
        return result;
    }
}
