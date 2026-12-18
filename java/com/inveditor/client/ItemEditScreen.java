package com.inveditor.client;

import com.inveditor.client.ui.Catalog;
import com.inveditor.client.ui.Panel;
import com.inveditor.client.ui.RegistryIds;
import com.inveditor.client.ui.SuggestBox;
import com.inveditor.network.ApplyItemEditPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.function.Supplier;

/**
 * 物品编辑主界面。
 *
 * 覆盖：物品 ID（带自动补全与收藏）、显示名称、说明、数量、修复成本、
 * 不可破坏、染色，并可从子界面编辑附魔 / 药水效果 / 属性修饰符 / 烟花。
 *
 * 界面以 GUI 图层（pushGuiLayer）的方式叠加在物品栏 / 容器界面之上，
 * 因此编辑期间底层物品栏始终开启；应用 / 取消只会弹出编辑层，回到物品栏。
 *
 * 空格子行为：workingStack 为 EMPTY，物品 ID 框留空；填入有效 ID 后「应用」即创建物品。
 * 不要用 @OnlyIn（26.1 已移除其成员剥离行为）。
 */
public class ItemEditScreen extends Screen {

    private final int containerId;
    private final int slotIndex;
    private ItemStack workingStack;

    private SuggestBox itemIdBox;
    private EditBox nameBox;
    private EditBox loreBox;
    private EditBox countBox;
    private EditBox repairBox;
    private Button unbreakableBtn;
    private Button starBtn;

    private boolean unbreakable;

    private static final int GUI_W = 340;
    private static final int GUI_H = 228;

    public ItemEditScreen(int containerId, int slotIndex, ItemStack originalStack) {
        super(Component.translatable("screen.inveditor.editor"));
        this.containerId  = containerId;
        this.slotIndex    = slotIndex;
        this.workingStack = originalStack.isEmpty() ? ItemStack.EMPTY : originalStack.copy();
    }

