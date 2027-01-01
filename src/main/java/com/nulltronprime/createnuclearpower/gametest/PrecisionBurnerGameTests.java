package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CNPConfig;
import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.PrecisionBurnerBlock;
import com.nulltronprime.createnuclearpower.block.PrecisionBurnerBlockEntity;
import com.nulltronprime.createnuclearpower.heat.BurnerFuel;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.fan.EncasedFanBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(CreateNuclearPower.MOD_ID)
@PrefixGameTestTemplate(false)
public class PrecisionBurnerGameTests {

    private static final double EXACT = 1.0e-6;

    @GameTest(template = "empty", timeoutTicks = 1400)
    public static void burnerHeatsAndHoldsAsPlanned(GameTestHelper helper) {
        List<Site> sites = List.of(
                new Site(helper, 1, Items.CHARCOAL, 300, 620, 2.75),
                new Site(helper, 4, Items.COAL, 300, 320, 2.75),
                new Site(helper, 7, Items.COAL, 600, 860, 5.75));
        helper.onEachTick(() -> sites.forEach(site -> site.watch(helper.getTick())));
        helper.startSequence().thenIdle(960).thenExecute(() -> sites.forEach(Site::startHolding))
                .thenIdle(300).thenExecute(() -> sites.forEach(Site::check)).thenSucceed();
    }

    private static class Site {

        private final PrecisionBurnerBlockEntity burner;
        private final VesselHeat heat;
        private final double target;
        private final long expectedTicks;
        private final double holdingCost;
        private final double power;
        private final double stored;
        private long reachedAt = -1;
        private double heatUsed;
        private double holdingFrom;

        private Site(GameTestHelper helper, int x, Item fuel, int celsius, long expectedTicks, double holdingCost) {
            burner = burner(helper, new BlockPos(x, 1, 4), fuel, celsius);
            heat = vessel(helper, new BlockPos(x, 2, 4), ModBlocks.REACTION_CHAMBER.get());
            target = kelvin(celsius);
            power = burner.getFuel().getPower();
            stored = burner.getStoredHeat();
            this.expectedTicks = expectedTicks;
            this.holdingCost = holdingCost;
        }

        private void watch(long tick) {
            if (heat.getKelvin() > target + EXACT)
                throw new GameTestAssertException("Overshoot to " + heat.getKelvin() + " of " + target);
            if (reachedAt < 0 && heat.getKelvin() >= target - EXACT) {
                reachedAt = tick;
                heatUsed = stored - burner.getStoredHeat();
            }
        }

        private void startHolding() {
            holdingFrom = burner.getStoredHeat();
        }

