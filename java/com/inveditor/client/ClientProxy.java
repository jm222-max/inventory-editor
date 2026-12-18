package com.inveditor.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.item.ItemStack;

/**
 * 客户端代理：由 OpenEditorScreenPacket.handleOnClient 调用。
 * 独立成类是为了让专用服务器端不会因为加载 Screen 类而崩溃
 * （该类只在客户端实际收到包时才会被加载）。
 */
public final class ClientProxy {

    private ClientProxy() {}

    /**
     * 在客户端主线程打开物品编辑 GUI。
     *
     * 使用 GUI 图层（pushGuiLayer）把编辑器叠加在当前物品栏 / 容器界面之上，
     * 而不是 setScreen 替换它：替换会导致原容器界面 removed() →
     * closeContainer()，物品栏被关闭、服务端菜单也会退回背包菜单。
     * 图层方式下底层容器界面始终存活，关闭编辑器后直接回到物品栏。
     */
    public static void openEditorScreen(int containerId, int slotIndex, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        // 玩家可能已在请求往返期间关闭了容器界面
        if (!(mc.screen instanceof AbstractContainerScreen<?> containerScreen)) return;
        if (containerScreen.getMenu().containerId != containerId) return;
        mc.pushGuiLayer(new ItemEditScreen(containerId, slotIndex, stack));
    }
}
