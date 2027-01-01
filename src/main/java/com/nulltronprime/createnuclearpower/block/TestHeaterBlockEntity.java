package com.nulltronprime.createnuclearpower.block;

import com.nulltronprime.createnuclearpower.heat.HeatVessel;
import com.nulltronprime.createnuclearpower.heat.VesselHeat;
import com.nulltronprime.createnuclearpower.registry.ModBlockEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class TestHeaterBlockEntity extends BlockEntity {

    public static final float MIN_CELSIUS = -200f;
    public static final float MAX_CELSIUS = 3000f;
    private static final float DEFAULT_CELSIUS = 25f;
    private static final double HEAT_PER_BLOCK_PER_TICK = 10.0;

    private float celsius = DEFAULT_CELSIUS;

    public TestHeaterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.TEST_HEATER.get(), pos, state);
    }

    public float getCelsius() {
        return celsius;
    }

    public void setCelsius(float value) {
        if (!Float.isFinite(value))
            return;
        celsius = Math.max(MIN_CELSIUS, Math.min(MAX_CELSIUS, value));
        setChanged();
        if (level != null)
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public void tick() {
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), VesselHeat.INTERVAL) == 0)
            heatNeighbours();
    }

    public void heatNeighbours() {
        for (Direction direction : Direction.values()) {
            BlockPos neighbour = worldPosition.relative(direction);
            if (level.isLoaded(neighbour) && level.getBlockEntity(neighbour) instanceof HeatVessel vessel)
                vessel.getHeat().driveToward(celsius + VesselHeat.CELSIUS_OFFSET,
                        HEAT_PER_BLOCK_PER_TICK * VesselHeat.INTERVAL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putFloat("Celsius", celsius);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        celsius = tag.contains("Celsius") ? tag.getFloat("Celsius") : DEFAULT_CELSIUS;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
