package com.inveditor.client;

import com.inveditor.client.ui.Catalog;
import com.inveditor.client.ui.Panel;
import com.inveditor.client.ui.SuggestBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 附魔编辑器。
 *
 * 可在「附魔」与「存储附魔」（附魔书）之间切换目标组件。
 * 等级上限 255 来自原版数据格式（ItemEnchantments.LEVEL_CODEC = intRange(1,255)）。
 *
 * 输入框支持按注册名 / 中文名称 / 中文解释实时检索；「浏览」打开可检索的完整列表，
 * 下拉与列表中都会显示中文名称与解释。
 */
public class EnchantEditScreen extends Screen {

    private static final int GUI_W = 320;
    private static final int GUI_H = 240;
    private static final int ROW_H = 14;
    private static final int MAX_ROWS = 8;

    private final ItemEditScreen parent;
    private final ItemStack workingStack;

    private boolean stored = false;
    private final List<Entry> entries = new ArrayList<>();

    private SuggestBox idBox;
    private EditBox levelBox;
    private Button targetBtn;

    /** 重建控件时保留输入内容 */
    private String typedId = "";
    private String typedLevel = "1";

    private record Entry(Holder<Enchantment> holder, int level) {}

    public EnchantEditScreen(ItemEditScreen parent, ItemStack stack) {
        super(Component.translatable("screen.inveditor.enchant"));
        this.parent = parent;
        this.workingStack = stack;
        // 若本身没有附魔但有存储附魔，默认切到存储附魔
        if (!stack.has(DataComponents.ENCHANTMENTS) && stack.has(DataComponents.STORED_ENCHANTMENTS)) {
            this.stored = true;
        }
        reload();
    }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - GUI_H) / 2; }

    private DataComponentType<ItemEnchantments> target() {
        return stored ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS;
    }

    private Optional<Registry<Enchantment>> registry() {
        if (this.minecraft == null || this.minecraft.level == null) return Optional.empty();
        return Optional.of(this.minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT));
    }

    private void reload() {
        entries.clear();
        ItemEnchantments ench = workingStack.getOrDefault(target(), ItemEnchantments.EMPTY);
        for (var e : ench.entrySet()) {
            entries.add(new Entry(e.getKey(), e.getIntValue()));
        }
    }

    private Component targetLabel() {
        return Component.translatable(stored
                ? "inveditor.enchant.target.stored" : "inveditor.enchant.target.normal");
    }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();
        int x = l + 6;

        this.targetBtn = Button.builder(targetLabel(), b -> {
            stored = !stored;
            targetBtn.setMessage(targetLabel());
            rebuild();
        }).pos(x, t + 20).size(150, 16).build();
        this.addRenderableWidget(this.targetBtn);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.clear_enchants"),
                b -> clearAll())
                .pos(l + GUI_W - 96, t + 20).size(90, 16).build());

        // 列表行 + 删除按钮
        int listY = t + 44;
        for (int i = 0; i < entries.size() && i < MAX_ROWS; i++) {
            final int idx = i;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("inveditor.button.remove"),
                    b -> remove(idx))
                    .pos(l + GUI_W - 54, listY + i * ROW_H).size(48, 12).build());
        }

        // 添加区
        this.idBox = new SuggestBox(this.font, x, t + 180, 150, 16,
                Component.translatable("inveditor.field.enchant_id"));
        this.idBox.setMaxLength(128);
        this.idBox.setHint(Component.literal("minecraft:sharpness"));
        this.idBox.setCatalog(Catalog.Kind.ENCHANTMENT);
        // 附魔是动态注册表，直接用目录构建的当前世界 ID 池（世界切换后自动刷新）
        this.idBox.setPool(Catalog.entries(Catalog.Kind.ENCHANTMENT).stream()
                .map(Catalog.Entry::id).toList());
        this.idBox.setDropdownWidth(300);
        if (!typedId.isEmpty()) this.idBox.setValue(typedId);
        this.addRenderableWidget(this.idBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.browse"),
                b -> openPicker())
                .pos(x + 154, t + 180).size(44, 16).build());

        this.levelBox = new EditBox(this.font, x + 202, t + 180, 58, 16,
                Component.translatable("inveditor.field.level"));
        this.levelBox.setMaxLength(3);
        this.levelBox.setValue(typedLevel.isBlank() ? "1" : typedLevel);
        this.addRenderableWidget(this.levelBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.add_enchant"),
                b -> add())
                .pos(x, t + 210).size(70, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.back"),
                b -> parent.returnFromSubScreen(workingStack))
                .pos(l + GUI_W - 76, t + 210).size(70, 20).build());
    }

    private void openPicker() {
        if (this.minecraft == null) return;
        this.minecraft.pushGuiLayer(new CatalogPickerScreen(Catalog.Kind.ENCHANTMENT,
                id -> {
                    if (this.idBox != null) {
                        this.idBox.setValue(id);
                        typedId = id;
                    }
                }));
    }

    // ── 渲染 ────────────────────────────────────────────────────────────────

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int l = left();
        int t = top();
        int x = l + 6;
        int listY = t + 44;

        Panel.frame(g, l, t, GUI_W, GUI_H);
        Panel.title(g, this.font, this.title, l, t, GUI_W);

        if (entries.isEmpty()) {
            Panel.hint(g, this.font, Component.translatable("inveditor.label.none"), x, listY + 3);
        } else {
            for (int i = 0; i < entries.size() && i < MAX_ROWS; i++) {
                Entry e = entries.get(i);
                String name = e.holder().value().description().getString();
                g.text(this.font, Component.literal(name + "  Lv." + e.level()),
                        x, listY + i * ROW_H + 3, Panel.VALUE, false);
            }
            if (entries.size() > MAX_ROWS) {
                Panel.hint(g, this.font, Component.literal("+" + (entries.size() - MAX_ROWS)),
                        x, listY + MAX_ROWS * ROW_H + 3);
            }
        }

        Panel.separator(g, x, l + GUI_W - 6, t + 164);
        Panel.label(g, this.font, Component.translatable("inveditor.label.select_enchant"), x, t + 166);

        // 当前输入 ID 的中文解释
        String typed = idBox.getValue().trim();
        Component desc = typed.isEmpty() ? null : Catalog.description(Catalog.Kind.ENCHANTMENT, typed);
        if (desc != null) {
            String clipped = this.font.plainSubstrByWidth(desc.getString(), GUI_W - 18);
            Panel.info(g, this.font, Component.literal(clipped), x, t + 198);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
        idBox.renderDropdown(g, this.font, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (idBox.handleClick(event.x(), event.y())) return true;
        idBox.closeIfOutside(event.x(), event.y());
        return super.mouseClicked(event, doubleClick);
    }

    // ── 操作 ────────────────────────────────────────────────────────────────

    private void add() {
        Identifier id = Identifier.tryParse(idBox.getValue().trim());
        if (id == null) return;
        Optional<Registry<Enchantment>> reg = registry();
        if (reg.isEmpty()) return;
        Optional<Holder.Reference<Enchantment>> holder = reg.get().get(id);
        if (holder.isEmpty()) return;

        int level = 1;
        try {
            level = Integer.parseInt(levelBox.getValue().trim());
        } catch (NumberFormatException ignored) { }
        level = Math.max(1, Math.min(255, level));   // 原版数据格式上限 255
        levelBox.setValue(String.valueOf(level));

        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(
                workingStack.getOrDefault(target(), ItemEnchantments.EMPTY));
        m.set(holder.get(), level);
        workingStack.set(target(), m.toImmutable());
        rebuild();
    }

    private void remove(int index) {
        if (index < 0 || index >= entries.size()) return;
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(
                workingStack.getOrDefault(target(), ItemEnchantments.EMPTY));
        m.set(entries.get(index).holder(), 0);
        workingStack.set(target(), m.toImmutable());
        rebuild();
    }

    private void clearAll() {
        workingStack.remove(target());
        rebuild();
    }

    private void rebuild() {
        if (idBox != null) typedId = idBox.getValue();
        if (levelBox != null) typedLevel = levelBox.getValue();
        reload();
        this.rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** 叠加在物品栏之上的游戏内界面，避免重复绘制菜单模糊背景。 */
    @Override
    public boolean isInGameUi() {
        return true;
    }
}
