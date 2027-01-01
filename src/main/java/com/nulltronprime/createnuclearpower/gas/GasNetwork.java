package com.nulltronprime.createnuclearpower.gas;

import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.CentrifugeManifoldBlockEntity;
import com.nulltronprime.createnuclearpower.block.CreativeGasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPipeBlock;
import com.nulltronprime.createnuclearpower.block.GasPipeBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPumpBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class GasNetwork {

    public static final int INTERVAL = 5;
    public static final float PASSIVE_FLOW_DM3_PER_KPA = 1.0f;
    public static final float MAX_FLOW_DM3_PER_INTERVAL = 10.0f;
    public static final float PUMP_DM3_PER_RPM_PER_INTERVAL = 0.1f;
    public static final float PUMP_HEAD_KPA_PER_RPM = 0.1f;
    private static final float EPSILON = 1.0e-5f;
    private static final int RELEASE_PASSES = 4;
    private static final Map<Level, Map<BlockPos, Network>> CACHE = new WeakHashMap<>();

    private GasNetwork() {
    }

    public static void tickPipe(Level level, BlockPos start) {
        if (level == null || level.isClientSide)
            return;
        Network network = networkAt(level, start);
        if (network == null || !start.equals(network.leader))
            return;
        List<Endpoint> endpoints = network.endpoints(level);
        if (network.pressureCheckDue(level.getGameTime())
                && ruptureOverpressuredPipe(level, network, endpoints))
            return;
        equalize(endpoints);
    }

    private static boolean ruptureOverpressuredPipe(Level level, Network network, List<Endpoint> endpoints) {
        float pressure = 0.0f;
        long gasAmount = 0L;
        for (Endpoint endpoint : endpoints) {
            if (endpoint.kind == Kind.CREATIVE_TANK)
                continue;
            pressure = Math.max(pressure, endpoint.pressure());
            gasAmount += endpoint.gasAmount();
        }
        float rating = GasPipeBlockEntity.RATED_PRESSURE_KPA;
        if (pressure <= rating || network.pipes.isEmpty())
            return false;
        float chance = GasPressureHandler.ruptureChance(pressure, rating);
        if (chance < 1.0f && level.random.nextFloat() >= chance)
            return false;
        List<BlockPos> pipes = new ArrayList<>(network.pipes);
        BlockPos burst = pipes.get(level.random.nextInt(pipes.size()));
        int amount = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, gasAmount));
        level.explode(null, burst.getX() + 0.5, burst.getY() + 0.5, burst.getZ() + 0.5,
                GasPressureHandler.getRupturePower(amount), Level.ExplosionInteraction.BLOCK);
        if (level.getBlockState(burst).getBlock() instanceof GasPipeBlock)
            level.removeBlock(burst, false);
        return true;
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
        List<FluidStack> gases = new ArrayList<>(source.gases());
        gases.sort(Comparator.<FluidStack>comparingDouble(GasThermal::effectiveAmountMb).reversed());

        float sourcePressure = source.pressure();
        float targetPressure = target.pressure();
        int budget = maxMb;
        int total = 0;
        for (FluidStack gas : gases) {
            if (budget <= 0 || sourcePressure <= targetPressure + EPSILON)
                break;
            int accepted = transferGas(source, target, gas, budget);
            if (accepted <= 0)
                continue;
            budget -= accepted;
            total += accepted;
            sourcePressure = source.pressure();
            targetPressure = target.pressure();
        }
        return total;
    }

    private static int transferGas(Endpoint source, Endpoint target, FluidStack gas, int maxMb) {
        if (!target.canReceive(gas))
            return 0;
        float sourceVolume = Math.max(1.0e-6f, source.volume());
        float targetVolume = Math.max(1.0e-6f, target.volume());
        double sourceEffective = GasThermal.effectiveAmountMb(gas);
        double targetEffective = effectiveAmountOf(target, gas);
        if (sourceEffective / sourceVolume <= targetEffective / targetVolume + 1.0e-9)
            return 0;
        double equilibrium = (sourceEffective * targetVolume - targetEffective * sourceVolume)
                / ((double) sourceVolume + targetVolume) / GasThermal.expansion(gas) + 1.0e-6;
        int amount = (int) Math.min(Math.min(equilibrium, maxMb), gas.getAmount());
        if (amount <= 0)
            return 0;
        FluidStack request = gas.copy();
        request.setAmount(amount);
        int accepted = target.receive(request, amount);
        if (accepted <= 0)
            return 0;
        FluidStack drained = source.drain(request, accepted);
        if (drained.getAmount() < accepted)
            target.drain(request, accepted - drained.getAmount());
        return accepted;
    }

    public static int relieve(Level level, BlockPos valve, Direction outlet, double openingPressure) {
        BlockPos inlet = valve.relative(outlet.getOpposite());
        if (isPipe(level, inlet) && !isPipeOpen(level, inlet, outlet))
            return 0;
        List<Endpoint> sources = endpointsAt(level, inlet, outlet);
        if (sources.stream().noneMatch(source -> isAbove(source, openingPressure)))
            return 0;
        BlockPos drain = valve.relative(outlet);
        boolean piped = isPipeOpen(level, drain, outlet.getOpposite());
        List<Endpoint> targets = new ArrayList<>(piped ? endpointsAt(level, drain, outlet.getOpposite()) : List.of());
        targets.removeIf(target -> sources.stream().anyMatch(source -> source.key().equals(target.key())));
        targets.sort(Comparator.comparingDouble(Endpoint::pressure));
        int lost = 0;
        for (Endpoint source : sources) {
            if (!isAbove(source, openingPressure))
                continue;
            if (!piped)
                lost += release(source, openingPressure);
            for (Endpoint target : targets) {
                for (int pass = 0; pass < RELEASE_PASSES; pass++) {
                    if (release(source, target, openingPressure) == 0)
                        break;
                }
            }
        }
        return lost;
    }

    private static boolean isAbove(Endpoint source, double pressure) {
        return source.kind != Kind.CREATIVE_TANK && source.pressure() > pressure;
    }

    private static boolean isPipe(Level level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).getBlock() instanceof GasPipeBlock;
    }

    private static boolean isPipeOpen(Level level, BlockPos pos, Direction side) {
        return isPipe(level, pos) && FluidPipeBlock.isOpenAt(level.getBlockState(pos), side);
    }

    private static double excessMb(Endpoint source, double pressure) {
        return Math.max(0.0, (source.pressure() - pressure) * source.volume() * 1000.0);
    }

    private static int release(Endpoint source, Endpoint target, double pressure) {
        int moved = 0;
        for (FluidStack gas : source.gases()) {
            double excess = excessMb(source, pressure);
            if (excess <= 0.0 || source.pressure() <= target.pressure() + EPSILON)
                break;
            moved += transferGas(source, target, gas, ceil(excess / GasThermal.expansion(gas)));
        }
        return moved;
    }

    private static int release(Endpoint source, double pressure) {
        int lost = 0;
        for (int pass = 0; pass < RELEASE_PASSES && source.pressure() > pressure; pass++) {
            List<FluidStack> gases = source.gases();
            double held = 0.0;
            for (FluidStack gas : gases)
                held += GasThermal.effectiveAmountMb(gas);
            double share = Math.min(1.0, excessMb(source, pressure) / held);
            for (FluidStack gas : gases)
                lost += source.drain(gas, Math.min(gas.getAmount(), ceil(gas.getAmount() * share))).getAmount();
        }
        return lost;
    }

    private static int ceil(double mb) {
        return (int) Math.min(Integer.MAX_VALUE, Math.ceil(mb));
    }

    private static int pumpTransfer(Endpoint source, Endpoint target, int maxMb, float head) {
        if (maxMb <= 0)
            return 0;
        List<FluidStack> gases = new ArrayList<>(source.gases());
        gases.sort(Comparator.<FluidStack>comparingDouble(GasThermal::effectiveAmountMb).reversed());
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

    public static void invalidate(Level level, BlockPos pos) {
        if (level == null || level.isClientSide)
            return;
        Map<BlockPos, Network> networks = CACHE.get(level);
        if (networks == null)
            return;
        forget(networks, networks.get(pos));
        for (Direction direction : Direction.values())
            forget(networks, networks.get(pos.relative(direction)));
    }

    private static void forget(Map<BlockPos, Network> networks, Network network) {
        if (network == null)
            return;
        for (BlockPos pipe : network.pipes)
            networks.remove(pipe, network);
    }

    private static Network networkAt(Level level, BlockPos start) {
        Map<BlockPos, Network> networks = CACHE.computeIfAbsent(level, key -> new HashMap<>());
        Network cached = networks.get(start);
        if (cached != null) {
            if (cached.chunksUnchanged(level))
                return cached;
            forget(networks, cached);
        }
        Network scanned = scan(level, start.immutable());
        if (scanned != null) {
            for (BlockPos pipe : scanned.pipes)
                networks.put(pipe, scanned);
        }
        return scanned;
    }

    private static Network scan(Level level, BlockPos start) {
        if (!level.isLoaded(start) || !(level.getBlockState(start).getBlock() instanceof GasPipeBlock))
            return null;
        Set<BlockPos> pipes = new HashSet<>();
        List<Port> ports = new ArrayList<>();
        Map<ChunkPos, Boolean> chunks = new HashMap<>();
        Deque<BlockPos> frontier = new ArrayDeque<>();
        pipes.add(start);
        frontier.add(start);
        chunks.put(new ChunkPos(start), true);
        BlockPos leader = start;

        while (!frontier.isEmpty()) {
            BlockPos pos = frontier.poll();
            BlockState state = level.getBlockState(pos);
            if (pos.asLong() < leader.asLong())
                leader = pos;
            for (Direction direction : Direction.values()) {
                if (!FluidPipeBlock.isOpenAt(state, direction))
                    continue;
                BlockPos neighbour = pos.relative(direction);
                boolean loaded = level.isLoaded(neighbour);
                chunks.put(new ChunkPos(neighbour), loaded);
                if (!loaded)
                    continue;
                BlockState neighbourState = level.getBlockState(neighbour);
                if (!(neighbourState.getBlock() instanceof GasPipeBlock))
                    ports.add(new Port(neighbour, direction.getOpposite()));
                else if (FluidPipeBlock.isOpenAt(neighbourState, direction.getOpposite()) && pipes.add(neighbour))
                    frontier.add(neighbour);
            }
        }
        return new Network(leader, pipes, ports, chunks, level.getGameTime());
    }

    private static List<Endpoint> endpointsAt(Level level, BlockPos neighbour, Direction faceTowardSource) {
        if (!level.isLoaded(neighbour))
            return List.of();
        BlockState state = level.getBlockState(neighbour);
        if (state.getBlock() instanceof GasPipeBlock) {
            Network network = networkAt(level, neighbour);
            return network == null ? List.of() : network.endpoints(level);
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

    private record Port(BlockPos pos, Direction face) {
    }

    private static final class Network {

        private final BlockPos leader;
        private final Set<BlockPos> pipes;
        private final List<Port> ports;
        private final Map<ChunkPos, Boolean> chunks;
        private long checkedAt;
        private long pressureCheckedAt = Long.MIN_VALUE;

        private Network(BlockPos leader, Set<BlockPos> pipes, List<Port> ports, Map<ChunkPos, Boolean> chunks,
                        long checkedAt) {
            this.leader = leader;
            this.pipes = pipes;
            this.ports = ports;
            this.chunks = chunks;
            this.checkedAt = checkedAt;
        }

        private boolean chunksUnchanged(Level level) {
            long now = level.getGameTime();
            if (checkedAt == now)
                return true;
            for (Map.Entry<ChunkPos, Boolean> chunk : chunks.entrySet()) {
                if (level.hasChunk(chunk.getKey().x, chunk.getKey().z) != chunk.getValue())
                    return false;
            }
            checkedAt = now;
            return true;
        }

        private boolean pressureCheckDue(long gameTime) {
            if (pressureCheckedAt != Long.MIN_VALUE && gameTime - pressureCheckedAt < 20L)
                return false;
            pressureCheckedAt = gameTime;
            return true;
        }

        private List<Endpoint> endpoints(Level level) {
            Map<BlockPos, Endpoint> endpoints = new LinkedHashMap<>();
            for (Port port : ports) {
                Endpoint endpoint = endpointAt(level.getBlockEntity(port.pos()), port.face());
                if (endpoint != null)
                    endpoints.putIfAbsent(endpoint.key(), endpoint);
            }
            return new ArrayList<>(endpoints.values());
        }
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

        private int gasAmount() {
            return switch (kind) {
                case GAS_TANK, CREATIVE_TANK -> ((GasTankBlockEntity) blockEntity).getGasHandler().getGasAmountMb();
                case CHAMBER -> ((ReactionChamberBlockEntity) blockEntity).getTotalGasMb();
                case CENTRIFUGE -> ((CentrifugeCylinderBlockEntity) blockEntity).getGas().getAmount();
            };
        }

        private float volume() {
            return switch (kind) {
                case GAS_TANK, CREATIVE_TANK -> Math.max(1, ((GasTankBlockEntity) blockEntity).getTotalTankSize())
                        * (float) GasPressure.VOLUME_PER_BLOCK_DM3;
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
