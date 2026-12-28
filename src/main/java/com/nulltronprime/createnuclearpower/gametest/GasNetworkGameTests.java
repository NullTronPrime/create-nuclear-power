package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasPipeBlock;
import com.nulltronprime.createnuclearpower.block.GasPumpBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.gas.GasNetwork;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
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

    private static void assertEquals(long expected, long actual, String what) {
        if (expected != actual)
            throw new AssertionError(what + ": expected " + expected + " but got " + actual);
    }

    private static void assertNear(float expected, float actual, float tolerance, String what) {
        if (Math.abs(expected - actual) > tolerance)
            throw new AssertionError(what + ": expected " + expected + " but got " + actual);
    }
}
