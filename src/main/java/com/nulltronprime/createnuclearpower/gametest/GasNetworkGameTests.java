package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPipeBlock;
import com.nulltronprime.createnuclearpower.block.GasPipeBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPumpBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.gas.GasNetwork;
import com.nulltronprime.createnuclearpower.gas.GasPressureHandler;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Set;

@GameTestHolder(CreateNuclearPower.MOD_ID)
@PrefixGameTestTemplate(false)
public class GasNetworkGameTests {

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPipeEqualizesTanksByPressure(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        placeWestEastPipe(helper, 2, 1, 1);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity high = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity low = helper.getBlockEntity(new BlockPos(3, 1, 1));
        fillGas(high, ModFluids.NITROGEN_GAS.get(), 250000);
        assertNear(5.0f, high.getGasHandler().getPressure(), 1.0e-4f, "high tank initial pressure");
        assertNear(0.0f, low.getGasHandler().getPressure(), 1.0e-4f, "low tank initial pressure");

        BlockPos pipe = helper.absolutePos(new BlockPos(2, 1, 1));
        GasNetwork.tickPipe(helper.getLevel(), pipe);
        assertEquals(240200, high.getGasHandler().getGasAmountMb(), "high tank amount after one interval");
        assertEquals(9800, low.getGasHandler().getGasAmountMb(), "low tank amount after one interval");
        settle(helper, pipe);
        assertNear(2.5f, high.getGasHandler().getPressure(), 2.0e-3f, "high tank equalized pressure");
        assertNear(2.5f, low.getGasHandler().getPressure(), 2.0e-3f, "low tank equalized pressure");
        assertEquals(125000, high.getGasHandler().getGasAmountMb(), "high tank amount after equalization");
        assertEquals(125000, low.getGasHandler().getGasAmountMb(), "low tank amount after equalization");

        GasNetwork.tickPipe(helper.getLevel(), pipe);
        assertEquals(125000, high.getGasHandler().getGasAmountMb(), "high tank unchanged at equal pressure");
        assertEquals(125000, low.getGasHandler().getGasAmountMb(), "low tank unchanged at equal pressure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPipeTransfersFromChamberToTank(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        placeWestEastPipe(helper, 2, 1, 1);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity tank = helper.getBlockEntity(new BlockPos(3, 1, 1));
        int chamberFill = chamber.getGasHandler().fill(
                new FluidStack(ModFluids.NITROGEN_GAS.get(), 20000), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(20000, chamberFill, "chamber gas fill");
        assertNear(0.4f, chamber.getPressure(), 1.0e-5f, "chamber initial pressure");

        settle(helper, helper.absolutePos(new BlockPos(2, 1, 1)));
        assertEquals(10000, chamber.getTotalFluidMb(), "chamber gas after transfer");
        assertEquals(10000, tank.getGasHandler().getGasAmountMb(), "tank gas after transfer");
        assertNear(chamber.getPressure(), tank.getGasHandler().getPressure(), 1.0e-3f,
                "chamber and tank pressures should equalize");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPipeEqualizationIsDirectional(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        placeWestEastPipe(helper, 2, 1, 1);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity low = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity high = helper.getBlockEntity(new BlockPos(3, 1, 1));
        fillGas(low, ModFluids.NITROGEN_GAS.get(), 100000);
        fillGas(high, ModFluids.NITROGEN_GAS.get(), 200000);

        settle(helper, helper.absolutePos(new BlockPos(2, 1, 1)));
        assertEquals(150000, low.getGasHandler().getGasAmountMb(), "low tank after receiving gas");
        assertEquals(150000, high.getGasHandler().getGasAmountMb(), "high tank after losing gas");
        assertNear(3.0f, low.getGasHandler().getPressure(), 2.0e-3f, "low tank final pressure");
        assertNear(3.0f, high.getGasHandler().getPressure(), 2.0e-3f, "high tank final pressure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPumpIsLimitedByHeadAndPressure(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        BlockState pumpState = ModBlocks.GAS_PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, 1, 1)), pumpState);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity source = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity target = helper.getBlockEntity(new BlockPos(3, 1, 1));
        GasPumpBlockEntity pump = helper.getBlockEntity(new BlockPos(2, 1, 1));
        fillGas(source, ModFluids.NITROGEN_GAS.get(), 5000);
        pump.setSpeed(32f);

        GasNetwork.tickPump(helper.getLevel(), pump);
        assertEquals(1800, source.getGasHandler().getGasAmountMb(), "pump suction after one interval");
        assertEquals(3200, target.getGasHandler().getGasAmountMb(), "pump discharge after one interval");

        GasNetwork.tickPump(helper.getLevel(), pump);
        assertEquals(0, source.getGasHandler().getGasAmountMb(), "pump drains the suction side");
        assertEquals(5000, target.getGasHandler().getGasAmountMb(), "pump discharge after two intervals");

        GasNetwork.tickPump(helper.getLevel(), pump);
        assertEquals(5000, target.getGasHandler().getGasAmountMb(), "pump stops above its pressure head");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPumpMovesGasThroughPipes(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        placeWestEastPipe(helper, 2, 1, 1);
        BlockState pumpState = ModBlocks.GAS_PUMP.get().defaultBlockState().setValue(PumpBlock.FACING, Direction.EAST);
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(3, 1, 1)), pumpState);
        placeWestEastPipe(helper, 4, 1, 1);
        helper.setBlock(5, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity source = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity target = helper.getBlockEntity(new BlockPos(5, 1, 1));
        GasPumpBlockEntity pump = helper.getBlockEntity(new BlockPos(3, 1, 1));
        fillGas(source, ModFluids.NITROGEN_GAS.get(), 5000);
        pump.setSpeed(32f);

        GasNetwork.tickPump(helper.getLevel(), pump);
        assertEquals(1800, source.getGasHandler().getGasAmountMb(), "pump suction through the back pipe");
        assertEquals(3200, target.getGasHandler().getGasAmountMb(), "pump discharge through the front pipe");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPressureUsesMillibucketPrecision(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity tank = helper.getBlockEntity(new BlockPos(1, 1, 1));
        fillGas(tank, ModFluids.NITROGEN_GAS.get(), 5500);
        assertEquals(5500, tank.getGasHandler().getGasAmountMb(), "gas tank amount");
        assertNear(0.11f, tank.getGasHandler().getPressure(), 1.0e-6f, "sub-dm3 tank pressure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasTanksAreRatedForSixKpa(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity tank = helper.getBlockEntity(new BlockPos(1, 1, 1));
        assertNear(6.0f, GasTankBlockEntity.GAS_TANK_MAX_PRESSURE, 1.0e-6f, "gas tank rating");
        assertNear(6.0f, tank.getGasHandler().getMaxPressure(), 1.0e-6f, "gas tank handler rating");
        assertNear(6.0f, ReactionChamberBlockEntity.MAX_PRESSURE, 1.0e-6f, "reaction chamber rating");
        assertNear(6.0f, CentrifugeCylinderBlockEntity.MAX_PRESSURE, 1.0e-6f, "centrifuge rating");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void tankAndChamberBlocksHaveTheSameVolume(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        helper.setBlock(3, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        GasTankBlockEntity tank = helper.getBlockEntity(new BlockPos(1, 1, 1));
        ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(3, 1, 1));
        fillGas(tank, ModFluids.NITROGEN_GAS.get(), 100000);
        chamber.getGasHandler().fill(new FluidStack(ModFluids.NITROGEN_GAS.get(), 100000),
                IFluidHandler.FluidAction.EXECUTE);
        assertNear(2.0f, tank.getGasHandler().getPressure(), 1.0e-5f, "tank pressure");
        assertNear(chamber.getPressure(), tank.getGasHandler().getPressure(), 1.0e-5f, "same gas, same pressure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void oldTankSaveKeepsItsGas(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity tank = helper.getBlockEntity(new BlockPos(1, 1, 1));
        fillGas(tank, ModFluids.NITROGEN_GAS.get(), 5000);
        CompoundTag saved = tank.saveWithoutMetadata(helper.getLevel().registryAccess());
        saved.getCompound("GasHandler").putFloat("Pressure", 5.0f);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity loaded = helper.getBlockEntity(new BlockPos(3, 1, 1));
        saved.remove("LastKnownPos");
        loaded.loadWithComponents(saved, helper.getLevel().registryAccess());
        assertEquals(5000, loaded.getGasHandler().getGasAmountMb(), "gas kept from an old save");
        assertEquals(5000, loaded.getTankInventory().getFluidAmount(), "fluid kept from an old save");
        assertNear(0.1f, loaded.getGasHandler().getPressure(), 1.0e-6f, "pressure of an old save");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void rupturePowerIsCapped(GameTestHelper helper) {
        assertNear(1.3f, GasPressureHandler.getRupturePower(300000), 1.0e-5f, "one full block");
        assertNear(25.0f, GasPressureHandler.getRupturePower(1215000000), 1.0e-5f, "largest full tank");
        assertNear(25.0f, GasPressureHandler.getRupturePower(Integer.MAX_VALUE), 1.0e-5f, "largest amount");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPipesAreRatedForEightKpaAndBurstAboveIt(GameTestHelper helper) {
        assertNear(8.0f, GasPipeBlockEntity.RATED_PRESSURE_KPA, 1.0e-6f, "gas pipe rating");
        assertNear(0.0f, GasPressureHandler.ruptureChance(8.0f, 8.0f), 0.0f, "at the rating");
        assertNear(0.05f, GasPressureHandler.ruptureChance(16.0f, 8.0f), 1.0e-9f, "double the rating");
        if (GasPressureHandler.ruptureChance(200.0f, 8.0f) < 1.0f)
            throw new GameTestAssertException("High overpressure should make rupture certain");

        helper.setBlock(1, 1, 1, ModBlocks.CENTRIFUGE_CYLINDER.get());
        CentrifugeCylinderBlockEntity centrifuge = helper.getBlockEntity(new BlockPos(1, 1, 1));
        CompoundTag saved = centrifuge.saveWithoutMetadata(helper.getLevel().registryAccess());
        saved.put("Gas", new FluidStack(ModFluids.HYDROGEN_GAS.get(), 200000)
                .save(helper.getLevel().registryAccess()));
        centrifuge.loadWithComponents(saved, helper.getLevel().registryAccess());
        assertNear(200.0f, centrifuge.getPressure(), 1.0e-3f, "centrifuge overpressure");
        placeWestEastPipe(helper, 2, 1, 1);
        BlockPos pipe = helper.absolutePos(new BlockPos(2, 1, 1));
        GasNetwork.tickPipe(helper.getLevel(), pipe);
        if (helper.getLevel().getBlockState(pipe).getBlock() instanceof GasPipeBlock)
            throw new GameTestAssertException("A gas pipe survived certain rupture above 8 kPa");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void creativeGasSourceDoesNotInstantlyBurstPipes(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.CREATIVE_GAS_TANK.get());
        placeWestEastPipe(helper, 2, 1, 1);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity source = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity target = helper.getBlockEntity(new BlockPos(3, 1, 1));
        fillGas(source, ModFluids.NITROGEN_GAS.get(), 1000);
        BlockPos pipe = helper.absolutePos(new BlockPos(2, 1, 1));
        GasNetwork.tickPipe(helper.getLevel(), pipe);
        if (!(helper.getLevel().getBlockState(pipe).getBlock() instanceof GasPipeBlock))
            throw new GameTestAssertException("A creative gas source burst its pipe");
        if (target.getGasHandler().getGasAmountMb() <= 0)
            throw new GameTestAssertException("The creative gas source did not feed the pipe");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void pipesShareOneCachedNetwork(GameTestHelper helper) {
        for (int x = 1; x <= 4; x++)
            placeWestEastPipe(helper, x, 1, 1);
        Object first = network(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)));
        if (first == null)
            throw new AssertionError("Expected a network");
        for (int x = 1; x <= 4; x++) {
            if (network(helper.getLevel(), helper.absolutePos(new BlockPos(x, 1, 1))) != first)
                throw new AssertionError("Pipe " + x + " scanned the network again");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void networkFollowsPipeChanges(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        for (int x = 2; x <= 4; x++)
            placeWestEastPipe(helper, x, 1, 1);
        helper.setBlock(5, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity source = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity target = helper.getBlockEntity(new BlockPos(5, 1, 1));
        fillGas(source, ModFluids.NITROGEN_GAS.get(), 250000);
        assertFlow(helper, target, true, "complete pipe");

        helper.setBlock(3, 1, 1, Blocks.AIR);
        assertFlow(helper, target, false, "broken pipe");
        placeWestEastPipe(helper, 3, 1, 1);
        placeWestEastPipe(helper, 2, 1, 1);
        placeWestEastPipe(helper, 4, 1, 1);
        assertFlow(helper, target, true, "repaired pipe");

        BlockPos middle = helper.absolutePos(new BlockPos(3, 1, 1));
        BlockState open = helper.getLevel().getBlockState(middle);
        helper.getLevel().setBlock(middle, open.setValue(PipeBlock.EAST, false),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        assertFlow(helper, target, false, "closed connection");
        helper.getLevel().setBlock(middle, open, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        assertFlow(helper, target, true, "reopened connection");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void networkFollowsVesselChanges(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        placeWestEastPipe(helper, 2, 1, 1);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity source = helper.getBlockEntity(new BlockPos(1, 1, 1));
        fillGas(source, ModFluids.NITROGEN_GAS.get(), 250000);
        assertFlow(helper, helper.getBlockEntity(new BlockPos(3, 1, 1)), true, "first tank");

        BlockPos position = helper.absolutePos(new BlockPos(3, 1, 1));
        int silent = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        helper.getLevel().setBlock(position, Blocks.AIR.defaultBlockState(), silent);
        int before = source.getGasHandler().getGasAmountMb();
        tickPipes(helper);
        assertEquals(before, source.getGasHandler().getGasAmountMb(), "gas with the vessel gone");
        helper.getLevel().setBlock(position, ModBlocks.REACTION_CHAMBER.get().defaultBlockState(), silent);
        tickPipes(helper);
        ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(3, 1, 1));
        if (chamber.getTotalFluidMb() <= 0)
            throw new AssertionError("The new vessel received no gas");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void networkFollowsChunkLoading(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos near = new ChunkPos(helper.absolutePos(BlockPos.ZERO).getX() / 16 + 200,
                helper.absolutePos(BlockPos.ZERO).getZ() / 16 + 200);
        ChunkPos far = new ChunkPos(near.x + 3, near.z);
        level.setChunkForced(near.x, near.z, true);
        level.setChunkForced(far.x, far.z, true);
        level.getChunk(near.x, near.z);
        level.getChunk(far.x, far.z);
        BlockPos nearPipe = new BlockPos(near.getMaxBlockX(), 100, near.getMinBlockZ() + 8);
        BlockState pipe = ModBlocks.GAS_PIPE.get().defaultBlockState();
        for (Direction direction : Direction.values())
            pipe = pipe.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction),
                    direction.getAxis() == Direction.Axis.X);
        BlockState straight = pipe;
        for (int x = 0; x < 34; x++)
            level.setBlock(nearPipe.east(x), straight, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> assertEquals(34, pipeCount(level, nearPipe), "pipes with both chunks loaded"))
                .thenExecute(() -> level.setChunkForced(far.x, far.z, false))
                .thenWaitUntil(() -> {
                    if (level.hasChunk(far.x, far.z))
                        throw new GameTestAssertException("Waiting for the chunk to unload");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    assertEquals(33, pipeCount(level, nearPipe), "pipes with one chunk unloaded");
                    if (level.hasChunk(far.x, far.z))
                        throw new GameTestAssertException("The network loaded a chunk");
                })
                .thenExecute(() -> level.setChunkForced(far.x, far.z, true))
                .thenWaitUntil(() -> {
                    if (!level.hasChunk(far.x, far.z))
                        throw new GameTestAssertException("Waiting for the chunk to load");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    assertEquals(34, pipeCount(level, nearPipe), "pipes after loading the chunk again");
                    level.setChunkForced(near.x, near.z, false);
                    level.setChunkForced(far.x, far.z, false);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void centrifugeGasCapacityUsesPressureAndTemperature(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.CENTRIFUGE_CYLINDER.get());
        CentrifugeCylinderBlockEntity cylinder = helper.getBlockEntity(new BlockPos(1, 1, 1));
        int accepted = cylinder.getGasHandler().fill(
                GasThermal.withTemperature(new FluidStack(ModFluids.NITROGEN_GAS.get(), 6000), 596.3),
                IFluidHandler.FluidAction.EXECUTE);
        assertEquals(3000, accepted, "centrifuge gas accepted at 596.3 K and 6 kPa");
        assertEquals(3000, cylinder.getGas().getAmount(), "centrifuge gas amount");
        assertNear(6.0, cylinder.getPressure(), 1.0e-3, "centrifuge pressure after fill");
        assertEquals(0, cylinder.getGasHandler().fill(
                new FluidStack(ModFluids.NITROGEN_GAS.get(), 1000), IFluidHandler.FluidAction.EXECUTE),
                "centrifuge fill above its pressure cap");
        assertNear(596.3, GasThermal.getTemperatureK(cylinder.getGas()), 1.0e-3,
                "centrifuge gas temperature");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void allModGasesAreClassifiedAsGases(GameTestHelper helper) {
        List<Fluid> gases = List.of(
                ModFluids.FLUORINE_GAS.get(),
                ModFluids.HYDROGEN_GAS.get(),
                ModFluids.NITROGEN_GAS.get(),
                ModFluids.NITROGEN_DIOXIDE_GAS.get(),
                ModFluids.URANIUM_HEXAFLUORIDE_GAS.get(),
                ModFluids.HELIUM_GAS.get(),
                ModFluids.AMMONIA_GAS.get(),
                ModFluids.NITROGEN_MONOXIDE_GAS.get(),
                ModFluids.OXYGEN_GAS.get(),
                ModFluids.HYDROGEN_FLUORIDE_GAS.get(),
                ModFluids.SULFUR_DIOXIDE_GAS.get(),
                ModFluids.SULFUR_TRIOXIDE_GAS.get());
        for (Fluid gas : gases) {
            FluidStack stack = new FluidStack(gas, 1000);
            if (!gas.builtInRegistryHolder().is(ModFluidTags.GASES))
                throw new AssertionError("Gas is missing from the gases tag: " + gas);
            if (!ModFluidTags.isGas(stack))
                throw new AssertionError("Gas was not classified as a gas: " + gas);
        }
        Fluid distilledWater = ModFluids.DISTILLED_WATER.get();
        if (ModFluidTags.isGas(new FluidStack(distilledWater, 1000)))
            throw new AssertionError("Distilled water was classified as a gas");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void reactionChamberDistinguishesGasesFromLiquids(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(1, 1, 1));
        chamber.getGasHandler().fill(new FluidStack(ModFluids.OXYGEN_GAS.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        chamber.getGasHandler().fill(new FluidStack(ModFluids.DISTILLED_WATER.get(), 1000),
                IFluidHandler.FluidAction.EXECUTE);
        assertEquals(1000, chamber.getTotalGasMb(), "chamber gas total");
        assertEquals(1000, chamber.getTotalLiquidMb(), "chamber liquid total");
        assertEquals(49000, chamber.getGasHeadspaceMb(), "chamber gas headspace");
        assertNear(1000.0 / 49000.0, chamber.getPressure(), 1.0e-9, "chamber mixed-phase pressure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasPipeEqualizesHotAndColdGasByPressure(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        placeWestEastPipe(helper, 2, 1, 1);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity hot = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity cold = helper.getBlockEntity(new BlockPos(3, 1, 1));
        fillGasAt(hot, ModFluids.NITROGEN_GAS.get(), 50000, 596.3);
        fillGas(cold, ModFluids.NITROGEN_GAS.get(), 50000);
        assertNear(2.0, hot.getGasHandler().getPressure(), 1.0e-4, "hot tank initial pressure");
        assertNear(1.0, cold.getGasHandler().getPressure(), 1.0e-4, "cold tank initial pressure");
        settle(helper, helper.absolutePos(new BlockPos(2, 1, 1)));
        assertNear(37500, hot.getGasHandler().getGasAmountMb(), 30, "hot tank amount");
        assertNear(62500, cold.getGasHandler().getGasAmountMb(), 30, "cold tank amount");
        assertNear(1.5, hot.getGasHandler().getPressure(), 2.0e-3, "hot tank pressure");
        assertNear(1.5, cold.getGasHandler().getPressure(), 2.0e-3, "cold tank pressure");
        assertNear(596.3, GasThermal.getTemperatureK(hot.getTankInventory().getFluid()), 1.0e-3, "hot gas");
        assertNear(357.78, GasThermal.getTemperatureK(cold.getTankInventory().getFluid()), 0.1, "mixed gas");
        helper.succeed();
    }

    private static void settle(GameTestHelper helper, BlockPos pipe) {
        for (int i = 0; i < 400; i++)
            GasNetwork.tickPipe(helper.getLevel(), pipe);
    }

    private static void tickPipes(GameTestHelper helper) {
        for (int x = 2; x <= 4; x++)
            GasNetwork.tickPipe(helper.getLevel(), helper.absolutePos(new BlockPos(x, 1, 1)));
    }

    private static void assertFlow(GameTestHelper helper, GasTankBlockEntity target, boolean expected, String what) {
        int before = target.getGasHandler().getGasAmountMb();
        tickPipes(helper);
        if (target.getGasHandler().getGasAmountMb() > before != expected)
            throw new AssertionError(what + ": expected flow " + expected);
    }

    private static Object network(Level level, BlockPos pos) {
        try {
            Method method = GasNetwork.class.getDeclaredMethod("networkAt", Level.class, BlockPos.class);
            method.setAccessible(true);
            return method.invoke(null, level, pos);
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static int pipeCount(Level level, BlockPos pos) {
        Object network = network(level, pos);
        try {
            Field pipes = network.getClass().getDeclaredField("pipes");
            pipes.setAccessible(true);
            return ((Set<?>) pipes.get(network)).size();
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void placeWestEastPipe(GameTestHelper helper, int x, int y, int z) {
        BlockState pipe = ModBlocks.GAS_PIPE.get().defaultBlockState()
                .setValue(PipeBlock.WEST, true)
                .setValue(PipeBlock.EAST, true);
        if (!(pipe.getBlock() instanceof GasPipeBlock))
            throw new AssertionError("Expected a gas pipe block");
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, y, z)), pipe);
    }

    private static void fillGas(GasTankBlockEntity tank, Fluid fluid, int amount) {
        int remaining = amount;
        for (int attempt = 0; attempt < 8 && remaining > 0; attempt++) {
            int filled = tank.getTankInventory().fill(new FluidStack(fluid, remaining),
                    IFluidHandler.FluidAction.EXECUTE);
            remaining -= filled;
            if (filled <= 0)
                break;
        }
        if (remaining != 0)
            throw new AssertionError("Could not add " + amount + " mB of gas; " + remaining + " mB left");
    }

    private static void fillGasAt(GasTankBlockEntity tank, Fluid fluid, int amount, double temperatureK) {
        int remaining = amount;
        for (int attempt = 0; attempt < 8 && remaining > 0; attempt++) {
            FluidStack request = GasThermal.withTemperature(new FluidStack(fluid, remaining), temperatureK);
            int filled = tank.getTankInventory().fill(request, IFluidHandler.FluidAction.EXECUTE);
            remaining -= filled;
            if (filled <= 0)
                break;
        }
        if (remaining != 0)
            throw new AssertionError("Could not add " + amount + " mB of gas at temperature; "
                    + remaining + " mB left");
    }

    private static void assertEquals(long expected, long actual, String what) {
        if (expected != actual)
            throw new GameTestAssertException(what + ": expected " + expected + " but got " + actual);
    }

    private static void assertNear(double expected, double actual, double tolerance, String what) {
        if (Math.abs(expected - actual) > tolerance)
            throw new GameTestAssertException(what + ": expected " + expected + " but got " + actual);
    }
}
