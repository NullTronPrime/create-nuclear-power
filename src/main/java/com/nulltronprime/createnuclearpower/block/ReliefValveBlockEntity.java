package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.gas.GasNetwork;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.templates.EmptyFluidHandler;

import java.util.List;
import java.util.Locale;

public class ReliefValveBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {

    public static final int MIN_TENTHS = 5;
    public static final int MAX_TENTHS = 59;
    private static final int HISS_INTERVAL = 10;

    private ScrollValueBehaviour opening;
    private long hissedAt;

    public ReliefValveBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public ReliefValveBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlockEntityTypes.RELIEF_VALVE.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntityTypes.RELIEF_VALVE.get(),
                (valve, side) -> side != null && side.getAxis() == valve.getOutlet().getAxis() ? EmptyFluidHandler.INSTANCE : null);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        opening = new OpeningBehaviour();
        opening.between(MIN_TENTHS, MAX_TENTHS);
        opening.withFormatter(ReliefValveBlockEntity::format);
        opening.value = MAX_TENTHS;
        behaviours.add(opening);
    }

    private static String format(int tenths) {
        return String.format(Locale.ROOT, "%.1f", Math.max(MIN_TENTHS, tenths) / 10.0);
    }

    public Direction getOutlet() {
        return getBlockState().getValue(ReliefValveBlock.FACING);
    }

    public double getOpeningPressure() {
        return Math.max(MIN_TENTHS, opening.getValue()) / 10.0;
    }

    public void setOpeningTenths(int tenths) {
        opening.setValue(tenths);
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide)
            return;
        int lost = GasNetwork.relieve(level, worldPosition, getOutlet(), getOpeningPressure());
        if (lost <= 0 || Math.abs(level.getGameTime() - hissedAt) < HISS_INTERVAL)
            return;
        hissedAt = level.getGameTime();
        level.blockEvent(worldPosition, getBlockState().getBlock(), 0, 0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        tooltip.add(Component.empty());
        tooltip.add(getBlockState().getBlock().getName().withStyle(ChatFormatting.WHITE));
        tooltip.add(Component.translatable("create_nuclear_power.relief_valve.opens", format(opening.getValue()))
                .withStyle(ChatFormatting.GRAY));
        return true;
    }

    private class OpeningBehaviour extends ScrollValueBehaviour {

        private OpeningBehaviour() {
            super(Component.translatable("create_nuclear_power.relief_valve.setting"), ReliefValveBlockEntity.this,
                    new SideBox());
        }

        @Override
        public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
            return new ValueSettingsBoard(label, MAX_TENTHS, 10, List.of(Component.literal("kPa")),
                    new ValueSettingsFormatter(settings -> Component.literal(format(settings.value()))));
        }
    }

    private static class SideBox extends CenteredSideValueBoxTransform {

        private SideBox() {
            super((state, side) -> side.getAxis() != state.getValue(ReliefValveBlock.FACING).getAxis());
        }

        @Override
        protected Vec3 getSouthLocation() {
            return VecHelper.voxelSpace(8, 8, 12.5);
        }
    }
}
