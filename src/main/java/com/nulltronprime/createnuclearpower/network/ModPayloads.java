package com.nulltronprime.createnuclearpower.network;

import com.nulltronprime.createnuclearpower.CreateNuclearPower;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = CreateNuclearPower.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public class ModPayloads {

    private static final String PROTOCOL = "1";

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL);
        registrar.playToServer(SetTestHeaterPayload.TYPE, SetTestHeaterPayload.STREAM_CODEC,
                SetTestHeaterPayload::handle);
        registrar.playToClient(ReactionRecipesPayload.TYPE, ReactionRecipesPayload.STREAM_CODEC,
                ReactionRecipesPayload::handle);
    }
}
