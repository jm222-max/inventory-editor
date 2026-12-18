package com.inveditor.client;

import com.inveditor.InventoryEditorMod;
import com.inveditor.network.OpenEditorRequestPacket;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/**
 * 拦截玩家在容器/背包界面的鼠标右键按下，向服务端发送"打开编辑器"请求，
 * 并取消原版右键逻辑。
 *
 * 注意：当鼠标上还"拿着"物品（carried stack 非空）时，右键是原版的放置 / 拆分操作，
 * 必须放行，否则会把"右键放下物品"误判成打开编辑器（拿起后右键放下的 bug）。
 *
 * 26.1.2 API 要点：
 * - 事件类为 ScreenEvent.MouseButtonPressed.Pre（可取消）
 * - AbstractContainerScreen.getMenu() / menu.slots / Slot.x/y/index 均为 public
 * - 26.1.2 提供 public getter：getLeftPos() / getTopPos()，无需 access transformer
 * - 客户端发包用 ClientPacketDistributor.sendToServer（PacketDistributor 无此方法）
 */
@EventBusSubscriber(modid = InventoryEditorMod.MOD_ID, value = Dist.CLIENT)
public final class InventoryClickHandler {

    private InventoryClickHandler() {}

    /** GLFW_MOUSE_BUTTON_RIGHT */
    private static final int RIGHT_BUTTON = 1;

    @SubscribeEvent
    public static void onMouseButtonPressed(ScreenEvent.MouseButtonPressed.Pre event) {
        if (event.getButton() != RIGHT_BUTTON) return;

        Screen screen = event.getScreen();
        if (!(screen instanceof AbstractContainerScreen<?> containerScreen)) return;

        // 正拿着物品：右键用于放置 / 拆分，交给原版处理
        if (!containerScreen.getMenu().getCarried().isEmpty()) return;

        Slot hovered = findHoveredSlot(containerScreen, event.getMouseX(), event.getMouseY());
        if (hovered == null) return;

        // 取消原版右键逻辑（例如拆分物品 / 放下物品）
        event.setCanceled(true);

        // 请求服务端打开编辑器
        ClientPacketDistributor.sendToServer(
                new OpenEditorRequestPacket(containerScreen.getMenu().containerId, hovered.index));
    }

    /**
     * 手动计算鼠标悬停的槽位。
     *
     * 26.1 中 AbstractContainerScreen.getHoveredSlot(double,double) 是 private，
     * 因此用公开的 menu.slots + Slot.x/y + leftPos/topPos 自行判定。
     */
    private static Slot findHoveredSlot(AbstractContainerScreen<?> screen, double mouseX, double mouseY) {
        int originX = screen.getLeftPos();   // public getter（26.1.2）
        int originY = screen.getTopPos();    // public getter（26.1.2）

        for (Slot slot : screen.getMenu().slots) {
            if (!slot.isActive()) continue;

            int x = originX + slot.x;
            int y = originY + slot.y;

            if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
                return slot;
            }
        }
        return null;
    }
}
