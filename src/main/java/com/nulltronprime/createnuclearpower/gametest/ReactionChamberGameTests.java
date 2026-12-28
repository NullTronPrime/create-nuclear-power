package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipe;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import com.nulltronprime.createnuclearpower.reaction.ReactionKinetics;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
import com.nulltronprime.createnuclearpower.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@GameTestHolder(CreateNuclearPower.MOD_ID)
@PrefixGameTestTemplate(false)
public class ReactionChamberGameTests {

    private static final Field RECIPES_FIELD;
    private static final Field ACTIVE_FIELD;
    private static final Field SYNCED_RATES_FIELD;
    private static final Method TICK_METHOD;
    private static final Method REFRESH_RATES_METHOD;

    static {
        try {
            RECIPES_FIELD = ReactionChamberRecipes.class.getDeclaredField("recipes");
            RECIPES_FIELD.setAccessible(true);
            ACTIVE_FIELD = ReactionChamberBlockEntity.class.getDeclaredField("activeReactions");
            ACTIVE_FIELD.setAccessible(true);
            SYNCED_RATES_FIELD = ReactionChamberBlockEntity.class.getDeclaredField("syncedRates");
            SYNCED_RATES_FIELD.setAccessible(true);
            TICK_METHOD = ReactionChamberBlockEntity.class.getDeclaredMethod("tickReactions");
            TICK_METHOD.setAccessible(true);
            REFRESH_RATES_METHOD = ReactionChamberBlockEntity.class.getDeclaredMethod("refreshRates");
            REFRESH_RATES_METHOD.setAccessible(true);
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void continuousFluidReaction(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        ResourceLocation id = id("gametest_continuous");
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id, List.of(),
                List.of(new ReactionChamberRecipe.FluidInput(new FluidStack(Fluids.WATER, 1000), 0f)),
                List.of(new FluidStack(Fluids.LAVA, 1000)), List.of(), 20);
        List<ReactionChamberRecipe> previous = swapRecipes(List.of(recipe));
        try {
            fill(chamber, Fluids.WATER, 1000);
            tick(chamber);
            assertEquals(950, fluidAmount(chamber, Fluids.WATER), "water after 1 tick");
            assertEquals(50, fluidAmount(chamber, Fluids.LAVA), "lava after 1 tick");
            assertNear(0.05, extent(chamber, id), 1.0e-6, "extent after 1 tick");
            for (int i = 1; i < 10; i++)
                tick(chamber);
            assertEquals(500, fluidAmount(chamber, Fluids.WATER), "water after 10 ticks");
            assertEquals(500, fluidAmount(chamber, Fluids.LAVA), "lava after 10 ticks");
            assertNear(0.5, extent(chamber, id), 1.0e-6, "extent after 10 ticks");
            assertEquals(1, activeReactions(chamber).size(), "active reactions after 10 ticks");
            assertRate(chamber, 0.05, 1L);
            for (int i = 10; i < 20; i++)
                tick(chamber);
            assertEquals(0, fluidAmount(chamber, Fluids.WATER), "water after 20 ticks");
            assertEquals(1000, fluidAmount(chamber, Fluids.LAVA), "lava after 20 ticks");
            assertEquals(0, activeReactions(chamber).size(), "active reactions after 20 ticks");
            tick(chamber);
            assertEquals(1000, fluidAmount(chamber, Fluids.LAVA), "lava after extra tick");
            helper.succeed();
        } finally {
            swapRecipes(previous);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void fractionalAccumulation(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        ResourceLocation id = id("gametest_fractional");
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id, List.of(),
                List.of(new ReactionChamberRecipe.FluidInput(new FluidStack(Fluids.WATER, 333), 0f)),
                List.of(new FluidStack(Fluids.LAVA, 1000)), List.of(), 100);
        List<ReactionChamberRecipe> previous = swapRecipes(List.of(recipe));
        try {
            fill(chamber, Fluids.WATER, 333);
            tick(chamber);
            assertEquals(330, fluidAmount(chamber, Fluids.WATER), "water after 1 tick");
            assertEquals(10, fluidAmount(chamber, Fluids.LAVA), "lava after 1 tick");
            for (int i = 1; i < 49; i++)
                tick(chamber);
            assertEquals(170, fluidAmount(chamber, Fluids.WATER), "water after 49 ticks");
            assertEquals(490, fluidAmount(chamber, Fluids.LAVA), "lava after 49 ticks");
            tick(chamber);
            assertEquals(167, fluidAmount(chamber, Fluids.WATER), "water after 50 ticks");
            assertEquals(500, fluidAmount(chamber, Fluids.LAVA), "lava after 50 ticks");
            assertRate(chamber, 0.01, 3L);
            for (int i = 50; i < 100; i++)
                tick(chamber);
            assertEquals(0, fluidAmount(chamber, Fluids.WATER), "water after 100 ticks");
            assertEquals(1000, fluidAmount(chamber, Fluids.LAVA), "lava after 100 ticks");
            assertEquals(0, activeReactions(chamber).size(), "active reactions after 100 ticks");
            helper.succeed();
        } finally {
            swapRecipes(previous);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void multiSlotSolidReaction(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        ResourceLocation id = id("gametest_solids");
        Item dust = ModItems.CALCIUM_FLUORIDE_DUST.get();
        Item product = ModItems.URANIUM_DIOXIDE_POWDER.get();
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id,
                List.of(new ReactionChamberRecipe.ItemInput(Ingredient.of(dust), 64, 0f)),
                List.of(), List.of(), List.of(new ItemStack(product, 64)), 20);
        List<ReactionChamberRecipe> previous = swapRecipes(List.of(recipe));
        try {
            ItemStackHandler items = chamber.getItemHandler();
            items.setStackInSlot(0, new ItemStack(dust, 64));
            items.setStackInSlot(1, new ItemStack(dust, 64));
            assertEquals(1, chamber.getMergedSolids().size(), "merged solid types");
            assertEquals(128, chamber.getMergedSolids().get(0).getCount(), "merged solid count");
            for (int i = 1; i <= 10; i++)
                tick(chamber);
            assertEquals(96, itemAmount(chamber, dust), "dust after 10 ticks");
            assertEquals(32, itemAmount(chamber, product), "product after 10 ticks");
            assertNear(0.5, extent(chamber, id), 1.0e-6, "extent after 10 ticks");
            for (int i = 11; i <= 20; i++)
                tick(chamber);
            assertEquals(64, itemAmount(chamber, dust), "dust after 20 ticks");
            assertEquals(64, itemAmount(chamber, product), "product after 20 ticks");
            for (int i = 21; i <= 40; i++)
                tick(chamber);
            assertEquals(0, itemAmount(chamber, dust), "dust after 40 ticks");
            assertEquals(128, itemAmount(chamber, product), "product after 40 ticks");
            assertEquals(0, activeReactions(chamber).size(), "active reactions after 40 ticks");
            helper.succeed();
        } finally {
            swapRecipes(previous);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void boundedConcentrationKinetics(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        ResourceLocation id = id("gametest_order");
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id, List.of(),
                List.of(new ReactionChamberRecipe.FluidInput(new FluidStack(Fluids.WATER, 1000), 1f)),
                List.of(new FluidStack(Fluids.LAVA, 1000)), List.of(), 20);
        List<ReactionChamberRecipe> previous = swapRecipes(List.of(recipe));
        try {
            fill(chamber, Fluids.WATER, 2000);
            tick(chamber);
            assertEquals(1900, fluidAmount(chamber, Fluids.WATER), "water after 1 tick");
            assertEquals(100, fluidAmount(chamber, Fluids.LAVA), "lava after 1 tick");
            assertNear(0.1, extent(chamber, id), 1.0e-6, "extent after 1 tick");
            assertRateOnly(chamber, 0.095);
            tick(chamber);
            assertEquals(1805, fluidAmount(chamber, Fluids.WATER), "water after 2 ticks");
            assertEquals(195, fluidAmount(chamber, Fluids.LAVA), "lava after 2 ticks");
            assertNear(0.195, extent(chamber, id), 1.0e-6, "extent after 2 ticks");
            assertRateOnly(chamber, 0.09025);
            helper.succeed();
        } finally {
            swapRecipes(previous);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void cappedConcentrationKinetics(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        ResourceLocation id = id("gametest_cap");
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id, List.of(),
                List.of(new ReactionChamberRecipe.FluidInput(new FluidStack(Fluids.WATER, 1000), 1f)),
                List.of(new FluidStack(Fluids.LAVA, 1000)), List.of(), 20);
        List<ReactionChamberRecipe> previous = swapRecipes(List.of(recipe));
        try {
            fill(chamber, Fluids.WATER, 20000);
            tick(chamber);
            assertEquals(19800, fluidAmount(chamber, Fluids.WATER), "water after 1 tick");
            assertEquals(200, fluidAmount(chamber, Fluids.LAVA), "lava after 1 tick");
            assertNear(0.2, extent(chamber, id), 1.0e-6, "capped extent after 1 tick");
            assertRateOnly(chamber, 0.2);
            tick(chamber);
            assertEquals(19600, fluidAmount(chamber, Fluids.WATER), "water after 2 ticks");
            assertEquals(400, fluidAmount(chamber, Fluids.LAVA), "lava after 2 ticks");
            assertRateOnly(chamber, 0.2);
            helper.succeed();
        } finally {
            swapRecipes(previous);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void jeiWhatIfKinetics(GameTestHelper helper) {
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id("gametest_whatif"), List.of(),
                List.of(new ReactionChamberRecipe.FluidInput(
                        new FluidStack(ModFluids.OXYGEN_GAS.get(), 1000), 2f)),
                List.of(new FluidStack(Fluids.WATER, 1000)), List.of(), 20, 50.0);
        double referenceRate = ReactionKinetics.hypotheticalRate(recipe,
                ReactionKinetics.REFERENCE_TEMPERATURE_K, ReactionKinetics.REFERENCE_PRESSURE_KPA);
        assertNear(0.05, referenceRate, 1.0e-9, "reference rate");
        double doublePressureRate = ReactionKinetics.hypotheticalRate(recipe,
                ReactionKinetics.REFERENCE_TEMPERATURE_K, ReactionKinetics.REFERENCE_PRESSURE_KPA * 2.0);
        assertNear(0.2, doublePressureRate, 1.0e-9, "double-pressure rate");
        double excessPressureRate = ReactionKinetics.hypotheticalRate(recipe,
                ReactionKinetics.REFERENCE_TEMPERATURE_K, ReactionKinetics.REFERENCE_PRESSURE_KPA * 10.0);
        assertNear(5.0, excessPressureRate, 1.0e-9, "uncapped gas pressure rate");
        double heatedRate = ReactionKinetics.hypotheticalRate(recipe, 400.0,
                ReactionKinetics.REFERENCE_PRESSURE_KPA);
        double expectedHeated = 0.05 * Math.exp(-50000.0 / 8.314462618
                * (1.0 / 400.0 - 1.0 / ReactionKinetics.REFERENCE_TEMPERATURE_K));
        assertNear(expectedHeated, heatedRate, 1.0e-9, "heated rate");
        ReactionChamberRecipe nitrogenDioxide = ReactionChamberRecipes.getRecipes().stream()
                .filter(candidate -> candidate.getId().getPath().equals("nitrogen_dioxide"))
                .findFirst().orElseThrow();
        double coolRate = ReactionKinetics.hypotheticalRate(nitrogenDioxide,
                ReactionKinetics.REFERENCE_TEMPERATURE_K, ReactionKinetics.REFERENCE_PRESSURE_KPA);
        double warmRate = ReactionKinetics.hypotheticalRate(nitrogenDioxide, 400.0,
                ReactionKinetics.REFERENCE_PRESSURE_KPA);
        if (warmRate >= coolRate)
            throw new AssertionError("Negative activation energy should lower the NO oxidation rate on heating");
        ReactionChamberRecipe gasProduct = new ReactionChamberRecipe(id("gametest_gas_product"), List.of(),
                List.of(), List.of(new FluidStack(ModFluids.NITROGEN_GAS.get(), 1000)), List.of(), 20);
        assertNear(0.05, ReactionKinetics.hypotheticalRate(gasProduct,
                ReactionKinetics.REFERENCE_TEMPERATURE_K, ReactionKinetics.REFERENCE_PRESSURE_KPA),
                1.0e-9, "gas-product reference rate");
        assertNear(0.05, ReactionKinetics.hypotheticalRate(gasProduct,
                ReactionKinetics.REFERENCE_TEMPERATURE_K, ReactionKinetics.REFERENCE_PRESSURE_KPA * 2.0),
                1.0e-9, "gas-product pressure should not affect the rate");
        assertNear(0.0, ReactionKinetics.pressureOrder(gasProduct), 1.0e-9, "gas-product pressure order");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void gasHeadspaceAffectsRate(GameTestHelper helper) {
        Item dummy = ModItems.URANIUM_TRIOXIDE_POWDER.get();
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id("gametest_gas_pressure"),
                List.of(),
                List.of(new ReactionChamberRecipe.FluidInput(
                        new FluidStack(ModFluids.NITROGEN_GAS.get(), 1000), 1f)),
                List.of(new FluidStack(ModFluids.OXYGEN_GAS.get(), 500)), List.of(), 20);
        List<ReactionChamberRecipe> previous = swapRecipes(List.of(recipe));
        try {
            ReactionChamberBlockEntity small = placeChamber(helper);
            helper.setBlock(3, 1, 1, ModBlocks.REACTION_CHAMBER.get());
            ReactionChamberBlockEntity loaded = helper.getBlockEntity(new BlockPos(3, 1, 1));
            fill(small, ModFluids.NITROGEN_GAS.get(), 1000);
            fill(loaded, ModFluids.NITROGEN_GAS.get(), 1000);
            loaded.getItemHandler().setStackInSlot(0, new ItemStack(dummy, 100));
            tick(small);
            tick(loaded);
            assertEquals(950, fluidAmount(small, ModFluids.NITROGEN_GAS.get()), "small chamber gas after 1 tick");
            assertEquals(938, fluidAmount(loaded, ModFluids.NITROGEN_GAS.get()), "loaded chamber gas after 1 tick");
            assertRateOnly(small, 0.05 * 0.95);
            assertRateOnly(loaded, 0.05 * 0.938 * 50000.0 / 40000.0);
            if (rateValue(rateInfo(small)) >= rateValue(rateInfo(loaded)))
                throw new AssertionError("Reduced gas headspace should increase the reaction rate");
            helper.succeed();
        } finally {
            swapRecipes(previous);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void solidVolumeDisplacement(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        fill(chamber, ModFluids.NITROGEN_GAS.get(), 5000);
        fill(chamber, Fluids.WATER, 10000);
        float initialPressure = chamber.getPressure();
        Item dust = ModItems.CALCIUM_FLUORIDE_DUST.get();
        ItemStackHandler items = chamber.getItemHandler();
        for (int slot = 0; slot < ReactionChamberBlockEntity.ITEM_INPUT_SLOTS; slot++)
            items.insertItem(slot, new ItemStack(dust, 64), false);
        assertEquals(391, chamber.getSolidItemCount(), "solid item count at the 6 kPa limit");
        assertEquals(391, chamber.getMergedSolids().get(0).getCount(), "merged solid count");
        assertEquals(39100, chamber.getSolidVolumeMb(), "solid volume");
        assertEquals(10900, chamber.getFluidCapacityMb(), "fluid capacity after solids");
        assertEquals(900, chamber.getGasHeadspaceMb(), "gas headspace after solids and liquids");
        assertNear(5000.0 / 900.0, chamber.getPressure(), 1.0e-5, "pressure after displacement");
        assertNear(chamber.getMaxPressure(), chamber.getPressure(), 0.5, "pressure stays within the tank limit");
        if (chamber.getPressure() <= initialPressure)
            throw new AssertionError("Solids and liquids should reduce gas headspace and raise pressure");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void oversizedSolidStackPersists(GameTestHelper helper) {
        Item dust = ModItems.CALCIUM_FLUORIDE_DUST.get();
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        ItemStack remainder = chamber.getItemHandler().insertItem(0, new ItemStack(dust, 200), false);
        if (!remainder.isEmpty())
            throw new AssertionError("Chamber should accept a 200-item stack");
        assertEquals(200, chamber.getItemHandler().getStackInSlot(0).getCount(), "input stack count");
        CompoundTag saved = new CompoundTag();
        chamber.saveAdditional(saved, helper.getLevel().registryAccess());
        helper.setBlock(3, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        ReactionChamberBlockEntity loaded = helper.getBlockEntity(new BlockPos(3, 1, 1));
        loaded.loadWithComponents(saved, helper.getLevel().registryAccess());
        assertEquals(200, loaded.getSolidItemCount(), "loaded solid count");
        assertEquals(200, loaded.getItemHandler().getStackInSlot(0).getCount(), "loaded stack count");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void rightClickMultiblockWithExistingSolid(GameTestHelper helper) {
        for (int x = 0; x < 2; x++)
            for (int y = 0; y < 3; y++)
                for (int z = 0; z < 2; z++)
                    helper.setBlock(x, y, z, ModBlocks.REACTION_CHAMBER.get());
        ReactionChamberBlockEntity bottom = helper.getBlockEntity(new BlockPos(0, 0, 0));
        bottom.updateConnectivity();
        ReactionChamberBlockEntity chamber = helper.getBlockEntity(new BlockPos(0, 0, 0));
        assertEquals(600, chamber.getVolumeDm3(), "multiblock volume");
        Item trioxide = ModItems.URANIUM_TRIOXIDE_POWDER.get();
        chamber.getItemHandler().setStackInSlot(0, new ItemStack(trioxide, 1152));
        FakePlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        BlockPos[] targets = {new BlockPos(0, 0, 0), new BlockPos(1, 2, 1)};
        int expected = 1152;
        for (BlockPos relative : targets) {
            BlockPos absolute = helper.absolutePos(relative);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(trioxide, 64));
            ItemInteractionResult result = helper.getBlockState(relative).useItemOn(
                    player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player,
                    InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(absolute),
                            net.minecraft.core.Direction.UP, absolute, false));
            if (!result.consumesAction())
                throw new AssertionError("Right-click failed at " + relative + ": " + result);
            expected += 64;
            assertEquals(expected, itemAmount(chamber, trioxide), "trioxide after right-click at " + relative);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void rightClickInsertsSolidWithExistingSolid(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = placeChamber(helper);
        Item dust = ModItems.CALCIUM_FLUORIDE_DUST.get();
        Item trioxide = ModItems.URANIUM_TRIOXIDE_POWDER.get();
        ReactionChamberRecipe recipe = new ReactionChamberRecipe(id("gametest_right_click"),
                List.of(new ReactionChamberRecipe.ItemInput(Ingredient.of(dust), 1, 0f),
                        new ReactionChamberRecipe.ItemInput(Ingredient.of(trioxide), 1, 0f)),
                List.of(), List.of(), List.of(), 20);
        List<ReactionChamberRecipe> previous = swapRecipes(List.of(recipe));
        try {
            chamber.getItemHandler().setStackInSlot(0, new ItemStack(dust, 160));
            if (!ReactionChamberRecipes.isItemInput(new ItemStack(trioxide)))
                throw new AssertionError("Test recipe does not accept the second solid as an input");
            ItemStack simulated = chamber.getItemHandler().insertItem(1, new ItemStack(trioxide, 64), true);
            if (!simulated.isEmpty())
                throw new AssertionError("Input handler rejected the second solid: " + simulated.getCount()
                        + " x " + simulated.getItem());
            FakePlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
            BlockPos pos = new BlockPos(1, 1, 1);
            BlockPos absolutePos = helper.absolutePos(pos);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolutePos),
                    net.minecraft.core.Direction.UP, absolutePos, false);

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(trioxide, 64));
            ItemInteractionResult different = helper.getBlockState(pos).useItemOn(
                    player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player,
                    InteractionHand.MAIN_HAND, hit);
            if (!different.consumesAction())
                throw new AssertionError("Right-clicking a second solid was not accepted: " + different);
            assertEquals(160, itemAmount(chamber, dust), "existing dust after second solid");
            assertEquals(64, itemAmount(chamber, trioxide), "second solid after right-click");
            assertEquals(0, player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), "held stack after right-click");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(trioxide, 64));
            ItemInteractionResult same = helper.getBlockState(pos).useItemOn(
                    player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player,
                    InteractionHand.MAIN_HAND, hit);
            if (!same.consumesAction())
                throw new AssertionError("Right-clicking the same solid again was not accepted: " + same);
            assertEquals(128, itemAmount(chamber, trioxide), "same solid after second right-click");
            assertEquals(0, player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), "held stack after second right-click");

            fill(chamber, ModFluids.NITROGEN_GAS.get(), 80000);
            assertNear(80000.0 / 21200.0, chamber.getPressure(), 1.0e-5, "initial compression pressure");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(trioxide, 64));
            ItemInteractionResult compressed = helper.getBlockState(pos).useItemOn(
                    player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player,
                    InteractionHand.MAIN_HAND, hit);
            if (!compressed.consumesAction())
                throw new AssertionError("Right-click should be accepted while gas can still compress");
            assertEquals(192, itemAmount(chamber, trioxide), "trioxide after compressing gas");
            assertEquals(80000, fluidAmount(chamber, ModFluids.NITROGEN_GAS.get()), "gas amount after compression");
            assertNear(80000.0 / 14800.0, chamber.getPressure(), 1.0e-5, "pressure after compressing gas");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(trioxide, 64));
            ItemInteractionResult partial = helper.getBlockState(pos).useItemOn(
                    player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player,
                    InteractionHand.MAIN_HAND, hit);
            if (!partial.consumesAction())
                throw new AssertionError("Right-click should insert the items that still fit under 6 kPa");
            assertEquals(206, itemAmount(chamber, trioxide), "trioxide after filling to the pressure limit");
            assertEquals(50, player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), "held stack after partial insert");
            assertNear(80000.0 / 13400.0, chamber.getPressure(), 1.0e-5, "pressure at the item-granularity limit");
            if (chamber.getPressure() > chamber.getMaxPressure())
                throw new AssertionError("Solid insertion pushed the chamber above its maximum pressure");

            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(trioxide, 64));
            ItemInteractionResult full = helper.getBlockState(pos).useItemOn(
                    player.getItemInHand(InteractionHand.MAIN_HAND), helper.getLevel(), player,
                    InteractionHand.MAIN_HAND, hit);
            if (full.consumesAction())
                throw new AssertionError("Right-click should be rejected once 6 kPa would be exceeded");
            assertEquals(206, itemAmount(chamber, trioxide), "trioxide after rejected right-click");
            assertEquals(64, player.getItemInHand(InteractionHand.MAIN_HAND).getCount(), "held stack after rejected right-click");
            helper.succeed();
        } finally {
            swapRecipes(previous);
        }
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void realRecipeSet(GameTestHelper helper) {
        List<ReactionChamberRecipe> recipes = ReactionChamberRecipes.getRecipes();
        assertEquals(17, recipes.size(), "loaded recipe count");
        Set<String> expected = Set.of(
                "nitrogen_dioxide",
                "sulfur_trioxide",
                "uranium_hexafluoride",
                "sulfuric_acid",
                "nitric_acid",
                "nitrogen_monoxide",
                "fluorine_electrolysis",
                "hydrogen_fluoride_from_fluorite",
                "uranium_dioxide",
                "uranium_tetrafluoride",
                "uranyl_nitrate",
                "uranium_trioxide",
                "water_from_hydrogen",
                "sulfur_trioxide_from_nitrogen_dioxide",
                "ammonia_synthesis",
                "nitrogen_monoxide_from_elements",
                "sulfur_dioxide_from_sulfur_trioxide");
        Map<String, Integer> timeCounts = new HashMap<>();
        for (ReactionChamberRecipe recipe : recipes) {
            String path = recipe.getId().getPath();
            if (!expected.contains(path))
                throw new AssertionError("Unexpected recipe: " + path);
            timeCounts.merge(String.valueOf(recipe.getProcessingTime()), 1, Integer::sum);
            if (recipe.getProcessingTime() < 100)
                throw new AssertionError("Recipe time is not scaled: " + path + " = " + recipe.getProcessingTime());
            if (!Double.isFinite(recipe.getActivationEnergyKj()))
                throw new AssertionError("Activation energy is missing: " + path);
            assertNear(ReactionKinetics.gasOrder(recipe), ReactionKinetics.pressureOrder(recipe), 1.0e-9,
                    "pressure order for " + path);
            assertNear(1.0 / recipe.getProcessingTime(),
                    ReactionKinetics.hypotheticalRate(recipe, ReactionKinetics.REFERENCE_TEMPERATURE_K,
                            ReactionKinetics.REFERENCE_PRESSURE_KPA),
                    1.0e-9, "reference rate for " + path);
        }
        if (!timeCounts.equals(Map.of("100", 5, "200", 7, "400", 2, "600", 3)))
            throw new AssertionError("Unexpected recipe time distribution: " + timeCounts);
        ReactionChamberRecipe nitrogenDioxide = recipes.stream()
                .filter(recipe -> recipe.getId().getPath().equals("nitrogen_dioxide"))
                .findFirst().orElseThrow();
        assertNear(2.0, nitrogenDioxide.getFluidInputs().get(0).order(), 1.0e-9, "NO order");
        assertNear(1.0, nitrogenDioxide.getFluidInputs().get(1).order(), 1.0e-9, "O2 order");
        assertNear(-4.0, nitrogenDioxide.getActivationEnergyKj(), 1.0e-9, "NO activation energy");
        assertNear(3.0, ReactionKinetics.pressureOrder(nitrogenDioxide), 1.0e-9, "NO oxidation pressure order");
        ReactionChamberRecipe uraniumTrioxide = recipes.stream()
                .filter(recipe -> recipe.getId().getPath().equals("uranium_trioxide"))
                .findFirst().orElseThrow();
        assertNear(0.0, ReactionKinetics.pressureOrder(uraniumTrioxide), 1.0e-9,
                "gas-product-only pressure order");
        helper.succeed();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, path);
    }

    private static ReactionChamberBlockEntity placeChamber(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, ModBlocks.REACTION_CHAMBER.get());
        return helper.getBlockEntity(new BlockPos(1, 1, 1));
    }

