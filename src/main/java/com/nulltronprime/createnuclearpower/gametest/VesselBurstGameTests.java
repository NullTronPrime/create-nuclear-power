package com.nulltronprime.createnuclearpower.gametest;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.CentrifugeCylinderBlockEntity;
import com.nulltronprime.createnuclearpower.block.GasTankBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReactionChamberBlockEntity;
import com.nulltronprime.createnuclearpower.block.ReliefValveBlock;
import com.nulltronprime.createnuclearpower.block.ReliefValveBlockEntity;
import com.nulltronprime.createnuclearpower.gas.GasThermal;
import com.nulltronprime.createnuclearpower.gas.VesselBurst;
import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.registry.ModBlocks;
import com.nulltronprime.createnuclearpower.registry.ModFluids;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBehaviour.ValueSettings;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@GameTestHolder(CreateNuclearPower.MOD_ID)
@PrefixGameTestTemplate(false)
public class VesselBurstGameTests {

    private static final int FULL_BLOCK_MB = 300000;
    private static final double OVERHEATED_K = 10000.0;
    private static final BlockPos CENTRE = new BlockPos(4, 4, 4);

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void overheatedChamberWarnsThenBursts(GameTestHelper helper) {
        burstAfterWarning(helper, ModBlocks.REACTION_CHAMBER.get());
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void overheatedTankWarnsThenBursts(GameTestHelper helper) {
        burstAfterWarning(helper, ModBlocks.GAS_TANK.get());
    }

    private static void burstAfterWarning(GameTestHelper helper, Block block) {
        BlockEntity vessel = place(helper, CENTRE, block);
        fill(vessel, ModFluids.NITROGEN_GAS.get(), FULL_BLOCK_MB);
        assertNear(6.0, pressure(vessel), 1.0e-5, "full at room temperature");
        Blasts blasts = new Blasts(helper, true);
        long[] warnedAt = {-1};
        long[] burstAt = {-1};
        helper.onEachTick(() -> {
            if (burstAt[0] >= 0)
                return;
            if (!blasts.radii.isEmpty()) {
                burstAt[0] = helper.getTick();
                return;
            }
            heat(vessel).setKelvin(OVERHEATED_K);
            if (isWarning(vessel) && warnedAt[0] < 0) {
                warnedAt[0] = helper.getTick();
                assertRedLine(vessel, true);
            } else if (!isWarning(vessel)) {
                assertRedLine(vessel, false);
            }
        });
        helper.startSequence().thenWaitUntil(() -> {
            if (burstAt[0] < 0)
                throw new GameTestAssertException("No burst yet at a pressure of " + pressure(vessel));
        }).thenExecute(() -> {
            blasts.stop();
            if (warnedAt[0] < 0 || burstAt[0] - warnedAt[0] < VesselBurst.WARNING_TICKS)
                throw new GameTestAssertException("Warned at " + warnedAt[0] + ", burst at " + burstAt[0]);
            assertEquals(1, blasts.radii.size(), "explosions");
            assertNear(1.3, blasts.radii.getFirst(), 1.0e-5, "power of one block");
            assertEquals(0, gasMb(vessel), "gas after the burst");
            helper.assertBlockPresent(Blocks.AIR, CENTRE);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 300)
    public static void slightlyOverfilledTanksBurstWithinEightSeconds(GameTestHelper helper) {
        List<BlockPos> places = new ArrayList<>();
        for (int i = 0; i < 16; i++)
            places.add(new BlockPos(1 + 2 * (i % 4), 1, 1 + 2 * (i / 4)));
        for (BlockPos pos : places) {
            helper.setBlock(pos, ModBlocks.GAS_TANK.get());
            helper.setBlock(pos.above(), ModBlocks.GAS_TANK.get());
        }
        Blasts blasts = new Blasts(helper, true);
        helper.startSequence().thenIdle(5).thenExecute(() -> places.forEach(pos -> {
            GasTankBlockEntity tank = helper.getBlockEntity(pos);
            assertEquals(2, tank.getTotalTankSize(), "tank blocks");
            fill(tank, ModFluids.NITROGEN_GAS.get(), 2 * FULL_BLOCK_MB + 100000);
            assertNear(7.0, pressure(tank), 1.0e-5, "slightly too full");
        })).thenIdle(115).thenExecute(() -> assertEquals(0, blasts.radii.size(), "bursts in the first seconds"))
                .thenIdle(70).thenExecute(() -> {
            blasts.stop();
            assertEquals(places.size(), blasts.radii.size(), "bursts within eight seconds of the warning");
            for (BlockPos pos : places) {
                helper.assertBlockPresent(Blocks.AIR, pos);
                helper.assertBlockPresent(Blocks.AIR, pos.above());
            }
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void largestChamberBurstsWithCappedPower(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(2, 2, 2, 6, 6, 6))
            helper.setBlock(pos.immutable(), ModBlocks.REACTION_CHAMBER.get());
        ReactionChamberBlockEntity chamber =
                helper.<ReactionChamberBlockEntity>getBlockEntity(new BlockPos(2, 2, 2)).getControllerBE();
        assertEquals(125 * 50, chamber.getVolumeDm3(), "volume");
        fill(chamber, ModFluids.NITROGEN_GAS.get(), 125 * FULL_BLOCK_MB);
        Blasts blasts = new Blasts(helper, true);
        helper.onEachTick(() -> chamber.getHeat().setKelvin(OVERHEATED_K));
        helper.startSequence().thenWaitUntil(() -> {
            if (blasts.radii.isEmpty())
                throw new GameTestAssertException("No burst yet");
        }).thenExecute(() -> {
            blasts.stop();
            assertNear(25.0, blasts.radii.getFirst(), 0.0, "power");
            for (BlockPos pos : BlockPos.betweenClosed(2, 2, 2, 6, 6, 6))
                helper.assertBlockPresent(Blocks.AIR, pos);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void coolingDownEndsTheWarning(GameTestHelper helper) {
        List<BlockEntity> vessels = List.of(place(helper, new BlockPos(1, 1, 1), ModBlocks.REACTION_CHAMBER.get()),
                place(helper, new BlockPos(5, 1, 5), ModBlocks.GAS_TANK.get()));
        vessels.forEach(vessel -> {
            fill(vessel, ModFluids.NITROGEN_GAS.get(), FULL_BLOCK_MB);
            heat(vessel).setKelvin(1000.0);
        });
        helper.startSequence().thenIdle(45).thenExecute(() -> vessels.forEach(vessel -> {
            if (!isWarning(vessel))
                throw new GameTestAssertException("No warning at " + pressure(vessel));
            handler(vessel).drain(FULL_BLOCK_MB / 2, IFluidHandler.FluidAction.EXECUTE);
        })).thenIdle(25).thenExecute(() -> vessels.forEach(vessel -> {
            if (isWarning(vessel))
                throw new GameTestAssertException("Still warns at " + pressure(vessel));
            assertRedLine(vessel, false);
        })).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 700)
    public static void reliefValveKeepsVesselsWhole(GameTestHelper helper) {
        List<BlockEntity> vessels = new ArrayList<>();
        for (Block block : List.of(ModBlocks.REACTION_CHAMBER.get(), ModBlocks.GAS_TANK.get())) {
            BlockPos pos = new BlockPos(1 + 4 * vessels.size(), 2, 4);
            BlockEntity vessel = place(helper, pos, block);
            fill(vessel, ModFluids.NITROGEN_GAS.get(), FULL_BLOCK_MB);
            valve(helper, pos.above(), Direction.UP);
            vessels.add(vessel);
        }
        Blasts blasts = new Blasts(helper, true);
        boolean[] done = new boolean[1];
        helper.onEachTick(() -> {
            if (done[0])
                return;
            for (BlockEntity vessel : vessels) {
                heat(vessel).setKelvin(OVERHEATED_K);
                if (isWarning(vessel))
                    throw new GameTestAssertException("Warning at " + pressure(vessel) + " with a valve");
            }
        });
        helper.startSequence().thenIdle(600).thenExecute(() -> {
            done[0] = true;
            blasts.stop();
            assertEquals(0, blasts.radii.size(), "explosions");
        }).thenIdle(2).thenExecute(() -> vessels.forEach(vessel -> {
            if (pressure(vessel) > 5.9 + 1.0e-5)
                throw new GameTestAssertException("Ended at a pressure of " + pressure(vessel));
            if (gasMb(vessel) <= 0 || gasMb(vessel) > FULL_BLOCK_MB / 10)
                throw new GameTestAssertException("Ended with " + gasMb(vessel) + " mB");
        })).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void valveOpensAtThePlayersPressure(GameTestHelper helper) {
        List<BlockEntity> vessels = new ArrayList<>();
        Direction[] sides = Direction.values();
        for (int i = 0; i < sides.length; i++) {
            BlockPos pos = new BlockPos(1 + 3 * (i % 3), 4, 2 + 4 * (i / 3));
            BlockEntity vessel = place(helper, pos,
                    i % 2 == 0 ? ModBlocks.REACTION_CHAMBER.get() : ModBlocks.GAS_TANK.get());
            fill(vessel, ModFluids.NITROGEN_GAS.get(), 200000);
            ReliefValveBlockEntity valve = valve(helper, pos.relative(sides[i]), sides[i]);
            assertNear(5.9, valve.getOpeningPressure(), 1.0e-9, "a new valve");
            vessels.add(vessel);
        }
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            for (int i = 0; i < sides.length; i++) {
                assertEquals(200000, gasMb(vessels.get(i)), "gas under a closed valve");
                BlockPos pos = new BlockPos(1 + 3 * (i % 3), 4, 2 + 4 * (i / 3)).relative(sides[i]);
                ReliefValveBlockEntity valve = helper.getBlockEntity(pos);
                BlockEntityBehaviour.get(valve, ScrollValueBehaviour.TYPE).setValueSettings(
                        FakePlayerFactory.getMinecraft(helper.getLevel()), new ValueSettings(0, 25), false);
                CompoundTag saved = valve.saveWithoutMetadata(helper.getLevel().registryAccess());
                valve.setOpeningTenths(59);
                valve.loadWithComponents(saved, helper.getLevel().registryAccess());
                assertNear(2.5, valve.getOpeningPressure(), 1.0e-9, "saved setting");
            }
        }).thenIdle(3).thenExecute(() -> {
            for (BlockEntity vessel : vessels)
                assertEquals(125000, gasMb(vessel), "gas after opening at 2.5");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void valveFeedsAConnectedPipe(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = place(helper, new BlockPos(1, 1, 1), ModBlocks.REACTION_CHAMBER.get());
        GasTankBlockEntity tank = place(helper, new BlockPos(4, 1, 1), ModBlocks.GAS_TANK.get());
        ReliefValveBlockEntity valve = valve(helper, new BlockPos(2, 1, 1), Direction.EAST);
        valve.setOpeningTenths(35);
        BlockPos at = helper.absolutePos(new BlockPos(2, 1, 1));
        if (!FluidPipeBlock.canConnectTo(helper.getLevel(), at, valve.getBlockState(), Direction.WEST))
            throw new GameTestAssertException("A pipe should connect to the outlet");
        if (FluidPipeBlock.canConnectTo(helper.getLevel(), at, valve.getBlockState(), Direction.UP))
            throw new GameTestAssertException("A pipe should not connect to the side");
        pipe(helper, new BlockPos(3, 1, 1));
        chamber.getGasHandler().fill(GasThermal.withTemperature(gas(ModFluids.NITROGEN_GAS.get(), 150000), 596.3),
                IFluidHandler.FluidAction.EXECUTE);
        assertNear(6.0, chamber.getPressure(), 1.0e-4, "hot chamber");
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            if (chamber.getPressure() > 3.5 + 1.0e-5)
                throw new GameTestAssertException("The chamber is still at " + chamber.getPressure());
            assertEquals(150000, gasMb(chamber) + gasMb(tank), "nothing is lost");
            assertNear(62500, gasMb(tank), 4000, "gas in the tank");
            if (GasThermal.getTemperatureK(tank.getTankInventory().getFluid()) < 550.0)
                throw new GameTestAssertException("The gas should arrive hot");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void blockedPipeKeepsTheGasIn(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = place(helper, new BlockPos(1, 1, 1), ModBlocks.REACTION_CHAMBER.get());
        GasTankBlockEntity tank = place(helper, new BlockPos(4, 1, 1), ModBlocks.GAS_TANK.get());
        valve(helper, new BlockPos(2, 1, 1), Direction.EAST).setOpeningTenths(20);
        pipe(helper, new BlockPos(3, 1, 1));
        fill(tank, ModFluids.OXYGEN_GAS.get(), 10000);
        fill(chamber, ModFluids.NITROGEN_GAS.get(), 200000);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            assertEquals(200000, gasMb(chamber), "gas behind a blocked pipe");
            assertEquals(10000, gasMb(tank), "the tank keeps its own gas");
            helper.setBlock(new BlockPos(4, 1, 1), Blocks.AIR);
            pipe(helper, new BlockPos(3, 1, 1));
        }).thenIdle(5).thenExecute(() -> assertEquals(200000, gasMb(chamber), "gas behind a pipe to nowhere"))
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void valveWorksAtTheEndOfAPipe(GameTestHelper helper) {
        GasTankBlockEntity tank = place(helper, new BlockPos(1, 1, 1), ModBlocks.GAS_TANK.get());
        ReliefValveBlockEntity valve = valve(helper, new BlockPos(4, 1, 1), Direction.EAST);
        valve.setOpeningTenths(10);
        if (!FluidPipeBlock.canConnectTo(helper.getLevel(), helper.absolutePos(new BlockPos(4, 1, 1)),
                valve.getBlockState(), Direction.EAST))
            throw new GameTestAssertException("A pipe should connect to the inlet");
        pipe(helper, new BlockPos(2, 1, 1));
        pipe(helper, new BlockPos(3, 1, 1));
        GasTankBlockEntity from = place(helper, new BlockPos(1, 1, 5), ModBlocks.GAS_TANK.get());
        GasTankBlockEntity to = place(helper, new BlockPos(5, 1, 5), ModBlocks.GAS_TANK.get());
        pipe(helper, new BlockPos(2, 1, 5));
        valve(helper, new BlockPos(3, 1, 5), Direction.EAST).setOpeningTenths(20);
        pipe(helper, new BlockPos(4, 1, 5));
        fill(tank, ModFluids.NITROGEN_DIOXIDE_GAS.get(), 60000);
        fill(from, ModFluids.NITROGEN_GAS.get(), 150000);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            assertNear(50000, gasMb(tank), 1, "gas after the valve opened at 1.0");
            assertNear(100000, gasMb(from), 1, "gas before a valve between two pipes");
            assertNear(50000, gasMb(to), 1, "gas behind a valve between two pipes");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void gasesLeaveInProportion(GameTestHelper helper) {
        ReactionChamberBlockEntity chamber = place(helper, new BlockPos(1, 1, 1), ModBlocks.REACTION_CHAMBER.get());
        valve(helper, new BlockPos(2, 1, 1), Direction.EAST).setOpeningTenths(20);
        fill(chamber, ModFluids.NITROGEN_GAS.get(), 200000);
        fill(chamber, ModFluids.HELIUM_GAS.get(), 100000);
        CentrifugeCylinderBlockEntity cylinder = place(helper, new BlockPos(6, 1, 5),
                ModBlocks.CENTRIFUGE_CYLINDER.get());
        cylinder.getGasHandler().fill(gas(ModFluids.NITROGEN_GAS.get(), 6000), IFluidHandler.FluidAction.EXECUTE);
        valve(helper, new BlockPos(6, 2, 5), Direction.UP).setOpeningTenths(10);
        helper.startSequence().thenIdle(3).thenExecute(() -> {
            assertNear(2.0, chamber.getPressure(), 1.0e-4, "chamber");
            for (FluidStack stack : chamber.getFluidContents())
                assertNear(stack.getFluid() == ModFluids.HELIUM_GAS.get() ? 33333 : 66666, stack.getAmount(), 2,
                        "each gas leaves in proportion");
            assertNear(1.0, cylinder.getPressure(), 1.0e-4, "cylinder");
        }).thenSucceed();
    }

    private static class Blasts {

        private final List<Float> radii = new ArrayList<>();
        private final Consumer<ExplosionEvent.Start> listener;

        private Blasts(GameTestHelper helper, boolean cancel) {
            listener = event -> {
                if (event.getLevel() != helper.getLevel() || !helper.getBounds().contains(event.getExplosion().center()))
                    return;
                radii.add(event.getExplosion().radius());
                event.setCanceled(cancel);
            };
            NeoForge.EVENT_BUS.addListener(ExplosionEvent.Start.class, listener);
        }

        private void stop() {
            NeoForge.EVENT_BUS.unregister(listener);
        }
    }

    private static ReliefValveBlockEntity valve(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.RELIEF_VALVE.get().defaultBlockState()
                .setValue(ReliefValveBlock.FACING, facing));
        return helper.getBlockEntity(pos);
    }

    private static void pipe(GameTestHelper helper, BlockPos pos) {
        helper.getLevel().setBlockAndUpdate(helper.absolutePos(pos), ModBlocks.GAS_PIPE.get().defaultBlockState()
                .setValue(PipeBlock.WEST, true).setValue(PipeBlock.EAST, true));
    }

    private static void assertRedLine(BlockEntity vessel, boolean expected) {
        List<Component> lines = new ArrayList<>();
        ((IHaveGoggleInformation) vessel).addToGoggleTooltip(lines, false);
        boolean found = false;
        for (Component line : lines)
            found |= line.getContents() instanceof TranslatableContents text
                    && text.getKey().equals("create_nuclear_power.overpressure")
                    && TextColor.fromLegacyFormat(ChatFormatting.RED).equals(line.getStyle().getColor());
        if (found != expected)
            throw new GameTestAssertException("Red goggle line: " + found + " instead of " + expected);
    }

    private static boolean isWarning(BlockEntity vessel) {
        return vessel instanceof ReactionChamberBlockEntity chamber ? chamber.isBurstWarning()
                : ((GasTankBlockEntity) vessel).isBurstWarning();
    }

    private static VesselHeat heat(BlockEntity vessel) {
        return ((HeatVessel) vessel).getHeat();
    }

    private static IFluidHandler handler(BlockEntity vessel) {
        return vessel instanceof ReactionChamberBlockEntity chamber ? chamber.getGasHandler()
                : ((GasTankBlockEntity) vessel).getTankInventory();
    }

    private static float pressure(BlockEntity vessel) {
        return vessel instanceof ReactionChamberBlockEntity chamber ? chamber.getPressure()
                : ((GasTankBlockEntity) vessel).getGasHandler().getPressure();
    }

    private static int gasMb(BlockEntity vessel) {
        return vessel instanceof ReactionChamberBlockEntity chamber ? chamber.getTotalGasMb()
                : ((GasTankBlockEntity) vessel).getGasHandler().getGasAmountMb();
    }

    private static FluidStack gas(Fluid fluid, int amount) {
        return new FluidStack(fluid, amount);
    }

    private static void fill(BlockEntity vessel, Fluid fluid, int amount) {
        int left = amount - handler(vessel).fill(gas(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
        if (left > 0)
            left -= handler(vessel).fill(gas(fluid, left), IFluidHandler.FluidAction.EXECUTE);
        assertEquals(0, left, "gas that did not fit");
    }

    private static <T extends BlockEntity> T place(GameTestHelper helper, BlockPos pos, Block block) {
        helper.setBlock(pos, block);
        return helper.getBlockEntity(pos);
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
