package com.inveditor;

import com.inveditor.network.InventoryEditorNetwork;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Inventory Editor — 背包编辑器复刻版
 *
 * 在物品栏/容器界面右键任意槽位即可打开编辑器，
 * 可修改物品类型、名称、数量、说明文本，并添加任意等级的附魔（无限制）。
 */
@Mod(InventoryEditorMod.MOD_ID)
public class InventoryEditorMod {

    public static final String MOD_ID = "inveditor";
    public static final Logger LOGGER = LogUtils.getLogger();

    public InventoryEditorMod(IEventBus modEventBus, ModContainer modContainer) {
        InventoryEditorNetwork.register(modEventBus);
        LOGGER.info("[Inventory Editor] loaded");
    }
}
