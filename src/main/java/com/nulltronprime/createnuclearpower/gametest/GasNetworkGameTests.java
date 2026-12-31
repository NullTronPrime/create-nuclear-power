package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPipeBlock;
import com.nulltronprime.createnuclearpower.block.GasPumpBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.gas.GasNetwork;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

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
        fillGas(high, ModFluids.NITROGEN_GAS.get(), 5000);
        assertNear(5.0f, high.getGasHandler().getPressure(), 1.0e-4f, "high tank initial pressure");
        assertNear(0.0f, low.getGasHandler().getPressure(), 1.0e-4f, "low tank initial pressure");

        BlockPos pipe = helper.absolutePos(new BlockPos(2, 1, 1));
        GasNetwork.tickPipe(helper.getLevel(), pipe);
        assertNear(2.5f, high.getGasHandler().getPressure(), 2.0e-3f, "high tank equalized pressure");
        assertNear(2.5f, low.getGasHandler().getPressure(), 2.0e-3f, "low tank equalized pressure");
        assertEquals(2500, high.getGasHandler().getGasAmountMb(), "high tank amount after equalization");
        assertEquals(2500, low.getGasHandler().getGasAmountMb(), "low tank amount after equalization");

        GasNetwork.tickPipe(helper.getLevel(), pipe);
        assertEquals(2500, high.getGasHandler().getGasAmountMb(), "high tank unchanged at equal pressure");
        assertEquals(2500, low.getGasHandler().getGasAmountMb(), "low tank unchanged at equal pressure");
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

        GasNetwork.tickPipe(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1)));
        assertEquals(19608, chamber.getTotalFluidMb(), "chamber gas after transfer");
        assertEquals(392, tank.getGasHandler().getGasAmountMb(), "tank gas after transfer");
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
        fillGas(low, ModFluids.NITROGEN_GAS.get(), 2000);
        fillGas(high, ModFluids.NITROGEN_GAS.get(), 4000);

        GasNetwork.tickPipe(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1)));
        assertEquals(3000, low.getGasHandler().getGasAmountMb(), "low tank after receiving gas");
        assertEquals(3000, high.getGasHandler().getGasAmountMb(), "high tank after losing gas");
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
        assertNear(5.5f, tank.getGasHandler().getPressure(), 1.0e-4f, "sub-dm3 tank pressure");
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
    public static void gasPipeEqualizesHotAndColdGasByPressure(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        placeWestEastPipe(helper, 2, 1, 1);
        helper.setBlock(3, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity hot = helper.getBlockEntity(new BlockPos(1, 1, 1));
        GasTankBlockEntity cold = helper.getBlockEntity(new BlockPos(3, 1, 1));
        fillGasAt(hot, ModFluids.NITROGEN_GAS.get(), 1000, 596.3);
        fillGasAt(cold, ModFluids.NITROGEN_GAS.get(), 1000, 298.15);
        assertNear(2.0f, hot.getGasHandler().getPressure(), 1.0e-4f, "hot tank initial pressure");
        assertNear(1.0f, cold.getGasHandler().getPressure(), 1.0e-4f, "cold tank initial pressure");
        assertNear(596.3f, hot.getGasHandler().getGasTemperatureK(), 1.0e-3f,
                "hot tank gas temperature");
        if (!GasThermal.hasTemperature(hot.getTankInventory().getFluid()))
            throw new AssertionError("Gas tank fluid stack lost its temperature NBT");

        GasNetwork.tickPipe(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1)));
        assertEquals(750, hot.getGasHandler().getGasAmountMb(), "hot tank amount after equalization");
        assertEquals(1250, cold.getGasHandler().getGasAmountMb(), "cold tank amount after equalization");
        assertNear(1.5f, hot.getGasHandler().getPressure(), 2.0e-3f, "hot tank final pressure");
        assertNear(1.5f, cold.getGasHandler().getPressure(), 2.0e-3f, "cold tank final pressure");
        assertNear(596.3, GasThermal.getTemperatureK(hot.getTankInventory().getFluid()), 1.0e-3,
                "source gas should keep its temperature");
        double expectedColdTemperature = (1000.0 * 298.15 + 250.0 * 596.3) / 1250.0;
        assertNear(expectedColdTemperature,
                GasThermal.getTemperatureK(cold.getTankInventory().getFluid()), 1.0e-3,
                "destination gas should mix temperature by amount");
        helper.succeed();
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
            throw new AssertionError(what + ": expected " + expected + " but got " + actual);
    }

    private static void assertNear(double expected, double actual, double tolerance, String what) {
        if (Math.abs(expected - actual) > tolerance)
            throw new AssertionError(what + ": expected " + expected + " but got " + actual);
    }
}
