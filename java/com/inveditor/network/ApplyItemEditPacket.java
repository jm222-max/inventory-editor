package com.inveditor.network;

import com.inveditor.InventoryEditorMod;
import com.inveditor.server.PermissionHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * 客户端 → 服务端：用户在 GUI 中填好所有字段后点击"应用"。
 *
 * @param containerId 容器 id
 * @param slotIndex   槽位索引
 * @param editedStack 客户端构造好的 ItemStack（**可以为空**，用于清空槽位）
 */
public record ApplyItemEditPacket(int containerId, int slotIndex, ItemStack editedStack)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ApplyItemEditPacket> TYPE =
            new CustomPacketPayload.Type<>(
                    Identifier.fromNamespaceAndPath(InventoryEditorMod.MOD_ID, "apply_item_edit"));

    /** 同样必须用 OPTIONAL_STREAM_CODEC，否则清空槽位时会抛空物品异常。 */
    public static final StreamCodec<RegistryFriendlyByteBuf, ApplyItemEditPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ApplyItemEditPacket::containerId,
                    ByteBufCodecs.VAR_INT, ApplyItemEditPacket::slotIndex,
                    ItemStack.OPTIONAL_STREAM_CODEC, ApplyItemEditPacket::editedStack,
                    ApplyItemEditPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /**
     * 服务端主线程：再次校验权限，然后将编辑后的 ItemStack 写入对应槽位。
     */
    public static void handleOnServer(ApplyItemEditPacket pkt, IPayloadContext ctx) {
        ctx.enqueueWork(() -> {
            if (!(ctx.player() instanceof ServerPlayer sp)) return;
            if (!PermissionHelper.canEdit(sp)) return;

            if (sp.containerMenu == null) return;
            if (sp.containerMenu.containerId != pkt.containerId()) return;

            var slots = sp.containerMenu.slots;
            int idx = pkt.slotIndex();
            if (idx < 0 || idx >= slots.size()) return;

            // 写入槽位并同步给客户端（空物品 = 清空该格）
            ItemStack incoming = pkt.editedStack();
            ItemStack toWrite = incoming.isEmpty() ? ItemStack.EMPTY : incoming.copy();
            slots.get(idx).set(toWrite);
            sp.containerMenu.broadcastChanges();

            sp.sendSystemMessage(Component.translatable(
                    toWrite.isEmpty() ? "inveditor.msg.cleared" : "inveditor.msg.applied"));
        });
    }
}
