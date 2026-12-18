package com.inveditor.network;

import com.inveditor.InventoryEditorMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * 网络包注册。
 *
 * 26.1 的 PayloadRegistrar 要求 StreamCodec<? super RegistryFriendlyByteBuf, T>，
 * 三个包的 codec 都使用 RegistryFriendlyByteBuf。
 */
public final class InventoryEditorNetwork {

    private InventoryEditorNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(InventoryEditorNetwork::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar(InventoryEditorMod.MOD_ID).versioned("1");

        // C → S：请求打开某个槽位的编辑器
        registrar.playToServer(
                OpenEditorRequestPacket.TYPE,
                OpenEditorRequestPacket.STREAM_CODEC,
                OpenEditorRequestPacket::handleOnServer
        );

        // S → C：授权后让客户端打开 GUI
        registrar.playToClient(
                OpenEditorScreenPacket.TYPE,
                OpenEditorScreenPacket.STREAM_CODEC,
                OpenEditorScreenPacket::handleOnClient
        );

        // C → S：提交编辑结果
        registrar.playToServer(
                ApplyItemEditPacket.TYPE,
                ApplyItemEditPacket.STREAM_CODEC,
                ApplyItemEditPacket::handleOnServer
        );
    }
}
