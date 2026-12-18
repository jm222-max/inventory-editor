package com.inveditor.client;

import com.inveditor.client.ui.Catalog;
import com.inveditor.client.ui.Panel;
import com.inveditor.client.ui.RegistryIds;
import com.inveditor.client.ui.SuggestBox;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.ArrayList;
import java.util.List;

/**
 * 属性修饰符编辑器：编辑 {@code attribute_modifiers}。
 * 可选属性、数值、运算方式（加算/乘算）与生效槽位。
 *
 * 属性输入框支持按注册名 / 中文名称 / 中文解释实时检索，
 * 「浏览」打开可检索的完整列表。
 */
public class AttributeEditScreen extends Screen {

    private static final int GUI_W = 340;
    private static final int GUI_H = 262;
    private static final int ROW_H = 14;
    private static final int MAX_ROWS = 8;

    private final ItemEditScreen parent;
    private final ItemStack workingStack;

    private final List<ItemAttributeModifiers.Entry> entries = new ArrayList<>();

    private SuggestBox idBox;
    private EditBox amountBox;
    private Button operationBtn;
    private Button slotBtn;

    private AttributeModifier.Operation operation = AttributeModifier.Operation.ADD_VALUE;
    private EquipmentSlotGroup slot = EquipmentSlotGroup.ANY;
    private int seq = 0;

    /** 重建控件时保留输入内容 */
    private String typedId = "";
    private String typedAmount = "1.0";

