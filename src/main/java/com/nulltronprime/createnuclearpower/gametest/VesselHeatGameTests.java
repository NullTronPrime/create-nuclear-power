package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.block.TestHeaterBlockEntity;
import com.nulltronprime.createnuclearpower.gas.GasNetwork;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.gas.FluidThermal;
import com.nulltronprime.createnuclearpower.heat.BurnerHeat;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.network.ReactionRecipesPayload;
import com.nulltronprime.createnuclearpower.network.SetTestHeaterPayload;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipe;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import com.nulltronprime.createnuclearpower.reaction.ReactionKinetics;
import com.nulltronprime.createnuclearpower.reaction.ReactionThermodynamics;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import com.simibubi.create.api.connectivity.ConnectivityHandler;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import net.minecraft.core.registries.BuiltInRegistries;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@GameTestHolder(CreateNuclearPower.MOD_ID)
@PrefixGameTestTemplate(false)
public class VesselHeatGameTests {

    private static final double AMBIENT = VesselHeat.AMBIENT_K;

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void everyGasPressesTheSame(GameTestHelper helper) {
        Fluid[] gases = {ModFluids.HYDROGEN_GAS.get(), ModFluids.NITROGEN_GAS.get(),
                ModFluids.URANIUM_HEXAFLUORIDE_GAS.get()};
        for (Fluid gas : gases) {
            GasTankBlockEntity tank = place(helper, 1, 1, ModBlocks.GAS_TANK.get());
            ReactionChamberBlockEntity chamber = place(helper, 3, 1, ModBlocks.REACTION_CHAMBER.get());
            CentrifugeCylinderBlockEntity cylinder = place(helper, 5, 1, ModBlocks.CENTRIFUGE_CYLINDER.get());
            fillTank(tank, gas, 100000);
            assertEquals(100000, fill(chamber.getGasHandler(), gas, 100000), "chamber fill");
            assertEquals(2000, fill(cylinder.getGasHandler(), gas, 2000), "cylinder fill");
            assertNear(2.0, tank.getGasHandler().getPressure(), 1.0e-4, "tank pressure");
            assertNear(2.0, chamber.getPressure(), 1.0e-4, "chamber pressure");
            assertNear(2.0, cylinder.getPressure(), 1.0e-4, "cylinder pressure");
            assertEquals(200000, fill(chamber.getGasHandler(), gas, 1000000), "chamber room up to 6");
            assertEquals(4000, fill(cylinder.getGasHandler(), gas, 1000000), "cylinder room up to 6");
            for (int x = 1; x <= 5; x += 2)
                helper.setBlock(x, 1, 1, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void sealedVesselsPressHarderWhenHot(GameTestHelper helper) {
        GasTankBlockEntity tank = place(helper, 1, 1, ModBlocks.GAS_TANK.get());
        ReactionChamberBlockEntity chamber = place(helper, 3, 1, ModBlocks.REACTION_CHAMBER.get());
        fillTank(tank, ModFluids.NITROGEN_GAS.get(), 100000);
        setGas(tank, AMBIENT * 2.0);
        chamber.getGasHandler().fill(gas(100000, AMBIENT * 2.0), IFluidHandler.FluidAction.EXECUTE);
        assertNear(4.0, tank.getGasHandler().getPressure(), 1.0e-4, "hot tank");
        assertNear(4.0, chamber.getPressure(), 1.0e-4, "hot chamber");
        assertEquals(100000, tank.getGasHandler().getGasAmountMb(), "tank gas is unchanged");
        assertEquals(50000, chamber.getGasHandler().fill(gas(1000000, AMBIENT * 2.0),
                IFluidHandler.FluidAction.SIMULATE), "hot chamber room for hot gas");
        assertEquals(100000, chamber.getGasHandler().fill(gas(1000000, AMBIENT),
                IFluidHandler.FluidAction.SIMULATE), "hot chamber room for cool gas");
        assertEquals(16666, chamber.getGasHandler().fill(new FluidStack(Fluids.WATER, 50000),
                IFluidHandler.FluidAction.SIMULATE), "hot chamber room for liquid");
        ItemStack dust = new ItemStack(ModItems.CALCIUM_FLUORIDE_DUST.get(), 400);
        assertEquals(400 - 166, chamber.getItemHandler().insertItem(0, dust, true).getCount(), "hot chamber room for solids");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void liquidRaisesTheGasPressure(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = place(helper, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        fill(chamber.getGasHandler(), ModFluids.NITROGEN_GAS.get(), 100000);
        assertNear(2.0, chamber.getPressure(), 1.0e-4, "without liquid");
        fill(chamber.getGasHandler(), Fluids.WATER, 25000);
        assertNear(4.0, chamber.getPressure(), 1.0e-4, "half full of liquid");
        assertNear(AMBIENT, chamber.getHeat().getKelvin(), 0.0, "water at room temperature changes nothing");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void hotChamberFinishesFirst(GameTestHelper helper) {
        ReactionChamberBlockEntity hot = place(helper, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        ReactionChamberBlockEntity cold = place(helper, 3, 1, ModBlocks.REACTION_CHAMBER.get());
        hot.getHeat().setKelvin(573.15);
        for (ReactionChamberBlockEntity chamber : List.of(hot, cold)) {
            fill(chamber.getGasHandler(), ModFluids.SULFUR_DIOXIDE_GAS.get(), 1000);
            fill(chamber.getGasHandler(), ModFluids.OXYGEN_GAS.get(), 500);
        }
        helper.startSequence().thenIdle(10).thenExecute(() -> {
            int hotProduct = amount(hot, ModFluids.SULFUR_TRIOXIDE_GAS.get());
            int coldProduct = amount(cold, ModFluids.SULFUR_TRIOXIDE_GAS.get());
            if (coldProduct <= 0 || hotProduct < coldProduct * 5)
                throw new GameTestAssertException("Hot made " + hotProduct + " mB, cold " + coldProduct + " mB");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void temperatureFactorIsScaledWithoutGameplayCap(GameTestHelper helper) {
        for (ReactionChamberRecipe recipe : ReactionChamberRecipes.getRecipes())
            assertNear(1.0, ReactionKinetics.temperatureFactor(recipe,
                            ReactionKinetics.arrheniusReferenceTemperatureK(recipe)), 0.0,
                    recipe.getId() + " at its reference temperature");
        ReactionChamberRecipe strong = recipe(150.0);
        assertNear(AMBIENT, ReactionKinetics.arrheniusReferenceTemperatureK(strong), 0.0,
                "a recipe without high-temperature thermodynamics");
        assertNear(77.8588279, ReactionKinetics.temperatureFactor(strong, 573.15), 1.0e-4,
                "heating past the former 64x cap");
        assertNear(6.2, ReactionKinetics.temperatureFactor(strong, 373.15), 0.05, "150 kJ at 100 C");
        assertNear(3.2, ReactionKinetics.temperatureFactor(recipe(40.0), 573.15), 0.05, "40 kJ at 300 C");
        assertNear(0.65, ReactionKinetics.temperatureFactor(recipe(40.0), 253.15), 0.01, "40 kJ at -20 C");
        assertNear(64674796.3556, ReactionKinetics.temperatureFactor(recipe(-150.0), 100.0), 1.0e-3,
                "cold negative activation without the former 64x cap");

        ReactionChamberRecipe calcination = recipeByName("uranium_trioxide");
        double calcinationReference = ReactionKinetics.arrheniusReferenceTemperatureK(calcination);
        assertNear(ReactionThermodynamics.standardTransitionTemperatureK(calcination),
                calcinationReference, 1.0e-9, "high-temperature-only calcination reference");
        assertNear(1.0, ReactionKinetics.temperatureFactor(calcination, calcinationReference), 1.0e-9,
                "calcination at its onset");
        assertNear(1.1994, ReactionKinetics.temperatureFactor(calcination, 500.0), 0.002,
                "calcination just above its onset");
        if (ReactionThermodynamics.standardForwardFactor(calcination, calcinationReference * 1.001) <= 0.0)
            throw new GameTestAssertException("Calcination should still proceed above its onset");

        ReactionChamberRecipe nitrogenOxide = recipeByName("nitrogen_monoxide_from_elements");
        double nitrogenOxideReference = ReactionKinetics.arrheniusReferenceTemperatureK(nitrogenOxide);
        assertNear(ReactionThermodynamics.standardTransitionTemperatureK(nitrogenOxide),
                nitrogenOxideReference, 1.0e-9, "very-high-temperature reaction reference");
        assertNear(1.0, ReactionKinetics.temperatureFactor(nitrogenOxide, nitrogenOxideReference), 1.0e-9,
                "nitrogen oxide formation at its onset");
        if (ReactionKinetics.temperatureFactor(nitrogenOxide, 8000.0) > 1.05)
            throw new GameTestAssertException("A high-temperature reaction accelerated insanely above its onset");

        assertNear(AMBIENT, ReactionKinetics.arrheniusReferenceTemperatureK(
                recipeByName("nitrogen_dioxide")), 0.0, "room-temperature exothermic oxidation reference");
        assertNear(AMBIENT, ReactionKinetics.arrheniusReferenceTemperatureK(
                recipeByName("fluorine_electrolysis")), 0.0, "externally driven reaction reference");
        helper.succeed();
    }

    private static ReactionChamberRecipe recipeByName(String path) {
        return ReactionChamberRecipes.getRecipes().stream()
                .filter(recipe -> recipe.getId().getPath().equals(path))
                .findFirst().orElseThrow();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasSettlesBetweenHotAndCold(GameTestHelper helper) {
        GasTankBlockEntity hot = place(helper, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity cold = place(helper, 3, 1, ModBlocks.GAS_TANK.get());
        placePipe(helper);
        fillTank(hot, ModFluids.NITROGEN_GAS.get(), 50000);
        fillTank(cold, ModFluids.NITROGEN_GAS.get(), 50000);
        for (int i = 0; i < 400; i++) {
            setGas(hot, AMBIENT * 3.0);
            setGas(cold, AMBIENT);
            GasNetwork.tickPipe(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1)));
        }
        setGas(hot, AMBIENT * 3.0);
        setGas(cold, AMBIENT);
        assertNear(hot.getGasHandler().getPressure(), cold.getGasHandler().getPressure(), 2.0e-3, "same pressure");
        assertNear(25000, hot.getGasHandler().getGasAmountMb(), 30, "gas in the hot tank");
        assertNear(75000, cold.getGasHandler().getGasAmountMb(), 30, "gas in the cold tank");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void movedGasCarriesItsHeat(GameTestHelper helper) {
        GasTankBlockEntity hot = place(helper, 1, 1, ModBlocks.GAS_TANK.get());
        GasTankBlockEntity cold = place(helper, 3, 1, ModBlocks.GAS_TANK.get());
        placePipe(helper);
        fillTank(hot, ModFluids.NITROGEN_GAS.get(), 100000);
        setGas(hot, 800.0);
        GasNetwork.tickPipe(helper.getLevel(), helper.absolutePos(new BlockPos(2, 1, 1)));
        if (cold.getGasHandler().getGasAmountMb() <= 0)
            throw new GameTestAssertException("No gas moved");
        assertNear(800.0, gasKelvin(cold), 1.0e-9, "moved gas");
        assertNear(800.0, gasKelvin(hot), 1.0e-9, "gas left behind");
        assertNear(AMBIENT, cold.getHeat().getKelvin(), 0.0, "the cold tank itself warms later");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fluidsMixByHeatCapacity(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = place(helper, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        chamber.getHeat().setKelvin(500.0);
        fill(chamber.getGasHandler(), Fluids.WATER, 5000);
        assertNear((500.0 + AMBIENT) / 2.0, chamber.getHeat().getKelvin(), 1.0e-9, "water cools the chamber");
        GasTankBlockEntity tank = place(helper, 3, 1, ModBlocks.GAS_TANK.get());
        tank.getTankInventory().fill(new FluidStack(Fluids.LAVA, 1000), IFluidHandler.FluidAction.SIMULATE);
        assertNear(AMBIENT, tank.getHeat().getKelvin(), 0.0, "a simulated fill changes nothing");
        fill(tank.getTankInventory(), Fluids.LAVA, 5000);
        double lavaCapacity = VesselHeat.capacityOf(new FluidStack(Fluids.LAVA, 5000));
        assertNear((10.0 * AMBIENT + 1300.0 * lavaCapacity) / (10.0 + lavaCapacity),
                tank.getHeat().getKelvin(), 1.0e-9, "lava heats the tank by its own heat capacity");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void specificHeatDrivesVesselAndGasCapacities(GameTestHelper helper) {
        assertNear(4184.0, FluidThermal.specificHeatJPerKgK(new FluidStack(Fluids.WATER, 1000)),
                1.0e-9, "water specific heat");
        assertNear(4184.0, FluidThermal.specificHeatJPerKgK(
                        new FluidStack(ModFluids.DISTILLED_WATER.get(), 1000)),
                1.0e-9, "distilled water specific heat");
        assertNear(1380.0, FluidThermal.specificHeatJPerKgK(
                        new FluidStack(ModFluids.SULFURIC_ACID.get(), 1000)),
                1.0e-9, "sulfuric acid specific heat");
        assertNear(1720.0, FluidThermal.specificHeatJPerKgK(
                        new FluidStack(ModFluids.NITRIC_ACID.get(), 1000)),
                1.0e-9, "nitric acid specific heat");
        assertNear(1000.0, FluidThermal.specificHeatJPerKgK(new FluidStack(Fluids.LAVA, 1000)),
                1.0e-9, "lava specific heat");

        FluidStack water = new FluidStack(Fluids.WATER, 1000);
        FluidStack distilled = new FluidStack(ModFluids.DISTILLED_WATER.get(), 1000);
        FluidStack sulfuric = new FluidStack(ModFluids.SULFURIC_ACID.get(), 1000);
        FluidStack nitric = new FluidStack(ModFluids.NITRIC_ACID.get(), 1000);
        FluidStack nitrogen = new FluidStack(ModFluids.NITROGEN_GAS.get(), 1000);
        FluidStack helium = new FluidStack(ModFluids.HELIUM_GAS.get(), 1000);
        FluidStack sulfurDioxide = new FluidStack(ModFluids.SULFUR_DIOXIDE_GAS.get(), 1000);
        double waterCapacity = VesselHeat.capacityOf(water);
        assertNear(VesselHeat.CAPACITY_PER_LIQUID_MB * 1000.0, waterCapacity, 1.0e-9,
                "water reference capacity");
        assertNear(waterCapacity, VesselHeat.capacityOf(distilled), 1.0e-9, "distilled water capacity");
        double sulfuricCapacity = VesselHeat.capacityOf(sulfuric);
        double nitricCapacity = VesselHeat.capacityOf(nitric);
        if (!(sulfuricCapacity < nitricCapacity && nitricCapacity < waterCapacity))
            throw new GameTestAssertException("Liquid capacities did not follow specific heat");
        assertNear(waterCapacity * FluidThermal.liquidHeatCapacityJPerK(sulfuric)
                        / FluidThermal.liquidHeatCapacityJPerK(water),
                sulfuricCapacity, 1.0e-9, "sulfuric acid capacity ratio");

        double nitrogenCapacity = VesselHeat.gasCapacityOf(nitrogen);
        assertNear(VesselHeat.CAPACITY_PER_GAS_MB * 1000.0, nitrogenCapacity, 1.0e-9,
                "diatomic nitrogen reference capacity");
        assertNear(nitrogenCapacity * 0.6, VesselHeat.gasCapacityOf(helium), 1.0e-9,
                "monatomic helium capacity");
        assertNear(nitrogenCapacity * 1.2, VesselHeat.gasCapacityOf(sulfurDioxide), 1.0e-9,
                "polyatomic sulfur dioxide capacity");
        assertNear(0.0, VesselHeat.capacityOf(nitrogen), 1.0e-9, "gas in the liquid term");
        assertNear(0.0, VesselHeat.gasCapacityOf(water), 1.0e-9, "liquid in the gas term");
        FluidStack hydrogen = new FluidStack(ModFluids.HYDROGEN_GAS.get(), 1000);
        assertNear(1.0, FluidThermal.relativeThermalConductivity(nitrogen), 1.0e-9,
                "nitrogen conductivity reference");
        double hydrogenConductivity = FluidThermal.relativeThermalConductivity(hydrogen);
        double sulfurDioxideConductivity = FluidThermal.relativeThermalConductivity(sulfurDioxide);
        if (!(hydrogenConductivity > 1.0 && sulfurDioxideConductivity < 1.0))
            throw new GameTestAssertException("Gas conductivities did not differ around the nitrogen reference");
        double waterConductivity = FluidThermal.relativeThermalConductivity(water);
        double sulfuricConductivity = FluidThermal.relativeThermalConductivity(sulfuric);
        double nitricConductivity = FluidThermal.relativeThermalConductivity(nitric);
        if (!(sulfuricConductivity < nitricConductivity && nitricConductivity < waterConductivity))
            throw new GameTestAssertException("Liquid conductivities did not follow the material table");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void temperatureIsSavedAndOldSavesAreAmbient(GameTestHelper helper) {
        for (Block block : List.of(ModBlocks.GAS_TANK.get(), ModBlocks.REACTION_CHAMBER.get(),
                ModBlocks.CENTRIFUGE_CYLINDER.get())) {
            BlockEntity source = place(helper, 1, 1, block);
            BlockEntity target = place(helper, 3, 1, block);
            heat(source).setKelvin(450.0);
            CompoundTag saved = source.saveWithoutMetadata(helper.getLevel().registryAccess());
            saved.remove("LastKnownPos");
            target.loadWithComponents(saved, helper.getLevel().registryAccess());
            assertNear(450.0, heat(target).getKelvin(), 0.0, "saved temperature");
            saved.remove("Temperature");
            target.loadWithComponents(saved, helper.getLevel().registryAccess());
            assertNear(AMBIENT, heat(target).getKelvin(), 0.0, "old save");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void vesselsCoolDownAndSleep(GameTestHelper helper) {
        BlockPos pos = BlockPos.ZERO;
        VesselHeat heat = new VesselHeat(() -> {
        }, () -> 0.0);
        if (heat.tick(0L, pos, 1, 1))
            throw new GameTestAssertException("A vessel at ambient has nothing to send");
        heat.setKelvin(573.15);
        int sent = 0;
        long lastSent = -100L;
        for (long time = 1L; time <= 20000L; time++) {
            if (heat.tick(time, pos, 1, 1)) {
                if (time - lastSent < 20L)
                    throw new GameTestAssertException("Sent twice within a second");
                lastSent = time;
                sent++;
            }
            if (time == 830L)
                assertNear(AMBIENT + 275.0 * Math.exp(-0.996), heat.getKelvin(), 0.5, "after 830 ticks");
        }
        assertNear(AMBIENT, heat.getKelvin(), 0.0, "settled");
        if (sent < 10 || sent > 276)
            throw new GameTestAssertException("Sent " + sent + " updates");
        if (heat.tick(20010L, pos, 1, 1))
            throw new GameTestAssertException("A settled vessel should sleep");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void multiblocksMixAndKeepTheirHeat(GameTestHelper helper) {
        for (int z : new int[]{1, 4}) {
            Block block = z == 1 ? ModBlocks.GAS_TANK.get() : ModBlocks.REACTION_CHAMBER.get();
            BlockEntity bottom = placeAt(helper, new BlockPos(1, 1, z), block);
            BlockEntity top = placeAt(helper, new BlockPos(1, 3, z), block);
            handler(bottom).fill(gas(5000, 400.0), IFluidHandler.FluidAction.EXECUTE);
            handler(top).fill(gas(5000, 600.0), IFluidHandler.FluidAction.EXECUTE);
            heat(bottom).setKelvin(400.0);
            heat(top).setKelvin(600.0);
            helper.setBlock(new BlockPos(1, 2, z), block);
            if (heat(bottom) != heat(top))
                throw new GameTestAssertException("The blocks did not join");
            assertNear((10.0 * 400.0 + 10.0 * AMBIENT + 10.0 * 600.0) / 30.0, heat(bottom).getKelvin(), 1.0e-6,
                    "mixed temperature");
            assertEquals(10000, handler(bottom).getFluidInTank(0).getAmount(), "gas after joining");
            assertNear(500.0, GasThermal.getTemperatureK(handler(bottom).getFluidInTank(0)), 1.0e-6, "mixed gas");
            heat(bottom).setKelvin(700.0);
            helper.setBlock(new BlockPos(1, 1, z), Blocks.AIR);
            assertNear(700.0, heat(top).getKelvin(), 0.0, "the blocks left over keep the temperature");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void splittingKeepsTheHeatInBothParts(GameTestHelper helper) {
        for (int z : new int[]{1, 4}) {
            Block block = z == 1 ? ModBlocks.GAS_TANK.get() : ModBlocks.REACTION_CHAMBER.get();
            for (int y = 1; y <= 3; y++)
                placeAt(helper, new BlockPos(1, y, z), block);
            BlockEntity bottom = helper.getBlockEntity(new BlockPos(1, 1, z));
            if (bottom instanceof GasTankBlockEntity tank)
                ConnectivityHandler.formMulti(tank);
            else
                ConnectivityHandler.formMulti((ReactionChamberBlockEntity) bottom);
            heat(bottom).setKelvin(500.0);
            helper.setBlock(new BlockPos(1, 2, z), Blocks.AIR);
            assertNear(500.0, heat(bottom).getKelvin(), 0.0, "bottom part");
            BlockEntity top = helper.getBlockEntity(new BlockPos(1, 3, z));
            if (heat(top) == heat(bottom))
                throw new GameTestAssertException("The parts did not split");
            assertNear(500.0, heat(top).getKelvin(), 0.0, "top part");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void joiningAnEmptyTankKeepsAllGas(GameTestHelper helper) {
        GasTankBlockEntity empty = placeAt(helper, new BlockPos(1, 1, 1), ModBlocks.GAS_TANK.get());
        GasTankBlockEntity full = placeAt(helper, new BlockPos(1, 3, 1), ModBlocks.GAS_TANK.get());
        fillTank(full, ModFluids.NITROGEN_GAS.get(), 250000);
        assertEquals(250000, full.getTankInventory().getFluidAmount(), "gas before joining");
        helper.setBlock(new BlockPos(1, 2, 1), ModBlocks.GAS_TANK.get());
        assertEquals(3, empty.getTotalTankSize(), "joined tank size");
        assertEquals(250000, empty.getGasHandler().getGasAmountMb(), "gas after joining");
        assertNear(250.0 / 150.0, empty.getGasHandler().getPressure(), 1.0e-4, "pressure after joining");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void overfullCentrifugeKeepsItsGas(GameTestHelper helper) {
        CentrifugeCylinderBlockEntity bottom =
                placeAt(helper, new BlockPos(1, 1, 1), ModBlocks.CENTRIFUGE_CYLINDER.get());
        CompoundTag saved = bottom.saveWithoutMetadata(helper.getLevel().registryAccess());
        saved.put("Gas", new FluidStack(ModFluids.HYDROGEN_GAS.get(), 80000)
                .save(helper.getLevel().registryAccess()));
        bottom.loadWithComponents(saved, helper.getLevel().registryAccess());
        assertEquals(80000, bottom.getGas().getAmount(), "gas after loading");
        assertNear(80.0, bottom.getPressure(), 1.0e-3, "pressure above the limit");
        assertEquals(0, fill(bottom.getGasHandler(), ModFluids.HYDROGEN_GAS.get(), 1000), "takes no more gas");
        assertEquals(80000, bottom.getGas().getAmount(), "gas after a refused fill");

        placeAt(helper, new BlockPos(1, 2, 1), ModBlocks.CENTRIFUGE_CYLINDER.get());
        ConnectivityHandler.formMulti(bottom);
        assertEquals(2, bottom.getHeight(), "joined height");
        assertEquals(80000, bottom.getGas().getAmount(), "gas after joining");
        ConnectivityHandler.splitMulti(bottom);
        CentrifugeCylinderBlockEntity top = helper.getBlockEntity(new BlockPos(1, 2, 1));
        assertEquals(40000, bottom.getGas().getAmount(), "bottom share");
        assertEquals(40000, top.getGas().getAmount(), "top share");
        bottom.getGasHandler().drain(39000, IFluidHandler.FluidAction.EXECUTE);
        assertEquals(5000, fill(bottom.getGasHandler(), ModFluids.HYDROGEN_GAS.get(), 9000), "fills again below the limit");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void testHeaterHoldsItsNeighbours(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = place(helper, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        TestHeaterBlockEntity heater = place(helper, 2, 1, ModBlocks.TEST_HEATER.get());
        GasTankBlockEntity tank = place(helper, 3, 1, ModBlocks.GAS_TANK.get());
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 1));
        FakePlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setPos(pos.getX() + 500.0, pos.getY(), pos.getZ());
        new SetTestHeaterPayload(pos, 300f).apply(player);
        assertNear(25.0, heater.getCelsius(), 0.0, "a player far away cannot set it");
        player.setPos(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
        new SetTestHeaterPayload(pos, Float.NaN).apply(player);
        assertNear(25.0, heater.getCelsius(), 0.0, "not a number");
        new SetTestHeaterPayload(pos, 1.0e9f).apply(player);
        assertNear(TestHeaterBlockEntity.MAX_CELSIUS, heater.getCelsius(), 0.0, "upper limit");
        heater.heatNeighbours();
        assertNear(TestHeaterBlockEntity.MAX_CELSIUS + VesselHeat.CELSIUS_OFFSET,
                chamber.getHeat().getKelvin(), 1.0e-6, "heater reaches its high setpoint in one interval");
        assertNear(TestHeaterBlockEntity.MAX_CELSIUS + VesselHeat.CELSIUS_OFFSET,
                tank.getHeat().getKelvin(), 1.0e-6, "heater has no per-tick rate cap");
        new SetTestHeaterPayload(pos, 300f).apply(player);
        heater.heatNeighbours();
        assertNear(573.15, chamber.getHeat().getKelvin(), 1.0e-3, "chamber stops at the target");
        assertNear(573.15, tank.getHeat().getKelvin(), 1.0e-3, "tank stops at the target");
        new SetTestHeaterPayload(pos, 0f).apply(player);
        heater.heatNeighbours();
        assertNear(273.15, chamber.getHeat().getKelvin(), 1.0e-3, "a cold heater cools");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void testHeaterTicksByItself(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = place(helper, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        TestHeaterBlockEntity heater = place(helper, 2, 1, ModBlocks.TEST_HEATER.get());
        heater.setCelsius(50f);
        helper.succeedWhen(() -> assertNear(323.15, chamber.getHeat().getKelvin(), 1.0e-3, "chamber"));
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void heatedChamberReachesTheTargetWhileItGrows(GameTestHelper helper) {
        TestHeaterBlockEntity heater = placeAt(helper, new BlockPos(2, 1, 2), ModBlocks.TEST_HEATER.get());
        heater.setCelsius(100f);
        placeAt(helper, new BlockPos(2, 2, 2), ModBlocks.REACTION_CHAMBER.get());
        BlockPos[] added = {new BlockPos(1, 2, 2), new BlockPos(2, 2, 1), new BlockPos(1, 2, 1),
                new BlockPos(1, 3, 1), new BlockPos(2, 3, 1), new BlockPos(1, 3, 2), new BlockPos(2, 3, 2)};
        var sequence = helper.startSequence().thenIdle(15);
        for (BlockPos pos : added)
            sequence = sequence.thenExecute(() -> helper.setBlock(pos, ModBlocks.REACTION_CHAMBER.get())).thenIdle(5);
        sequence.thenIdle(90).thenExecute(() -> {
            ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(2, 2, 2));
            assertEquals(8, chamber.getControllerBE().getVolumeDm3() / 50, "chamber size");
            assertNear(373.15, chamber.getHeat().getKelvin(), 2.0, "temperature");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void playersGetTheTemperatureAfterItMixed(GameTestHelper helper) {
        for (int kind = 0; kind < 2; kind++) {
            VesselHeat heat = new VesselHeat(() -> {
            }, () -> 0.0);
            long time = 100L;
            for (int i = 0; i < 100; i++, time++) {
                heat.setKelvin(373.15);
                heat.tick(time, BlockPos.ZERO, 1, 1);
            }
            if (kind == 0)
                heat.joinBlock(AMBIENT);
            else
                heat.receive(10.0, AMBIENT);
            boolean sent = false;
            for (int i = 0; i < 40; i++, time++) {
                heat.setKelvin(373.15);
                sent |= heat.tick(time, BlockPos.ZERO, 1, 1);
            }
            if (!sent)
                throw new GameTestAssertException("The restored temperature was never sent");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasAndVesselShareTheirHeat(GameTestHelper helper) {
        FluidStack nitrogen = gas(100000, 300.0);
        FluidStack helium = GasThermal.withTemperature(new FluidStack(ModFluids.HELIUM_GAS.get(), 50000), 900.0);
        VesselHeat heat = new VesselHeat(() -> {
        }, () -> 0.0);
        heat.setKelvin(600.0);
        double nitrogenCapacity = VesselHeat.gasCapacityOf(nitrogen);
        double heliumCapacity = VesselHeat.gasCapacityOf(helium);
        double energy = 10.0 * 600.0 + nitrogenCapacity * 300.0 + heliumCapacity * 900.0;
        double finalTemperature = energy / (10.0 + nitrogenCapacity + heliumCapacity);
        for (int i = 1; i <= 200; i++) {
            heat.driveToward(heat.getKelvin(), 0.0);
            heat.tick(i * 10L, BlockPos.ZERO, 1, 1, nitrogen, helium);
            if (i == 1 && (GasThermal.getTemperatureK(nitrogen) <= 300.0
                    || GasThermal.getTemperatureK(nitrogen) >= finalTemperature))
                throw new GameTestAssertException("The gas should follow slowly, got " + GasThermal.getTemperatureK(nitrogen));
            assertNear(energy, 10.0 * heat.getKelvin() + nitrogenCapacity * GasThermal.getTemperatureK(nitrogen)
                    + heliumCapacity * GasThermal.getTemperatureK(helium), 1.0e-6, "total heat");
        }
        for (double kelvin : new double[]{heat.getKelvin(), GasThermal.getTemperatureK(nitrogen),
                GasThermal.getTemperatureK(helium)})
            assertNear(finalTemperature, kelvin, 0.01, "shared temperature");
        boolean sent = false;
        for (int i = 201; i <= 4000; i++)
            sent = heat.tick(i * 10L, BlockPos.ZERO, 1, 1, nitrogen, helium);
        if (sent || GasThermal.hasTemperature(nitrogen) || GasThermal.hasTemperature(helium))
            throw new GameTestAssertException("Cooled gas should be plain gas again");
        assertNear(AMBIENT, heat.getKelvin(), 0.0, "settled vessel");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void blazeBurnersHeatEveryVessel(GameTestHelper helper) {
        Block[] blocks = {ModBlocks.GAS_TANK.get(), ModBlocks.REACTION_CHAMBER.get(), ModBlocks.CENTRIFUGE_CYLINDER.get()};
        List<BlockEntity> vessels = new ArrayList<>();
        double[] heated = new double[blocks.length];
        for (int i = 0; i < blocks.length; i++) {
            BlockEntity vessel = place(helper, 1 + 2 * i, 1, blocks[i]);
            IFluidHandler handler = vessel instanceof CentrifugeCylinderBlockEntity cylinder
                    ? cylinder.getGasHandler() : handler(vessel);
            handler.fill(gas(1000, AMBIENT), IFluidHandler.FluidAction.EXECUTE);
            vessels.add(vessel);
        }
        helper.startSequence().thenIdle(25).thenExecute(() -> {
            for (int i = 0; i < blocks.length; i++) {
                BlockPos pos = helper.absolutePos(new BlockPos(1 + 2 * i, 1, 2));
                helper.getLevel().setBlockAndUpdate(pos, BuiltInRegistries.BLOCK.get(
                                ResourceLocation.fromNamespaceAndPath("create", "blaze_burner")).defaultBlockState()
                        .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
                BlazeBurnerBlock.tryInsert(helper.getLevel().getBlockState(pos), helper.getLevel(), pos,
                        new ItemStack(Items.COAL), false, false, false);
            }
        }).thenIdle(150).thenExecute(() -> {
            for (int i = 0; i < vessels.size(); i++) {
                BlockEntity vessel = vessels.get(i);
                heated[i] = heat(vessel).getKelvin();
                if (heated[i] <= 383.15)
                    throw new GameTestAssertException("A kindled burner stopped at its former temperature");
                FluidStack held = vessel instanceof CentrifugeCylinderBlockEntity cylinder ? cylinder.getGas()
                        : handler(vessel).getFluidInTank(0);
                if (vessel instanceof CentrifugeCylinderBlockEntity)
                    assertNear(AMBIENT, GasThermal.getTemperatureK(held), 0.0,
                            "centrifuge preserves the gas temperature while its casing is heated");
                else
                    assertNear(heated[i], GasThermal.getTemperatureK(held), 12.0, "gas over a burner");
            }
            for (int i = 0; i < blocks.length; i++)
                helper.setBlock(1 + 2 * i, 1, 2, Blocks.AIR);
        }).thenIdle(60).thenExecute(() -> {
            for (int i = 0; i < vessels.size(); i++) {
                if (heat(vessels.get(i)).getKelvin() > heated[i] - 1.0)
                    throw new GameTestAssertException("Still heated without a burner");
            }
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void burnersKeepHeatingPastTheirFormerTargets(GameTestHelper helper) {
        double kelvin = AMBIENT;
        for (int i = 0; i < 100; i++)
            kelvin = new BurnerHeat(1, 1, 0).warm(kelvin, 10.0, 10);
        assertNear(AMBIENT + 3000.0, kelvin, 1.0e-9, "both burners add power without a temperature cap");
        assertNear(AMBIENT + 40.0, new BurnerHeat(0, 0, 1).warm(AMBIENT, 10.0, 10), 1.0e-9, "power of one burner");
        assertNear(940.0, new BurnerHeat(0, 0, 1).warm(900.0, 10.0, 10), 0.0,
                "a nuclear burner also heats a hot vessel");
        assertNear(AMBIENT + 20.0, new BurnerHeat(0, 0, 1).warm(AMBIENT, 10.0, 10, 0.5),
                1.0e-9, "thermal conductivity scales heating");
        assertNear(20040.0, new BurnerHeat(0, 0, 1).warm(20000.0, 10.0, 10), 0.0,
                "burners continue above the former temperature ceiling");
        VesselHeat uncapped = new VesselHeat(() -> {
        }, () -> 0.0);
        uncapped.setKelvin(20000.0);
        assertNear(20000.0, uncapped.getKelvin(), 0.0, "vessel temperature ceiling");
        FluidStack hotGas = GasThermal.withTemperature(
                new FluidStack(ModFluids.NITROGEN_GAS.get(), 1000), 20000.0);
        assertNear(20000.0, GasThermal.getTemperatureK(hotGas), 0.0, "gas temperature ceiling");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gibbsEnergyStopsHotSulfurTrioxide(GameTestHelper helper) {
        ReactionChamberRecipe recipe = ReactionChamberRecipes.getRecipes().stream()
                .filter(candidate -> candidate.getId().getPath().equals("sulfur_trioxide")).findFirst().orElseThrow();
        FluidStack[] gases = {new FluidStack(ModFluids.SULFUR_DIOXIDE_GAS.get(), 50000),
                new FluidStack(ModFluids.OXYGEN_GAS.get(), 25000), new FluidStack(ModFluids.SULFUR_TRIOXIDE_GAS.get(), 50000)};
        if (ReactionThermodynamics.forwardFactor(recipe, gases, 50000, 500.0) < 0.9)
            throw new GameTestAssertException("Should run when warm");
        assertNear(0.0, ReactionThermodynamics.forwardFactor(recipe, gases, 50000, 1500.0), 0.0, "too hot");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void creativeTankStaysAmbient(GameTestHelper helper) {
        GasTankBlockEntity tank = place(helper, 1, 1, ModBlocks.CREATIVE_GAS_TANK.get());
        tank.getHeat().setKelvin(900.0);
        assertNear(AMBIENT, tank.getHeat().getKelvin(), 0.0, "creative tank");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gogglesShowTheTemperature(GameTestHelper helper) {
        GasTankBlockEntity tank = place(helper, 1, 1, ModBlocks.GAS_TANK.get());
        ReactionChamberBlockEntity chamber = place(helper, 3, 1, ModBlocks.REACTION_CHAMBER.get());
        chamber.getHeat().setKelvin(573.15);
        assertTooltip(chamber, "300");
        fillTank(tank, ModFluids.NITROGEN_GAS.get(), 1000);
        assertTooltip(tank, "25");
        tank.getHeat().setKelvin(573.15);
        assertTooltip(tank, "300");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void recipesSurviveTheTripToTheClient(GameTestHelper helper) {
        List<ReactionChamberRecipe> before = ReactionChamberRecipes.getRecipes();
        assertEquals(17, before.size(), "recipes on the server");
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
                helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
        ReactionRecipesPayload.STREAM_CODEC.encode(buffer, new ReactionRecipesPayload(ReactionChamberRecipes.getSources()));
        if (buffer.readableBytes() > 1048576)
            throw new GameTestAssertException("Too large for one packet: " + buffer.readableBytes());
        ReactionRecipesPayload received = ReactionRecipesPayload.STREAM_CODEC.decode(buffer);
        try {
            ReactionChamberRecipes.receive(Map.of());
            assertEquals(0, ReactionChamberRecipes.getRecipes().size(), "an empty list replaces the old one");
        } finally {
            ReactionChamberRecipes.receive(received.recipes());
        }
        List<ReactionChamberRecipe> after = ReactionChamberRecipes.getRecipes();
        assertEquals(before.size(), after.size(), "recipes on the client");
        for (int i = 0; i < before.size(); i++) {
            if (!before.get(i).getId().equals(after.get(i).getId()))
                throw new GameTestAssertException("Order changed at " + before.get(i).getId());
            assertNear(before.get(i).getActivationEnergyKj(), after.get(i).getActivationEnergyKj(), 0.0, "Ea");
            assertNear(before.get(i).getReactionEnthalpyKjPerBatch(), after.get(i).getReactionEnthalpyKjPerBatch(), 0.0, "enthalpy");
            assertNear(before.get(i).getReactionEntropyJPerBatchK(), after.get(i).getReactionEntropyJPerBatchK(), 0.0, "entropy");
            assertEquals(before.get(i).getFluidInputs().size(), after.get(i).getFluidInputs().size(), "inputs");
        }
        helper.succeed();
    }

    private static void assertTooltip(BlockEntity vessel, String degrees) {
        List<Component> lines = new ArrayList<>();
        ((IHaveGoggleInformation) vessel).addToGoggleTooltip(lines, false);
        for (Component line : lines) {
            if (line.getContents() instanceof TranslatableContents text
                    && text.getKey().equals("create_nuclear_power.temperature")
                    && degrees.equals(text.getArgs()[0]))
                return;
        }
        throw new GameTestAssertException("No temperature of " + degrees + " in " + lines);
    }

    private static FluidStack gas(int amount, double kelvin) {
        return GasThermal.withTemperature(new FluidStack(ModFluids.NITROGEN_GAS.get(), amount), kelvin);
    }

    private static void setGas(GasTankBlockEntity tank, double kelvin) {
        GasThermal.setTemperatureK(tank.getTankInventory().getFluid(), kelvin);
        tank.updateGasState();
    }

    private static double gasKelvin(GasTankBlockEntity tank) {
        return GasThermal.getTemperatureK(tank.getTankInventory().getFluid());
    }

    private static ReactionChamberRecipe recipe(double activationEnergyKj) {
        return new ReactionChamberRecipe(ResourceLocation.fromNamespaceAndPath(
                CreateNuclearPower.MOD_ID, "gametest_heat"), List.of(),
                List.of(new ReactionChamberRecipe.FluidInput(new FluidStack(Fluids.WATER, 1000), 1f)),
                List.of(new FluidStack(Fluids.LAVA, 1000)), List.of(), 20, activationEnergyKj);
    }

    private static VesselHeat heat(BlockEntity vessel) {
        return ((HeatVessel) vessel).getHeat();
    }

    private static IFluidHandler handler(BlockEntity vessel) {
        return vessel instanceof ReactionChamberBlockEntity chamber ? chamber.getGasHandler()
                : ((GasTankBlockEntity) ((GasTankBlockEntity) vessel).getControllerBE()).getTankInventory();
    }

    private static <T extends BlockEntity> T place(GameTestHelper helper, int x, int z, Block block) {
        return placeAt(helper, new BlockPos(x, 1, z), block);
    }

    private static <T extends BlockEntity> T placeAt(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos);
    }

    private static void placePipe(GameTestHelper helper) {
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(2, 1, 1)),
                ModBlocks.GAS_PIPE.get().defaultBlockState()
                        .setValue(PipeBlock.WEST, true).setValue(PipeBlock.EAST, true));
    }

    private static int fill(IFluidHandler handler, Fluid fluid, int amount) {
        return handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
    }

    private static void fillTank(GasTankBlockEntity tank, Fluid fluid, int amount) {
        int left = amount - fill(tank.getTankInventory(), fluid, amount);
        if (left > 0)
            left -= fill(tank.getTankInventory(), fluid, left);
        assertEquals(0, left, "gas that did not fit in the tank");
    }

    private static int amount(ReactionChamberBlockEntity chamber, Fluid fluid) {
        int total = 0;
        for (FluidStack stack : chamber.getFluidContents()) {
            if (stack.getFluid() == fluid)
                total += stack.getAmount();
        }
        return total;
    }

    private static void assertEquals(long expected, long actual, String what) {
        if (expected != actual)
            throw new GameTestAssertException(what + ": expected " + expected + " but got " + actual);
    }

    private static void assertNear(double expected, double actual, double tolerance, String what) {
        if (!(Math.abs(expected - actual) <= tolerance))
            throw new GameTestAssertException(what + ": expected " + expected + " but got " + actual);
    }
}