    public int containerId() { return containerId; }
    public int slotIndex()   { return slotIndex; }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - GUI_H) / 2; }

    /** 自动补全池：收藏与最近使用排在最前。 */
    private static List<String> itemPool() {
        LinkedHashSet<String> pool = new LinkedHashSet<>();
        pool.addAll(Favorites.favorites());
        pool.addAll(Favorites.history());
        pool.addAll(RegistryIds.items());
        return List.copyOf(pool);
    }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();
        int x = l + 6;
        boolean empty = workingStack.isEmpty();

        // ── 物品 ID（带图标 / 名称的自动补全）+ 浏览 + 收藏 ──────────
        this.itemIdBox = new SuggestBox(this.font, x, t + 28, 236, 16,
                Component.translatable("inveditor.field.item_id"));
        this.itemIdBox.setMaxLength(128);
        this.itemIdBox.setCatalog(Catalog.Kind.ITEM);
        this.itemIdBox.setPool(itemPool());
        this.itemIdBox.setDropdownWidth(GUI_W - 12);
        if (empty) {
            this.itemIdBox.setHint(Component.translatable("inveditor.hint.item_id"));
        } else {
            this.itemIdBox.setValue(BuiltInRegistries.ITEM.getKey(workingStack.getItem()).toString());
        }
        this.addRenderableWidget(this.itemIdBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.browse"),
                b -> openPicker())
                .pos(x + 240, t + 28).size(46, 16).build());

        this.starBtn = Button.builder(starLabel(), b -> toggleFavorite())
                .pos(x + 290, t + 28).size(44, 16).build();
        this.addRenderableWidget(this.starBtn);

        // ── 显示名称 ───────────────────────────────────────────
        this.nameBox = new EditBox(this.font, x, t + 62, GUI_W - 12, 16,
                Component.translatable("inveditor.field.name"));
        this.nameBox.setMaxLength(256);
        if (!empty && workingStack.has(DataComponents.CUSTOM_NAME)) {
            Component cn = workingStack.get(DataComponents.CUSTOM_NAME);
            this.nameBox.setValue(cn == null ? "" : cn.getString());
        }
        this.addRenderableWidget(this.nameBox);

        // ── 说明 ───────────────────────────────────────────────
        this.loreBox = new EditBox(this.font, x, t + 96, GUI_W - 12, 16,
                Component.translatable("inveditor.field.lore"));
        this.loreBox.setMaxLength(512);
        if (!empty) {
            ItemLore lore = workingStack.get(DataComponents.LORE);
            if (lore != null) {
                StringBuilder sb = new StringBuilder();
                for (Component line : lore.lines()) {
                    if (!sb.isEmpty()) sb.append('|');
                    sb.append(line.getString());
                }
                this.loreBox.setValue(sb.toString());
            }
        }
        this.addRenderableWidget(this.loreBox);

        // ── 数量 / 修复成本 ────────────────────────────────────
        this.countBox = new EditBox(this.font, x, t + 130, 50, 16,
                Component.translatable("inveditor.field.count"));
        this.countBox.setMaxLength(2);
        this.countBox.setValue(String.valueOf(empty ? 1 : workingStack.getCount()));
        this.addRenderableWidget(this.countBox);

        this.repairBox = new EditBox(this.font, x + 70, t + 130, 70, 16,
                Component.translatable("inveditor.field.repair_cost"));
        this.repairBox.setMaxLength(6);
        Integer repair = empty ? null : workingStack.get(DataComponents.REPAIR_COST);
        this.repairBox.setValue(repair == null ? "" : String.valueOf(repair));
        this.repairBox.setHint(Component.literal("0"));
        this.addRenderableWidget(this.repairBox);

        // ── 不可破坏 / 染色 ────────────────────────────────────
        this.unbreakable = !empty && workingStack.has(DataComponents.UNBREAKABLE);
        this.unbreakableBtn = Button.builder(unbreakableLabel(), b -> {
            this.unbreakable = !this.unbreakable;
            this.unbreakableBtn.setMessage(unbreakableLabel());
        }).pos(x, t + 152).size(120, 16).build();
        this.addRenderableWidget(this.unbreakableBtn);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.dye"),
                b -> openSub(() -> new DyeColorScreen(this, workingStack.copy())))
                .pos(x + 126, t + 152).size(120, 16).build());

        // ── 子编辑器 ───────────────────────────────────────────
        int by = t + 172;
        int bw = 76;
        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.enchant"),
                b -> openSub(() -> new EnchantEditScreen(this, workingStack.copy())))
                .pos(x, by).size(bw, 16).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.potion"),
                b -> openSub(() -> new PotionEffectScreen(this, workingStack.copy())))
                .pos(x + bw + 5, by).size(bw, 16).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.attribute"),
                b -> openSub(() -> new AttributeEditScreen(this, workingStack.copy())))
                .pos(x + (bw + 5) * 2, by).size(bw, 16).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.firework"),
                b -> openSub(() -> new FireworkEditScreen(this, workingStack.copy())))
                .pos(x + (bw + 5) * 3, by).size(bw, 16).build());

        // ── 底部按钮 ───────────────────────────────────────────
        int btnY = t + GUI_H - 26;
        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.apply"),
                b -> apply())
                .pos(l + 40, btnY).size(86, 20).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.clear_slot"),
                b -> clearSlot())
                .pos(l + 132, btnY).size(76, 20).build());
        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.cancel"),
                b -> this.onClose())
                .pos(l + 214, btnY).size(86, 20).build());
    }

    private Component unbreakableLabel() {
        return Component.translatable("inveditor.field.unbreakable")
                .append(": ")
                .append(Component.translatable(unbreakable ? "inveditor.toggle.on" : "inveditor.toggle.off"));
    }

    private Component starLabel() {
        String id = itemIdBox == null ? "" : itemIdBox.getValue().trim();
        boolean fav = !id.isEmpty() && Favorites.isFavorite(id);
        return Component.literal(fav ? "★" : "☆")
                .withStyle(fav ? ChatFormatting.GOLD : ChatFormatting.GRAY);
    }

    private void toggleFavorite() {
        String id = itemIdBox.getValue().trim();
        if (id.isEmpty()) return;
        Favorites.toggleFavorite(id);
        starBtn.setMessage(starLabel());
    }

    // ── 子界面 ──────────────────────────────────────────────────────────────

    /**
     * 先落盘当前输入，再以图层方式打开子界面（底层物品栏保持开启）。
     * 子界面在点击时才创建，保证拿到的是 collectInputs() 之后最新的物品。
     */
    private void openSub(Supplier<Screen> factory) {
        if (!collectInputs()) return;
        if (this.minecraft != null) this.minecraft.pushGuiLayer(factory.get());
    }

    private void openPicker() {
        // 先把已填写的名称/说明等落到 workingStack，避免浏览时丢失；
        // 即使当前是空格子也允许打开，用于挑选新物品。
        collectInputs();
        if (this.minecraft != null) {
            this.minecraft.pushGuiLayer(new ItemPickerScreen(this, workingStack.copy()));
        }
    }

    /**
     * 所有子界面完成后回到这里：弹出子界面图层并刷新本界面的输入框。
     * 不会关闭底层物品栏。
     */
    public void returnFromSubScreen(ItemStack updated) {
        if (this.minecraft != null) this.minecraft.popGuiLayer();
        this.workingStack = (updated == null || updated.isEmpty()) ? ItemStack.EMPTY : updated.copy();
        this.rebuildWidgets();
    }

    // ── 渲染 ────────────────────────────────────────────────────────────────

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int l = left();
        int t = top();
        int x = l + 6;

        Panel.frame(g, l, t, GUI_W, GUI_H);
        Panel.title(g, this.font, this.title, l, t, GUI_W);

        Panel.label(g, this.font, Component.translatable("inveditor.field.item_id"), x, t + 17);
        Panel.label(g, this.font, Component.translatable("inveditor.field.name"),    x, t + 51);
        Panel.label(g, this.font, Component.translatable("inveditor.field.lore"),    x, t + 85);
        Panel.label(g, this.font, Component.translatable("inveditor.field.count"),   x, t + 119);
        Panel.label(g, this.font, Component.translatable("inveditor.field.repair_cost"), x + 70, t + 119);

        // 数量右侧显示当前物品图标 + 名称 / 空格子提示 / 非法 ID 警告
        String raw = itemIdBox.getValue().trim();
        Item resolved = resolveItem();
        int pvX = x + 146;
        if (!workingStack.isEmpty()) {
            g.item(workingStack, pvX, t + 130);
        } else if (resolved != null) {
            Identifier rid = BuiltInRegistries.ITEM.getKey(resolved);
            g.item(rid == null ? ItemStack.EMPTY : Catalog.icon(rid.toString()), pvX, t + 130);
        }
        if (!raw.isEmpty() && resolved == null) {
            Panel.warn(g, this.font, Component.translatable("inveditor.msg.unknown_item"),
                    pvX + 20, t + 134);
        } else if (workingStack.isEmpty()) {
            Panel.hint(g, this.font, Component.translatable("inveditor.label.empty_slot"),
                    pvX + 20, t + 134);
        } else {
            Panel.value(g, this.font, workingStack.getHoverName(), pvX + 20, t + 134);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);

        // 下拉必须在所有控件之后绘制
        itemIdBox.renderDropdown(g, this.font, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (itemIdBox.handleClick(event.x(), event.y())) return true;
        itemIdBox.closeIfOutside(event.x(), event.y());
        return super.mouseClicked(event, doubleClick);
    }

    // ── 逻辑 ────────────────────────────────────────────────────────────────

    private Item resolveItem() {
        String raw = itemIdBox.getValue().trim();
        if (raw.isEmpty()) return null;
        Identifier id = Identifier.tryParse(raw);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return null;
        Item item = BuiltInRegistries.ITEM.getValue(id);
        return (item == null || item == Items.AIR) ? null : item;
    }

    /**
     * 把输入框落到 workingStack。
     *
     * @return true 表示有一个有效物品可以提交
     */
    private boolean collectInputs() {
        String raw = itemIdBox.getValue().trim();
        Item resolved = resolveItem();

        // 填了非空但不存在的 ID：不要静默保留旧物品
        if (!raw.isEmpty() && resolved == null) return false;

        if (resolved != null) {
            if (workingStack.isEmpty()) {
                workingStack = new ItemStack(resolved);
            } else if (workingStack.getItem() != resolved) {
                // 换类型保留原有数据组件
                workingStack = workingStack.transmuteCopy(resolved);
            }
        } else if (workingStack.isEmpty()) {
            return false;
        }

        try {
            int count = Integer.parseInt(countBox.getValue().trim());
            workingStack.setCount(Math.max(1, Math.min(99, count)));
        } catch (NumberFormatException ignored) { }

        String nameStr = nameBox.getValue();
        if (!nameStr.isBlank()) {
            workingStack.set(DataComponents.CUSTOM_NAME,
                    Component.literal(nameStr.replace('&', '\u00A7')).withStyle(s -> s.withItalic(false)));
        } else {
            workingStack.remove(DataComponents.CUSTOM_NAME);
        }

        String loreStr = loreBox.getValue();
        if (!loreStr.isBlank()) {
            List<Component> lines = new ArrayList<>();
            for (String line : loreStr.split("\\|")) {
                lines.add(Component.literal(line.replace('&', '\u00A7')).withStyle(ChatFormatting.GRAY));
            }
            workingStack.set(DataComponents.LORE, new ItemLore(lines));
        } else {
            workingStack.remove(DataComponents.LORE);
        }

        String repairStr = repairBox.getValue().trim();
        if (repairStr.isEmpty()) {
            workingStack.remove(DataComponents.REPAIR_COST);
        } else {
            try {
                workingStack.set(DataComponents.REPAIR_COST, Math.max(0, Integer.parseInt(repairStr)));
            } catch (NumberFormatException ignored) { }
        }

        if (unbreakable) {
            workingStack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        } else {
            workingStack.remove(DataComponents.UNBREAKABLE);
        }

        return true;
    }

    /** 应用：写回服务端并弹出编辑层，回到仍然开启的物品栏。 */
    private void apply() {
        if (!collectInputs()) return;
        String id = itemIdBox.getValue().trim();
        if (!id.isEmpty()) Favorites.pushHistory(id);
        ClientPacketDistributor.sendToServer(
                new ApplyItemEditPacket(containerId, slotIndex, workingStack));
        if (this.minecraft != null) this.minecraft.popGuiLayer();
    }

    /** 清空槽位并弹出编辑层。 */
    private void clearSlot() {
        ClientPacketDistributor.sendToServer(
                new ApplyItemEditPacket(containerId, slotIndex, ItemStack.EMPTY));
        if (this.minecraft != null) this.minecraft.popGuiLayer();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * 编辑器是叠加在物品栏之上的游戏内界面：使用透明的游戏内背景。
     * 若返回 false，Screen 会调用菜单模糊 / 菜单背景，多个图层叠加时
     * 会在同一帧里重复模糊而崩溃（Can only blur once per frame）。
     */
    @Override
    public boolean isInGameUi() {
        return true;
    }
}
