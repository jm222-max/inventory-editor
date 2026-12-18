package com.inveditor.network;

import com.inveditor.InventoryEditorMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 服务端 → 客户端：授权成功，携带槽位信息和当前物品，让客户端打开编辑 GUI。
 *
 * @param containerId 容器 id
 * @param slotIndex   槽位索引
 * @param stack       该槽位当前的物品（**可以为空**，表示该格没有物品）
 */
public record OpenEditorScreenPacket(int containerId, int slotIndex, ItemStack stack)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<OpenEditorScreenPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    Identifier.fromNamespaceAndPath(InventoryEditorMod.MOD_ID, "open_editor_screen"));

    /**
     * 必须使用 OPTIONAL_STREAM_CODEC：
     * ItemStack.STREAM_CODEC 在编码/解码空物品时会抛
     * EncoderException("Empty ItemStack not allowed")，
     * 而右键空格子时 stack 正是空的 —— 用错会导致连接断开。
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, OpenEditorScreenPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, OpenEditorScreenPacket::containerId,
                    ByteBufCodecs.VAR_INT, OpenEditorScreenPacket::slotIndex,
                    ItemStack.OPTIONAL_STREAM_CODEC, OpenEditorScreenPacket::stack,
                    OpenEditorScreenPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * 客户端主线程：打开物品编辑 GUI。
     * 通过反射无关的独立客户端类打开 Screen，保证专用服务器不会加载客户端类。
     */
    public static void handleOnClient(OpenEditorScreenPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() ->
                com.inveditor.client.ClientProxy.openEditorScreen(
                        pkt.containerId(), pkt.slotIndex(), pkt.stack()));
    }
}
