package com.nulltronprime.createnuclearpower.network;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import com.nulltronprime.createnuclearpower.reaction.ReactionChamberRecipes;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;

public record ReactionRecipesPayload(Map<ResourceLocation, String> recipes) implements CustomPacketPayload {

    public static final Type<ReactionRecipesPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(CreateNuclearPower.MOD_ID, "reaction_recipes"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ReactionRecipesPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.map(HashMap::new, ResourceLocation.STREAM_CODEC, ByteBufCodecs.STRING_UTF8),
                    ReactionRecipesPayload::recipes,
                    ReactionRecipesPayload::new);

    @Override
    public Type<ReactionRecipesPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        ReactionChamberRecipes.receive(recipes);
    }
}