        private void check() {
            assertNear(expectedTicks, reachedAt, 30, "ticks to the target");
            assertNear(target, heat.getKelvin(), EXACT, "held temperature");
            assertNear(holdingCost, (holdingFrom - burner.getStoredHeat()) / 300.0, 0.05, "holding cost");
            assertNear(power, heatUsed / reachedAt, power * 0.06, "full power while heating");
        }
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void burnerStopsAtItsLimits(GameTestHelper helper) {
        if (CNPConfig.SERVER.burnerCelsiusWithoutFan.get() != 800)
            throw new GameTestAssertException("The limit without a fan should start at 800");
        Item cake = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "blaze_cake"));
        PrecisionBurnerBlockEntity wood = burner(helper, new BlockPos(1, 1, 1), Items.OAK_LOG, 700);
        PrecisionBurnerBlockEntity coal = burner(helper, new BlockPos(3, 1, 1), Items.COAL_BLOCK, 1400);
        PrecisionBurnerBlockEntity still = burner(helper, new BlockPos(5, 1, 1), cake, 1400);
        PrecisionBurnerBlockEntity blown = burner(helper, new BlockPos(4, 3, 6), cake, 1400);
        VesselHeat overWood = vessel(helper, new BlockPos(1, 2, 1), ModBlocks.GAS_TANK.get());
        VesselHeat overCoal = vessel(helper, new BlockPos(3, 2, 1), ModBlocks.REACTION_CHAMBER.get());
        VesselHeat overStill = vessel(helper, new BlockPos(5, 2, 1), ModBlocks.REACTION_CHAMBER.get());
        VesselHeat overBlown = vessel(helper, new BlockPos(4, 4, 6), ModBlocks.REACTION_CHAMBER.get());
        overWood.setKelvin(kelvin(480));
        overCoal.setKelvin(kelvin(780));
        overStill.setKelvin(kelvin(780));
        overBlown.setKelvin(kelvin(1350));
        EncasedFanBlockEntity fan = fanBelow(helper, new BlockPos(4, 3, 6));
        helper.startSequence().thenIdle(150).thenExecute(() -> {
            assertNear(kelvin(500), overWood.getKelvin(), EXACT, "wood");
            assertNear(kelvin(800), overCoal.getKelvin(), EXACT, "coal");
            assertNear(kelvin(800), overStill.getKelvin(), EXACT, "blaze cake without a fan");
            if (fan.getAirFlowDirection() != Direction.UP)
                throw new GameTestAssertException("The fan blows " + fan.getAirFlowDirection());
            assertNear(kelvin(1400), overBlown.getKelvin(), EXACT, "blaze cake with a fan");
            setMotor(helper, new BlockPos(4, 1, 6), -32);
        }).thenIdle(60).thenExecute(() -> {
            if (fan.getAirFlowDirection() != Direction.DOWN)
                throw new GameTestAssertException("The fan should pull now");
            if (overBlown.getKelvin() > kelvin(1400) - 20.0)
                throw new GameTestAssertException("A pulling fan should not count");
            assertNear(kelvin(800), blown.getTargetKelvin(), EXACT, "limit without a pushing fan");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void noFuelOrRedstoneStopsTheBurner(GameTestHelper helper) {
        BlockPos switched = new BlockPos(1, 1, 1);
        PrecisionBurnerBlockEntity burner = burner(helper, switched, Items.COAL, 1000);
        PrecisionBurnerBlockEntity running = burner(helper, new BlockPos(4, 1, 1), Items.OAK_PLANKS, 1000);
        burner(helper, new BlockPos(7, 1, 1), null, 1000);
        running.getFuelInventory().setStackInSlot(0, new ItemStack(Items.OAK_PLANKS, 1));
        VesselHeat overSwitched = vessel(helper, switched.above(), ModBlocks.REACTION_CHAMBER.get());
        VesselHeat overRunning = vessel(helper, new BlockPos(4, 2, 1), ModBlocks.REACTION_CHAMBER.get());
        VesselHeat overEmpty = vessel(helper, new BlockPos(7, 2, 1), ModBlocks.REACTION_CHAMBER.get());
        helper.setBlock(switched.west(), Blocks.REDSTONE_BLOCK);
        double full = burner.getStoredHeat();
        helper.startSequence().thenIdle(60).thenExecute(() -> {
            assertNear(VesselHeat.AMBIENT_K, overSwitched.getKelvin(), 0.0, "switched off");
            assertNear(full, burner.getStoredHeat(), 0.0, "fuel while off");
            assertLit(helper, switched, false);
            helper.setBlock(switched.west(), Blocks.AIR);
        }).thenIdle(60).thenExecute(() -> {
            if (overSwitched.getKelvin() < VesselHeat.AMBIENT_K + 40.0)
                throw new GameTestAssertException("The burner did not start again");
            assertLit(helper, switched, true);
            helper.setBlock(switched.west(), Blocks.REDSTONE_BLOCK);
        }).thenIdle(230).thenExecute(() -> {
            assertLit(helper, switched, false);
            assertLit(helper, new BlockPos(4, 1, 1), false);
            assertNear(0.0, running.getStoredHeat(), 0.0, "one plank is used up");
            double peak = VesselHeat.AMBIENT_K + 1800.0 / 10.0;
            if (overRunning.getKelvin() < VesselHeat.AMBIENT_K + 20.0 || overRunning.getKelvin() > peak)
                throw new GameTestAssertException("One plank gave " + overRunning.getKelvin());
            assertNear(VesselHeat.AMBIENT_K, overEmpty.getKelvin(), 0.0, "no fuel");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void burnerIsSavedAndShowsItsFuel(GameTestHelper helper) {
        PrecisionBurnerBlockEntity burner = burner(helper, new BlockPos(1, 1, 1), Items.COAL, 425);
        vessel(helper, new BlockPos(1, 2, 1), ModBlocks.REACTION_CHAMBER.get());
        helper.startSequence().thenIdle(60).thenExecute(() -> {
            CompoundTag saved = burner.saveWithoutMetadata(helper.getLevel().registryAccess());
            PrecisionBurnerBlockEntity loaded = burner(helper, new BlockPos(4, 1, 1), null, 50);
            assertEquals(0, signal(helper, new BlockPos(4, 1, 1)), "signal when empty");
            loaded.loadWithComponents(saved, helper.getLevel().registryAccess());
            assertEquals(425, loaded.getTargetCelsius(), "target");
            if (burner.getHeatLeft() <= 0.0)
                throw new GameTestAssertException("The coal should be burning");
            assertNear(burner.getHeatLeft(), loaded.getHeatLeft(), 0.0, "heat of the burning coal");
            assertEquals(63, loaded.getFuelInventory().getStackInSlot(0).getCount(), "coal left");
            if (loaded.getFuel() != BurnerFuel.COAL)
                throw new GameTestAssertException("Fuel is " + loaded.getFuel());
            loaded.removeFuel();
            assertEquals(1, signal(helper, new BlockPos(4, 1, 1)), "signal of the last coal");
            loaded.getFuelInventory().setStackInSlot(0, new ItemStack(Items.COAL, 32));
            assertEquals(8, signal(helper, new BlockPos(4, 1, 1)), "signal of half a stack");
            loaded.getFuelInventory().setStackInSlot(0, new ItemStack(Items.COAL, 64));
            assertEquals(15, signal(helper, new BlockPos(4, 1, 1)), "signal when full");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 1100)
    public static void burnersShareTheWork(GameTestHelper helper) {
        List<PrecisionBurnerBlockEntity> burners = new ArrayList<>();
        for (int x = 3; x <= 4; x++) {
            for (int z = 3; z <= 4; z++)
                burners.add(burner(helper, new BlockPos(x, 1, z), Items.COAL, 300));
        }
        for (int x = 3; x <= 4; x++) {
            for (int z = 3; z <= 4; z++)
                helper.setBlock(new BlockPos(x, 2, z), ModBlocks.REACTION_CHAMBER.get());
        }
        VesselHeat heat = ((HeatVessel) helper.getBlockEntity(new BlockPos(4, 2, 4))).getHeat();
        if (heat != ((HeatVessel) helper.getBlockEntity(new BlockPos(3, 2, 3))).getHeat())
            throw new GameTestAssertException("The chamber did not join");
        double full = burners.getFirst().getStoredHeat();
        double[] before = new double[1];
        boolean[] raised = new boolean[1];
        helper.onEachTick(() -> {
            if (!raised[0] && heat.getKelvin() > kelvin(300) + EXACT)
                throw new GameTestAssertException("Overshoot to " + heat.getKelvin());
        });
        helper.startSequence().thenIdle(400).thenExecute(() -> {
            assertNear(kelvin(300), heat.getKelvin(), EXACT, "shared target");
            for (PrecisionBurnerBlockEntity burner : burners)
                assertNear(burners.getFirst().getStoredHeat(), burner.getStoredHeat(), EXACT, "fuel of each burner");
            before[0] = full - burners.getFirst().getStoredHeat();
        }).thenIdle(100).thenExecute(() -> {
            double used = full - burners.getFirst().getStoredHeat() - before[0];
            assertNear(12 * 0.002 * 275.0 / 4.0, used / 100.0, 0.05, "holding cost of each burner");
            raised[0] = true;
            burners.getFirst().setTargetCelsius(325);
        }).thenIdle(500).thenExecute(() -> {
            assertNear(kelvin(325), heat.getKelvin(), EXACT, "the highest target decides");
            if (burners.getFirst().getStoredHeat() >= burners.getLast().getStoredHeat())
                throw new GameTestAssertException("Only the hotter burner should work now");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fuelGoesInByHandHopperAndBelt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(4, 1, 4);
        PrecisionBurnerBlockEntity burner = burner(helper, pos, null, 300);
        FakePlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.getInventory().clearContent();
        assertEquals(5, use(helper, player, pos, new ItemStack(Items.DIRT, 5)), "dirt is no fuel");
        assertEquals(5, use(helper, player, pos, new ItemStack(Items.CRIMSON_PLANKS, 5)), "planks that do not burn");
        assertEquals(0, use(helper, player, pos, new ItemStack(Items.COAL, 5)), "coal by hand");
        assertEquals(5, use(helper, player, pos, new ItemStack(Items.CHARCOAL, 5)), "another fuel does not fit");
        DirectBeltInputBehaviour belt = BlockEntityBehaviour.get(burner, DirectBeltInputBehaviour.TYPE);
        assertEquals(0, belt.handleInsertion(new ItemStack(Items.COAL, 2), Direction.EAST, false).getCount(), "belt");
        helper.setBlock(pos.west(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.EAST));
        helper.<HopperBlockEntity>getBlockEntity(pos.west()).setItem(0, new ItemStack(Items.COAL, 1));
        helper.startSequence().thenIdle(20).thenExecute(() -> {
            assertEquals(8, burner.getFuelInventory().getStackInSlot(0).getCount(), "coal in the burner");
            helper.setBlock(pos.west(), Blocks.AIR);
            use(helper, player, pos, ItemStack.EMPTY);
            assertEquals(8, player.getInventory().countItem(Items.COAL), "taken out by hand");
            player.getInventory().clearContent();
            use(helper, player, pos, new ItemStack(Items.COAL, 5));
            helper.setBlock(pos, Blocks.AIR);
            helper.assertItemEntityCountIs(Items.COAL, pos, 2.0, 5);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void targetFollowsTheFuelInSteps(GameTestHelper helper) {
        PrecisionBurnerBlockEntity burner = burner(helper, new BlockPos(1, 1, 1), null, 300);
        ScrollValueBehaviour box = BlockEntityBehaviour.get(burner, ScrollValueBehaviour.TYPE);
        FakePlayer player = FakePlayerFactory.getMinecraft(helper.getLevel());
        box.setValueSettings(player, new ValueSettings(0, 0), false);
        assertEquals(50, burner.getTargetCelsius(), "lowest target");
        box.setValueSettings(player, new ValueSettings(0, 1), false);
        assertEquals(75, burner.getTargetCelsius(), "one step");
        box.setValueSettings(player, new ValueSettings(0, 1000), false);
        assertEquals(1400, burner.getTargetCelsius(), "highest target");
        for (Item item : List.of(Items.CHARCOAL, Items.COAL)) {
            burner.getFuelInventory().setStackInSlot(0, new ItemStack(item));
            box.setValueSettings(player, new ValueSettings(0, 0), false);
            box.setValueSettings(player, new ValueSettings(0, 1000), false);
            assertEquals(burner.getFuel().getMaxCelsius(), burner.getTargetCelsius(), "highest target with " + item);
            assertEquals((burner.getFuel().getMaxCelsius() - 50) / 25, box.createBoard(player, null).maxValue(),
                    "length of the scale");
        }
        assertNear(16000.0, BurnerFuel.COAL.heatOf(new ItemStack(Items.COAL)), 0.0, "heat of one coal");
        helper.succeed();
    }

    private static int use(GameTestHelper helper, FakePlayer player, BlockPos pos, ItemStack stack) {
        BlockPos absolute = helper.absolutePos(pos);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.NORTH, absolute, false);
        BlockState state = helper.getLevel().getBlockState(absolute);
        if (stack.isEmpty())
            state.useWithoutItem(helper.getLevel(), player, hit);
        else
            state.useItemOn(stack, helper.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        int left = stack.getCount();
        if (!stack.isEmpty())
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return left;
    }

    private static EncasedFanBlockEntity fanBelow(GameTestHelper helper, BlockPos burner) {
        helper.setBlock(burner.below(2), create("creative_motor").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        helper.setBlock(burner.below(), create("encased_fan").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.UP));
        setMotor(helper, burner.below(2), 32);
        return helper.getBlockEntity(burner.below());
    }

    private static void setMotor(GameTestHelper helper, BlockPos pos, int speed) {
        SmartBlockEntity motor = helper.getBlockEntity(pos);
        BlockEntityBehaviour.get(motor, ScrollValueBehaviour.TYPE).setValue(speed);
    }

    private static Block create(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", path));
    }

    private static int signal(GameTestHelper helper, BlockPos pos) {
        return helper.getBlockState(pos).getAnalogOutputSignal(helper.getLevel(), helper.absolutePos(pos));
    }

    private static void assertLit(GameTestHelper helper, BlockPos pos, boolean lit) {
        if (helper.getBlockState(pos).getValue(PrecisionBurnerBlock.LIT) != lit)
            throw new GameTestAssertException("Burner at " + pos + " should " + (lit ? "" : "not ") + "be lit");
    }

    private static double kelvin(int celsius) {
        return celsius + VesselHeat.CELSIUS_OFFSET;
    }

    private static PrecisionBurnerBlockEntity burner(GameTestHelper helper, BlockPos pos, Item fuel, int celsius) {
        helper.setBlock(pos, ModBlocks.PRECISION_BURNER.get());
        PrecisionBurnerBlockEntity burner = helper.getBlockEntity(pos);
        burner.setTargetCelsius(celsius);
        if (fuel != null)
            burner.getFuelInventory().setStackInSlot(0, new ItemStack(fuel, 64));
        return burner;
    }

    private static VesselHeat vessel(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        BlockEntity vessel = helper.getBlockEntity(pos);
        return ((HeatVessel) vessel).getHeat();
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
