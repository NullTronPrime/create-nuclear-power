package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.phase.PhaseTable;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModFluidTags;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(CreateNuclearPower.MOD_ID)
@PrefixGameTestTemplate(false)
public class PhaseTransitionGameTests {

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everySubstanceHasBothPhases(GameTestHelper helper) {
        if (PhaseTable.PAIRS.size() != 17)
            throw new GameTestAssertException("Expected 17 phase pairs, got " + PhaseTable.PAIRS.size());
        if (PhaseTable.transitions().size() != 34)
            throw new GameTestAssertException("Expected vaporize and condense recipes for every pair");
        for (String name : PhaseTable.NEW_LIQUIDS) {
            Fluid fluid = fluid(id(name));
            if (fluid == Fluids.EMPTY || ModFluidTags.isGas(fluid))
                throw new GameTestAssertException("New liquid phase is missing or classified as gas: " + name);
        }
        for (String name : PhaseTable.NEW_GASES) {
            Fluid fluid = fluid(id(name));
            if (fluid == Fluids.EMPTY || !ModFluidTags.isGas(fluid))
                throw new GameTestAssertException("New gas phase is missing or not classified as gas: " + name);
            if (!fluid.builtInRegistryHolder().is(ModFluidTags.GASES))
                throw new GameTestAssertException("New gas is missing from the gases tag: " + name);
        }
        for (PhaseTable.Pair pair : PhaseTable.PAIRS) {
            Fluid liquid = fluid(pair.liquid());
            Fluid gas = fluid(pair.gas());
            if (liquid == Fluids.EMPTY || gas == Fluids.EMPTY)
                throw new GameTestAssertException("Unregistered phase pair: " + pair);
            if (ModFluidTags.isGas(liquid))
                throw new GameTestAssertException("Liquid phase is a gas: " + pair.liquid());
            if (!ModFluidTags.isGas(gas))
                throw new GameTestAssertException("Gas phase is not a gas: " + pair.gas());
            FluidStack liquidStack = new FluidStack(liquid, 1000);
            FluidStack gasStack = new FluidStack(gas, 1000);
            double threshold = PhaseTable.transitionTemperatureK(pair, PhaseTable.REFERENCE_PRESSURE_KPA);
            if (!PhaseTable.transition(liquidStack, threshold + 1.0e-6).orElse(Fluids.EMPTY).equals(gas))
                throw new GameTestAssertException("Liquid did not vaporize at its threshold: " + pair.liquid());
            if (PhaseTable.transition(liquidStack, threshold - 0.01).isPresent())
                throw new GameTestAssertException("Liquid vaporized below its threshold: " + pair.liquid());
            if (!PhaseTable.transition(gasStack, threshold - 0.01).orElse(Fluids.EMPTY).equals(liquid))
                throw new GameTestAssertException("Gas did not condense below its threshold: " + pair.gas());
            if (PhaseTable.transition(gasStack, threshold).isPresent())
                throw new GameTestAssertException("Gas condensed at its boiling point: " + pair.gas());
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void chamberBoilsWaterAndCondensesSteam(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(1, 1, 1));
        fill(chamber, Fluids.WATER, 1000);
        chamber.getHeat().setKelvin(400.0);
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            if (amount(chamber, fluid(id("water_vapor_gas"))) != 1000)
                throw new GameTestAssertException("Water did not vaporize in the heated chamber");
            if (amount(chamber, Fluids.WATER) != 0)
                throw new GameTestAssertException("Liquid water remained at 400 K");
            chamber.getHeat().setKelvin(300.0);
        }).thenIdle(14).thenExecute(() -> {
            if (amount(chamber, Fluids.WATER) != 1000)
                throw new GameTestAssertException("Water vapor did not condense in the cooled chamber");
            if (amount(chamber, fluid(id("water_vapor_gas"))) != 0)
                throw new GameTestAssertException("Vapor remained below its condensation point");
            FluidStack drained = chamber.getGasHandler().drain(
                    new FluidStack(Fluids.WATER, 100), IFluidHandler.FluidAction.EXECUTE);
            if (!GasThermal.hasTemperature(drained))
                throw new GameTestAssertException("Drained liquid lost its temperature");
            assertNear(300.0, GasThermal.getTemperatureK(drained), 20.0, "condensed water temperature");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void pressureMovesBoilingAndCondensationPoints(GameTestHelper helper) {
        PhaseTable.Pair water = PhaseTable.PAIRS.stream()
                .filter(pair -> pair.liquid().equals(ResourceLocation.withDefaultNamespace("water")))
                .findFirst().orElseThrow();
        double low = PhaseTable.transitionTemperatureK(water, PhaseTable.MIN_PRESSURE_KPA);
        double reference = PhaseTable.transitionTemperatureK(water, PhaseTable.REFERENCE_PRESSURE_KPA);
        double high = PhaseTable.transitionTemperatureK(water, 6.0);
        if (!(low < reference && reference < high))
            throw new GameTestAssertException("Water boiling point did not increase with pressure");
        assertNear(water.temperatureK(), reference, 1.0e-6, "reference-pressure boiling point");
        assertNear(reference, PhaseTable.transitionTemperatureK(water, 0.0), 1.0e-9,
                "missing vessel pressure uses the reference");

        Fluid liquid = fluid(water.liquid());
        Fluid gas = fluid(water.gas());
        FluidStack liquidStack = new FluidStack(liquid, 1000);
        FluidStack gasStack = new FluidStack(gas, 1000);
        if (PhaseTable.transition(liquidStack, 400.0, 6.0).isPresent())
            throw new GameTestAssertException("Water vaporized below its pressure-adjusted boiling point");
        if (!PhaseTable.transition(liquidStack, 400.0, 1.0).orElse(Fluids.EMPTY).equals(gas))
            throw new GameTestAssertException("Water did not vaporize above its low-pressure boiling point");
        if (!PhaseTable.transition(gasStack, 400.0, 6.0).orElse(Fluids.EMPTY).equals(liquid))
            throw new GameTestAssertException("High-pressure steam did not condense below its raised point");
        if (PhaseTable.transition(gasStack, 400.0, 1.0).isPresent())
            throw new GameTestAssertException("Low-pressure steam condensed above its lowered point");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasTankCondensesAndVaporizesWithTemperature(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity tank = helper.getBlockEntity(new BlockPos(1, 1, 1));
        Fluid waterVapor = fluid(id("water_vapor_gas"));
        int filled = tank.getTankInventory().fill(GasThermal.withTemperature(
                new FluidStack(waterVapor, 1000), 400.0), IFluidHandler.FluidAction.EXECUTE);
        if (filled != 1000)
            throw new GameTestAssertException("Could not fill the gas tank with water vapor");
        tank.getHeat().setKelvin(300.0);
        helper.startSequence().thenIdle(14).thenExecute(() -> {
            if (tank.getGasHandler().isHoldingGas())
                throw new GameTestAssertException("Cooled tank still holds water as a gas");
            FluidStack held = tank.getTankInventory().getFluid();
            if (held.getFluid() != Fluids.WATER || held.getAmount() != 1000)
                throw new GameTestAssertException("Condensed tank contents are not water");
            FluidStack drained = tank.getTankInventory().drain(100, IFluidHandler.FluidAction.EXECUTE);
            if (!GasThermal.hasTemperature(drained))
                throw new GameTestAssertException("Tank-drained liquid lost its temperature");
            assertNear(300.0, GasThermal.getTemperatureK(drained), 20.0, "tank liquid temperature");
            tank.getHeat().setKelvin(400.0);
        }).thenIdle(2).thenExecute(() -> {
            if (!tank.getGasHandler().isHoldingGas())
                throw new GameTestAssertException("Reheated tank did not vaporize its liquid");
            if (tank.getTankInventory().getFluid().getAmount() != 900)
                throw new GameTestAssertException("Reheated tank lost vaporized water");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void createTankAndPumpPreserveFluidTemperature(GameTestHelper helper) {
        Block tankBlock = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", "fluid_tank"));
        helper.setBlock(1, 1, 1, tankBlock);
        helper.setBlock(3, 1, 1, tankBlock);
        BlockPos pumpPos = helper.absolutePos(new BlockPos(2, 1, 1));
        BlockState pumpState = BuiltInRegistries.BLOCK
                .get(ResourceLocation.fromNamespaceAndPath("create", "mechanical_pump"))
                .defaultBlockState().setValue(BlockStateProperties.FACING, Direction.EAST);
        helper.getLevel().setBlockAndUpdate(pumpPos, pumpState);
        FluidTankBlockEntity source = helper.getBlockEntity(new BlockPos(1, 1, 1));
        FluidTankBlockEntity target = helper.getBlockEntity(new BlockPos(3, 1, 1));
        if (!(helper.getBlockEntity(new BlockPos(2, 1, 1)) instanceof KineticBlockEntity pump))
            throw new GameTestAssertException("Create mechanical pump did not create its kinetic block entity");
        int filled = source.getTankInventory().fill(GasThermal.withTemperature(
                new FluidStack(Fluids.WATER, 1000), 400.0), IFluidHandler.FluidAction.EXECUTE);
        if (filled != 1000)
            throw new GameTestAssertException("Create fluid tank did not accept the hot water");
        helper.onEachTick(() -> pump.setSpeed(32.0f));
        helper.startSequence().thenIdle(80).thenExecute(() -> {
            if (target.getTankInventory().getFluidAmount() <= 0)
                throw new GameTestAssertException("Create pump moved no water through the fluid tanks");
            FluidStack held = target.getTankInventory().getFluid();
            if (!GasThermal.hasTemperature(held))
                throw new GameTestAssertException("Create pump and tank dropped the fluid temperature");
            assertNear(400.0, GasThermal.getTemperatureK(held), 0.01, "Create-transported water temperature");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void waterFreezesAndSomeLiquidsHaveSolidPhases(GameTestHelper helper) {
        if (PhaseTable.freezing(new FluidStack(Fluids.WATER, 1000), 273.15).orElseThrow().solid() != Items.ICE)
            throw new GameTestAssertException("Water does not freeze to ice at 0 C");
        if (PhaseTable.freezing(new FluidStack(Fluids.WATER, 1000), 273.16).isPresent())
            throw new GameTestAssertException("Water froze above 0 C");
        if (PhaseTable.freezing(new FluidStack(fluid(id("distilled_water")), 1000), 273.0)
                .orElseThrow().solid() != Items.PACKED_ICE)
            throw new GameTestAssertException("Distilled water does not freeze to packed ice");
        if (PhaseTable.freezing(new FluidStack(Fluids.LAVA, 1000), 1300.0).isPresent())
            throw new GameTestAssertException("Ambient-temperature lava froze immediately");
        if (PhaseTable.freezing(new FluidStack(Fluids.LAVA, 1000), 900.0).orElseThrow().solid() != Items.OBSIDIAN)
            throw new GameTestAssertException("Cold lava does not freeze to obsidian");
        if (PhaseTable.freezeTransitions().size() != PhaseTable.FREEZING.size())
            throw new GameTestAssertException("Freezing JEI recipes do not cover every frozen liquid");
        if (PhaseTable.melting(new ItemStack(Items.ICE), 273.15).isPresent())
            throw new GameTestAssertException("Ice melted at exactly its freezing point");
        if (!PhaseTable.melting(new ItemStack(Items.ICE), 273.16).orElseThrow().liquid()
                .equals(ResourceLocation.withDefaultNamespace("water")))
            throw new GameTestAssertException("Ice did not melt to water");
        if (!PhaseTable.melting(new ItemStack(Items.PACKED_ICE), 273.16).orElseThrow().liquid()
                .equals(id("distilled_water")))
            throw new GameTestAssertException("Packed ice did not melt to distilled water");
        if (!PhaseTable.melting(new ItemStack(Items.OBSIDIAN), 1000.1).orElseThrow().liquid()
                .equals(ResourceLocation.withDefaultNamespace("lava")))
            throw new GameTestAssertException("Obsidian did not melt to lava");
        if (PhaseTable.meltingTransitions().size() != PhaseTable.FREEZING.size())
            throw new GameTestAssertException("Melting JEI recipes do not cover every solid");

        helper.setBlock(1, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(1, 1, 1));
        fill(chamber, Fluids.WATER, 1000);
        chamber.getHeat().setKelvin(260.0);
        BlockPos center = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.startSequence().thenIdle(2).thenExecute(() -> {
            if (amount(chamber, Fluids.WATER) != 0)
                throw new GameTestAssertException("Supercooled chamber still holds liquid water");
            var drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                    new AABB(center).inflate(3.0));
            boolean ice = drops.stream().anyMatch(entity -> entity.getItem().is(Items.ICE));
            if (!ice)
                throw new GameTestAssertException("Freezing water did not drop an ice item");
            if (!chamber.getItemHandler().insertItem(0, new ItemStack(Items.ICE), true).isEmpty())
                throw new GameTestAssertException("The chamber rejected ice as a meltable solid input");
            chamber.getItemHandler().setStackInSlot(0, new ItemStack(Items.ICE));
            chamber.getHeat().setKelvin(300.0);
        }).thenIdle(2).thenExecute(() -> {
            if (amount(chamber, Fluids.WATER) != 1000)
                throw new GameTestAssertException("Heated chamber did not melt ice into water");
            if (!chamber.getItemHandler().getStackInSlot(0).isEmpty())
                throw new GameTestAssertException("Melted ice item remained in the chamber");
        }).thenSucceed();
    }

    private static void fill(ReactionChamberBlockEntity chamber, Fluid fluid, int amount) {
        int filled = chamber.getGasHandler().fill(new FluidStack(fluid, amount),
                IFluidHandler.FluidAction.EXECUTE);
        if (filled != amount)
            throw new GameTestAssertException("Filled " + filled + " of " + amount + " mB");
    }

    private static int amount(ReactionChamberBlockEntity chamber, Fluid fluid) {
        int total = 0;
        for (FluidStack stack : chamber.getFluidContents()) {
            if (stack.getFluid() == fluid)
                total += stack.getAmount();
        }
        return total;
    }

    private static Fluid fluid(ResourceLocation id) {
        return BuiltInRegistries.FLUID.get(id);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, path);
    }

    private static void assertNear(double expected, double actual, double tolerance, String what) {
        if (!(Math.abs(expected - actual) <= tolerance))
            throw new GameTestAssertException(what + ": expected " + expected + " but got " + actual);
    }
}
