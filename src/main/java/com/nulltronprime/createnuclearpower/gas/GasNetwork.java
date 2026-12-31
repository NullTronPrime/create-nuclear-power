package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.CentrifugeManifoldBlockEntity;
import com.nulltronprime.createnuclearpower.block.CreativeGasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPipeBlock;
import com.nulltronprime.createnuclearpower.block.GasPumpBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class GasNetwork {

    public static final int INTERVAL = 5;
    public static final float PASSIVE_FLOW_DM3_PER_KPA = 1.0f;
    public static final float MAX_FLOW_DM3_PER_INTERVAL = 10.0f;
    public static final float PUMP_DM3_PER_RPM_PER_INTERVAL = 0.1f;
    public static final float PUMP_HEAD_KPA_PER_RPM = 0.1f;
    private static final float EPSILON = 1.0e-5f;

    private GasNetwork() {
    }

    public static void tickPipe(Level level, BlockPos start) {
        if (level == null || level.isClientSide)
            return;
        Network network = scan(level, start);
        if (network == null || !start.equals(network.leader()))
            return;
        equalize(network.endpoints());
    }

    public static void tickPump(Level level, GasPumpBlockEntity pump) {
        if (level == null || level.isClientSide)
            return;
        float speed = Math.abs(pump.getSpeed());
        Direction front = pump.getGasOutputSide();
        if (speed <= 0.0f || front == null)
            return;
        List<Endpoint> discharge = endpointsAt(level, pump.getBlockPos().relative(front), front.getOpposite());
        List<Endpoint> suction = endpointsAt(level, pump.getBlockPos().relative(front.getOpposite()), front);
        if (discharge.isEmpty() || suction.isEmpty())
            return;

        float head = speed * PUMP_HEAD_KPA_PER_RPM;
        int budget = toMb(Math.min(speed * PUMP_DM3_PER_RPM_PER_INTERVAL, MAX_FLOW_DM3_PER_INTERVAL));
        suction = new ArrayList<>(suction);
        discharge = new ArrayList<>(discharge);
        suction.sort(Comparator.comparingDouble(Endpoint::pressure).reversed());
        discharge.sort(Comparator.comparingDouble(Endpoint::pressure));

        for (Endpoint source : suction) {
            for (Endpoint target : discharge) {
                if (budget <= 0)
                    return;
                if (source.key().equals(target.key()))
                    continue;
                if (source.pressure() + head <= target.pressure() + EPSILON)
                    continue;
                budget -= pumpTransfer(source, target, budget, head);
            }
        }
    }

    private static void equalize(List<Endpoint> endpoints) {
        for (int pass = 0; pass < 2; pass++) {
            List<Endpoint> sorted = new ArrayList<>(endpoints);
            sorted.sort(Comparator.comparingDouble(Endpoint::pressure).reversed());
            boolean moved = false;
            for (int i = 0; i < sorted.size(); i++) {
                for (int j = i + 1; j < sorted.size(); j++) {
                    Endpoint high = sorted.get(i);
                    Endpoint low = sorted.get(j);
                    float difference = high.pressure() - low.pressure();
                    if (difference <= EPSILON)
                        continue;
                    int budget = toMb(Math.min(difference * PASSIVE_FLOW_DM3_PER_KPA,
                            MAX_FLOW_DM3_PER_INTERVAL));
                    if (budget <= 0)
                        continue;
                    if (transfer(high, low, budget) > 0)
                        moved = true;
                }
            }
            if (!moved)
                return;
        }
    }

    private static int transfer(Endpoint source, Endpoint target, int maxMb) {
        if (maxMb <= 0 || source.pressure() <= target.pressure() + EPSILON)
            return 0;
        float sourceVolume = Math.max(1.0e-6f, source.volume());
        float targetVolume = Math.max(1.0e-6f, target.volume());
        List<FluidStack> gases = new ArrayList<>(source.gases());
        gases.sort(Comparator.comparingDouble(
                (FluidStack stack) -> GasThermal.effectiveAmountMb(stack)).reversed());

        float sourcePressure = source.pressure();
        float targetPressure = target.pressure();
        int budget = maxMb;
        int total = 0;
        for (FluidStack gas : gases) {
            if (budget <= 0 || sourcePressure <= targetPressure + EPSILON)
                break;
            if (!target.canReceive(gas))
                continue;
            double sourceEffective = GasThermal.effectiveAmountMb(gas);
            double targetEffective = effectiveAmountOf(target, gas);
            double sourcePartial = sourceEffective / (double) sourceVolume;
            double targetPartial = targetEffective / (double) targetVolume;
            if (sourcePartial <= targetPartial + 1.0e-9)
                continue;
            double equilibriumEffective = (sourceEffective * (double) targetVolume
                    - targetEffective * (double) sourceVolume)
                    / (sourceVolume + targetVolume);
            if (equilibriumEffective <= 0.0)
                continue;
            double equilibriumAmount = equilibriumEffective * GasThermal.AMBIENT_TEMPERATURE_K
                    / GasThermal.getTemperatureK(gas);
            int amount = (int) Math.min(Math.min(Math.floor(equilibriumAmount), budget), gas.getAmount());
            if (amount <= 0)
                continue;
            FluidStack request = gas.copy();
            request.setAmount(amount);
            int accepted = target.receive(request, amount);
            if (accepted <= 0)
                continue;
            FluidStack drained = source.drain(request, accepted);
            if (drained.getAmount() < accepted)
                target.drain(request, accepted - drained.getAmount());
            budget -= accepted;
            total += accepted;
            sourcePressure = source.pressure();
            targetPressure = target.pressure();
        }
        return total;
    }

    private static int pumpTransfer(Endpoint source, Endpoint target, int maxMb, float head) {
        if (maxMb <= 0)
            return 0;
        List<FluidStack> gases = new ArrayList<>(source.gases());
        gases.sort(Comparator.comparingDouble(
                (FluidStack stack) -> GasThermal.effectiveAmountMb(stack)).reversed());
        int budget = maxMb;
        int total = 0;
        for (FluidStack gas : gases) {
            if (budget <= 0 || source.pressure() + head <= target.pressure() + EPSILON)
                break;
            if (!target.canReceive(gas))
                continue;
            FluidStack request = gas.copy();
            request.setAmount(Math.min(budget, gas.getAmount()));
            if (request.isEmpty())
                continue;
            int accepted = target.receive(request, request.getAmount());
            if (accepted <= 0)
                continue;
            FluidStack drained = source.drain(request, accepted);
            if (drained.getAmount() < accepted) {
                target.drain(request, accepted - drained.getAmount());
                accepted = drained.getAmount();
            }
            budget -= accepted;
            total += accepted;
        }
        return total;
    }

    private static double effectiveAmountOf(Endpoint endpoint, FluidStack gas) {
        double total = 0.0;
        for (FluidStack stack : endpoint.gases()) {
            if (GasThermal.sameGas(stack, gas))
                total += GasThermal.effectiveAmountMb(stack);
        }
        return total;
    }

    private static int toMb(double dm3) {
        if (dm3 <= 0.0)
            return 0;
        return (int) Math.min(Integer.MAX_VALUE, Math.max(1L, Math.round(dm3 * 1000.0)));
    }

    private static Network scan(Level level, BlockPos start) {
        if (!(level.getBlockState(start).getBlock() instanceof GasPipeBlock))
            return null;
        Set<BlockPos> visitedPipes = new HashSet<>();
        Set<BlockPos> visitedNeighbours = new HashSet<>();
        Map<BlockPos, Endpoint> endpoints = new LinkedHashMap<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        frontier.add(start);
        BlockPos leader = null;

        while (!frontier.isEmpty()) {
            BlockPos pos = frontier.poll();
            if (!visitedPipes.add(pos) || !level.isLoaded(pos))
                continue;
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof GasPipeBlock))
                continue;
            if (leader == null || pos.asLong() < leader.asLong())
                leader = pos;
            for (Direction direction : Direction.values()) {
                if (!FluidPipeBlock.isOpenAt(state, direction))
                    continue;
                BlockPos neighbour = pos.relative(direction);
                if (!visitedNeighbours.add(neighbour) || !level.isLoaded(neighbour))
                    continue;
                BlockState neighbourState = level.getBlockState(neighbour);
                if (neighbourState.getBlock() instanceof GasPipeBlock) {
                    frontier.add(neighbour);
                    continue;
                }
                Endpoint endpoint = endpointAt(level.getBlockEntity(neighbour), direction.getOpposite());
                if (endpoint != null)
                    endpoints.putIfAbsent(endpoint.key(), endpoint);
            }
        }
        if (leader == null)
            return null;
        return new Network(leader, new ArrayList<>(endpoints.values()));
    }

    private static List<Endpoint> endpointsAt(Level level, BlockPos neighbour, Direction faceTowardSource) {
        if (!level.isLoaded(neighbour))
            return List.of();
        BlockState state = level.getBlockState(neighbour);
        if (state.getBlock() instanceof GasPipeBlock) {
            Network network = scan(level, neighbour);
            return network == null ? List.of() : network.endpoints();
        }
        Endpoint endpoint = endpointAt(level.getBlockEntity(neighbour), faceTowardSource);
        return endpoint == null ? List.of() : List.of(endpoint);
    }

    private static Endpoint endpointAt(BlockEntity blockEntity, Direction faceTowardSource) {
        if (blockEntity instanceof GasTankBlockEntity tank) {
            GasTankBlockEntity controller = tank.getControllerBE() instanceof GasTankBlockEntity resolved
                    ? resolved : tank;
            return new Endpoint(controller,
                    controller instanceof CreativeGasTankBlockEntity ? Kind.CREATIVE_TANK : Kind.GAS_TANK);
        }
        if (blockEntity instanceof ReactionChamberBlockEntity chamber) {
            ReactionChamberBlockEntity controller = chamber.getControllerBE();
            return controller == null ? null : new Endpoint(controller, Kind.CHAMBER);
        }
        if (blockEntity instanceof CentrifugeCylinderBlockEntity cylinder) {
            CentrifugeCylinderBlockEntity controller = cylinder.getControllerBE();
            return controller == null ? null : new Endpoint(controller, Kind.CENTRIFUGE);
        }
        if (blockEntity instanceof CentrifugeManifoldBlockEntity manifold) {
            if (faceTowardSource != Direction.UP)
                return null;
            CentrifugeCylinderBlockEntity controller = manifold.getColumn();
            return controller == null ? null : new Endpoint(controller, Kind.CENTRIFUGE);
        }
        return null;
    }

    private static boolean isGas(FluidStack stack) {
        return ModFluidTags.isGas(stack);
    }

    private record Network(BlockPos leader, List<Endpoint> endpoints) {
    }

    private enum Kind {
        GAS_TANK, CREATIVE_TANK, CHAMBER, CENTRIFUGE
    }

    private static final class Endpoint {

        private final BlockEntity blockEntity;
        private final Kind kind;

        private Endpoint(BlockEntity blockEntity, Kind kind) {
            this.blockEntity = blockEntity;
            this.kind = kind;
        }

        private BlockPos key() {
            return blockEntity.getBlockPos();
        }

        private float pressure() {
            return switch (kind) {
                case GAS_TANK, CREATIVE_TANK -> ((GasTankBlockEntity) blockEntity).getGasHandler().getPressure();
                case CHAMBER -> ((ReactionChamberBlockEntity) blockEntity).getPressure();
                case CENTRIFUGE -> ((CentrifugeCylinderBlockEntity) blockEntity).getPressure();
            };
        }

        private float volume() {
            return switch (kind) {
                case GAS_TANK, CREATIVE_TANK -> Math.max(1, ((GasTankBlockEntity) blockEntity).getTotalTankSize());
                case CHAMBER -> Math.max(1L, ((ReactionChamberBlockEntity) blockEntity).getGasHeadspaceMb()) / 1000f;
                case CENTRIFUGE -> Math.max(1, ((CentrifugeCylinderBlockEntity) blockEntity).getHeight());
            };
        }

        private List<FluidStack> gases() {
            if (kind == Kind.CHAMBER)
                return ((ReactionChamberBlockEntity) blockEntity).getFluidContents().stream()
                        .filter(GasNetwork::isGas)
                        .toList();
            if (kind == Kind.CENTRIFUGE)
                return List.of(((CentrifugeCylinderBlockEntity) blockEntity).getGas());
            FluidStack stack = ((GasTankBlockEntity) blockEntity).getTankInventory().getFluidInTank(0);
            return isGas(stack) ? List.of(stack.copy()) : List.of();
        }

        private boolean canReceive(FluidStack gas) {
            if (!isGas(gas) || kind == Kind.CREATIVE_TANK)
                return false;
            if (kind == Kind.CHAMBER) {
                ReactionChamberBlockEntity chamber = (ReactionChamberBlockEntity) blockEntity;
                return chamber.getGasHeadspaceMb() > 0L && chamber.getPressure() < chamber.getMaxPressure();
            }
            FluidStack existing;
            if (kind == Kind.CENTRIFUGE)
                existing = ((CentrifugeCylinderBlockEntity) blockEntity).getGas();
            else
                existing = ((GasTankBlockEntity) blockEntity).getTankInventory().getFluidInTank(0);
            return existing.isEmpty() || GasThermal.sameGas(existing, gas);
        }

        private int receive(FluidStack gas, int amount) {
            if (amount <= 0 || !canReceive(gas))
                return 0;
            FluidStack request = gas.copy();
            request.setAmount(amount);
            return switch (kind) {
                case GAS_TANK -> ((GasTankBlockEntity) blockEntity).getTankInventory().fill(request,
                        IFluidHandler.FluidAction.EXECUTE);
                case CHAMBER -> ((ReactionChamberBlockEntity) blockEntity).getGasHandler().fill(request,
                        IFluidHandler.FluidAction.EXECUTE);
                case CENTRIFUGE -> {
                    IFluidHandler handler = ((CentrifugeCylinderBlockEntity) blockEntity).getGasHandler();
                    yield handler == null ? 0 : handler.fill(request, IFluidHandler.FluidAction.EXECUTE);
                }
                case CREATIVE_TANK -> 0;
            };
        }

        private FluidStack drain(FluidStack gas, int amount) {
            if (amount <= 0)
                return FluidStack.EMPTY;
            FluidStack request = gas.copy();
            request.setAmount(amount);
            return switch (kind) {
                case GAS_TANK, CREATIVE_TANK -> ((GasTankBlockEntity) blockEntity).getTankInventory().drain(request,
                        IFluidHandler.FluidAction.EXECUTE);
                case CHAMBER -> ((ReactionChamberBlockEntity) blockEntity).getGasHandler().drain(request,
                        IFluidHandler.FluidAction.EXECUTE);
                case CENTRIFUGE -> {
                    IFluidHandler handler = ((CentrifugeCylinderBlockEntity) blockEntity).getGasHandler();
                    yield handler == null ? FluidStack.EMPTY : handler.drain(request, IFluidHandler.FluidAction.EXECUTE);
                }
            };
        }
    }
}
