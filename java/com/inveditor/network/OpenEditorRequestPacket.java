package com.inveditor.network;

import com.inveditor.InventoryEditorMod;
import com.inveditor.server.PermissionHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端 → 服务端：玩家右键了某个容器槽位，请求打开编辑器。
 *
 * 26.1 注意：
 * - ResourceLocation 已更名为 Identifier
 * - 网络 codec 统一用 RegistryFriendlyByteBuf
 *
 * @param containerId 容器 id（来自 AbstractContainerScreen.getMenu().containerId）
 * @param slotIndex   槽位在该容器中的索引
 */
public record OpenEditorRequestPacket(int containerId, int slotIndex) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<OpenEditorRequestPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    Identifier.fromNamespaceAndPath(InventoryEditorMod.MOD_ID, "open_editor_request"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenEditorRequestPacket> STREAM_CODEC =
            StreamCodec.of(OpenEditorRequestPacket::encode, OpenEditorRequestPacket::decode);

    private static void encode(RegistryFriendlyByteBuf buf, OpenEditorRequestPacket pkt) {
        buf.writeVarInt(pkt.containerId);
        buf.writeVarInt(pkt.slotIndex);
    }

    private static OpenEditorRequestPacket decode(RegistryFriendlyByteBuf buf) {
        return new OpenEditorRequestPacket(buf.readVarInt(), buf.readVarInt());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * 服务端主线程：权限检查后，把该槽位的 ItemStack 回传给客户端。
     */
    public static void handleOnServer(OpenEditorRequestPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!PermissionHelper.canEdit(sp)) return;

            // 始终通过当前打开的容器菜单取槽位：
            // 玩家背包界面的菜单就是 InventoryMenu，containerId 与客户端一致，
            // 因此槽位索引可以直接映射，无需特殊处理 -1。
            if (sp.containerMenu == null) return;
            if (sp.containerMenu.containerId != pkt.containerId()) return;

            var slots = sp.containerMenu.slots;
            int idx = pkt.slotIndex();
            if (idx < 0 || idx >= slots.size()) return;

            ItemStack stack = slots.get(idx).getItem();

            // 回传 → 客户端打开 GUI
            ctx.reply(new OpenEditorScreenPacket(pkt.containerId(), pkt.slotIndex(), stack.copy()));
        });
    }
}