    @SuppressWarnings("unchecked")
    private static List<ReactionChamberRecipe> swapRecipes(List<ReactionChamberRecipe> recipes) {
        try {
            List<ReactionChamberRecipe> previous = (List<ReactionChamberRecipe>) RECIPES_FIELD.get(null);
            RECIPES_FIELD.set(null, List.copyOf(recipes));
            return previous;
        } catch (IllegalAccessException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void tick(ReactionChamberBlockEntity chamber) {
        try {
            TICK_METHOD.invoke(chamber);
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<ResourceLocation, Object> activeReactions(ReactionChamberBlockEntity chamber) {
        try {
            return (Map<ResourceLocation, Object>) ACTIVE_FIELD.get(chamber);
        } catch (IllegalAccessException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static double extent(ReactionChamberBlockEntity chamber, ResourceLocation id) {
        Object active = activeReactions(chamber).get(id);
        if (active == null)
            throw new AssertionError("Reaction is not active: " + id);
        try {
            Field extent = active.getClass().getDeclaredField("extent");
            extent.setAccessible(true);
            return extent.getDouble(active);
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void assertRate(ReactionChamberBlockEntity chamber, double expectedRate, long expectedEtaSeconds) {
        Object info = rateInfo(chamber);
        double actualRate = rateValue(info);
        long actualEta = etaValue(info);
        if (Math.abs(actualRate - expectedRate) > 1.0e-6)
            throw new AssertionError("Rate: expected " + expectedRate + " but got " + actualRate);
        assertEquals(expectedEtaSeconds, actualEta, "ETA seconds");
    }

    private static void assertRateOnly(ReactionChamberBlockEntity chamber, double expectedRate) {
        double actualRate = rateValue(rateInfo(chamber));
        if (Math.abs(actualRate - expectedRate) > 1.0e-6)
            throw new AssertionError("Rate: expected " + expectedRate + " but got " + actualRate);
    }

    private static Object rateInfo(ReactionChamberBlockEntity chamber) {
        try {
            REFRESH_RATES_METHOD.invoke(chamber);
            @SuppressWarnings("unchecked")
            List<Object> rates = (List<Object>) SYNCED_RATES_FIELD.get(chamber);
            if (rates.size() != 1)
                throw new AssertionError("Expected one synced rate but got " + rates.size());
            return rates.get(0);
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static double rateValue(Object info) {
        try {
            Method rate = info.getClass().getDeclaredMethod("rate");
            rate.setAccessible(true);
            return ((Number) rate.invoke(info)).doubleValue();
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static long etaValue(Object info) {
        try {
            Method eta = info.getClass().getDeclaredMethod("etaSeconds");
            eta.setAccessible(true);
            return ((Number) eta.invoke(info)).longValue();
        } catch (ReflectiveOperationException exception) {
            throw new RuntimeException(exception);
        }
    }

    private static void fill(ReactionChamberBlockEntity chamber, Fluid fluid, int amount) {
        int filled = chamber.getGasHandler().fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(amount, filled, "filled fluid amount");
    }

    private static int fluidAmount(ReactionChamberBlockEntity chamber, Fluid fluid) {
        long total = 0;
        for (FluidStack stack : chamber.getFluidContents()) {
            if (stack.getFluid() == fluid)
                total += stack.getAmount();
        }
        return (int) total;
    }

    private static int itemAmount(ReactionChamberBlockEntity chamber, Item item) {
        ItemStackHandler handler = chamber.getItemHandler();
        int total = 0;
        for (int i = 0; i < handler.getSlots(); i++) {
            ItemStack stack = handler.getStackInSlot(i);
            if (stack.is(item))
                total += stack.getCount();
        }
        return total;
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