    public AttributeEditScreen(ItemEditScreen parent, ItemStack stack) {
        super(Component.translatable("screen.inveditor.attribute"));
        this.parent = parent;
        this.workingStack = stack;
        reload();
    }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - GUI_H) / 2; }

    private ItemAttributeModifiers current() {
        return workingStack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.EMPTY);
    }

    private void reload() {
        entries.clear();
        entries.addAll(current().modifiers());
    }

    private void commit() {
        workingStack.set(DataComponents.ATTRIBUTE_MODIFIERS,
                new ItemAttributeModifiers(List.copyOf(entries)));
    }

    private Component operationLabel() {
        return Component.translatable("inveditor.field.operation")
                .append(": ")
                .append(Component.translatable("inveditor.operation." + operation.getSerializedName()));
    }

    private Component slotLabel() {
        return Component.translatable("inveditor.field.slot")
                .append(": ")
                .append(Component.translatable("inveditor.slot." + slot.getSerializedName()));
    }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();
        int x = l + 6;

        int listY = t + 42;
        for (int i = 0; i < entries.size() && i < MAX_ROWS; i++) {
            final int idx = i;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("inveditor.button.remove"),
                    b -> { entries.remove(idx); commit(); rebuild(); })
                    .pos(l + GUI_W - 54, listY + i * ROW_H).size(48, 12).build());
        }

        // 添加区
        this.idBox = new SuggestBox(this.font, x, t + 180, 150, 16,
                Component.translatable("inveditor.field.attribute_id"));
        this.idBox.setMaxLength(128);
        // 26.1 的属性 ID 不再带 generic. 前缀（旧版 generic.max_health → 现在 max_health）
        this.idBox.setHint(Component.literal("minecraft:max_health"));
        this.idBox.setCatalog(Catalog.Kind.ATTRIBUTE);
        this.idBox.setPool(RegistryIds.attributes());
        this.idBox.setDropdownWidth(320);
        if (!typedId.isEmpty()) this.idBox.setValue(typedId);
        this.addRenderableWidget(this.idBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.browse"),
                b -> openPicker())
                .pos(x + 154, t + 180).size(44, 16).build());

        this.amountBox = new EditBox(this.font, x + 202, t + 180, 70, 16,
                Component.translatable("inveditor.field.amount"));
        this.amountBox.setMaxLength(10);
        this.amountBox.setValue(typedAmount.isBlank() ? "1.0" : typedAmount);
        this.addRenderableWidget(this.amountBox);

        this.operationBtn = Button.builder(operationLabel(), b -> {
            AttributeModifier.Operation[] all = AttributeModifier.Operation.values();
            operation = all[(operation.ordinal() + 1) % all.length];
            operationBtn.setMessage(operationLabel());
        }).pos(x, t + 200).size(150, 18).build();
        this.addRenderableWidget(this.operationBtn);

        this.slotBtn = Button.builder(slotLabel(), b -> {
            EquipmentSlotGroup[] all = EquipmentSlotGroup.values();
            slot = all[(slot.ordinal() + 1) % all.length];
            slotBtn.setMessage(slotLabel());
        }).pos(x + 155, t + 200).size(150, 18).build();
        this.addRenderableWidget(this.slotBtn);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.add_attribute"),
                b -> add())
                .pos(x, t + 232).size(90, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.clear_all"),
                b -> { entries.clear(); commit(); rebuild(); })
                .pos(x + 95, t + 232).size(70, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.back"),
                b -> parent.returnFromSubScreen(workingStack))
                .pos(l + GUI_W - 76, t + 232).size(70, 20).build());
    }

    private void openPicker() {
        if (this.minecraft == null) return;
        this.minecraft.pushGuiLayer(new CatalogPickerScreen(Catalog.Kind.ATTRIBUTE,
                id -> {
                    if (this.idBox != null) {
                        this.idBox.setValue(id);
                        typedId = id;
                    }
                }));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int l = left();
        int t = top();
        int x = l + 6;
        int listY = t + 42;

        Panel.frame(g, l, t, GUI_W, GUI_H);
        Panel.title(g, this.font, this.title, l, t, GUI_W);

        if (entries.isEmpty()) {
            Panel.hint(g, this.font, Component.translatable("inveditor.label.none"), x, listY + 3);
        } else {
            for (int i = 0; i < entries.size() && i < MAX_ROWS; i++) {
                ItemAttributeModifiers.Entry e = entries.get(i);
                String attrName = Component.translatable(e.attribute().value().getDescriptionId()).getString();
                String line = attrName + " " + trim(e.modifier().amount())
                        + " [" + shortOp(e.modifier().operation()) + "] "
                        + Component.translatable("inveditor.slot." + e.slot().getSerializedName()).getString();
                String clipped = this.font.plainSubstrByWidth(line, GUI_W - 74);
                g.text(this.font, Component.literal(clipped), x, listY + i * ROW_H + 3, Panel.VALUE, false);
            }
            if (entries.size() > MAX_ROWS) {
                Panel.hint(g, this.font, Component.literal("+" + (entries.size() - MAX_ROWS)),
                        x, listY + MAX_ROWS * ROW_H + 3);
            }
        }

        Panel.separator(g, x, l + GUI_W - 6, t + 164);
        Panel.label(g, this.font, Component.translatable("inveditor.label.attribute_add"), x, t + 166);

        // 当前输入 ID 的中文解释
        String typed = idBox.getValue().trim();
        Component desc = typed.isEmpty() ? null : Catalog.description(Catalog.Kind.ATTRIBUTE, typed);
        if (desc != null) {
            String clipped = this.font.plainSubstrByWidth(desc.getString(), GUI_W - 18);
            Panel.info(g, this.font, Component.literal(clipped), x, t + 220);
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

    private void add() {
        Identifier id = Identifier.tryParse(idBox.getValue().trim());
        if (id == null || !BuiltInRegistries.ATTRIBUTE.containsKey(id)) return;
        Holder<Attribute> holder = BuiltInRegistries.ATTRIBUTE.get(id).orElse(null);
        if (holder == null) return;

        double amount;
        try {
            amount = Double.parseDouble(amountBox.getValue().trim());
        } catch (NumberFormatException e) {
            amount = 1.0;
        }

        Identifier modId = Identifier.fromNamespaceAndPath("inveditor", "mod_" + (seq++));
        entries.add(new ItemAttributeModifiers.Entry(
                holder, new AttributeModifier(modId, amount, operation), slot));
        commit();
        rebuild();
    }

    private static String trim(double d) {
        if (d == Math.rint(d)) return String.valueOf((long) d);
        return String.format("%.2f", d);
    }

    private static String shortOp(AttributeModifier.Operation op) {
        return switch (op) {
            case ADD_VALUE -> "+";
            case ADD_MULTIPLIED_BASE -> "x base";
            case ADD_MULTIPLIED_TOTAL -> "x total";
        };
    }

    private void rebuild() {
        if (idBox != null) typedId = idBox.getValue();
        if (amountBox != null) typedAmount = amountBox.getValue();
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
