package com.nulltronprime.createnuclearpower.network;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.block.TestHeaterBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SetTestHeaterPayload(BlockPos pos, float celsius) implements CustomPacketPayload {

    public static final Type<SetTestHeaterPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, "set_test_heater"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetTestHeaterPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SetTestHeaterPayload::pos,
                    ByteBufCodecs.FLOAT, SetTestHeaterPayload::celsius,
                    SetTestHeaterPayload::new);

    @Override
    public Type<SetTestHeaterPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        apply(context.player());
    }

    public void apply(Player player) {
        if (player.mayBuild() && player.canInteractWithBlock(pos, 1.0) && player.level().isLoaded(pos)
                && player.level().getBlockEntity(pos) instanceof TestHeaterBlockEntity heater)
            heater.setCelsius(celsius);
    }
}
