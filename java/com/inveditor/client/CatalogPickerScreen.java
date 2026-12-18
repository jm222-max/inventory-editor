package com.inveditor.client;

import com.inveditor.client.ui.Catalog;
import com.inveditor.client.ui.Panel;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Consumer;

/**
 * 附魔 / 药水效果 / 属性（以及按需扩展的其它注册表）的可检索列表。
 *
 * - 顶部输入框实时过滤：匹配注册名、本地化名称与中文解释
 * - 每行显示 名称 + 注册名 + 解释文本（物品行显示图标）
 * - 单击行即选中并返回上一层，把选中的 ID 填回调用方的输入框
 * - 支持滚轮、↑↓、Enter
 */
public class CatalogPickerScreen extends Screen {

    private static final int GUI_W = 360;
    private static final int ROWS_ITEM = 8;
    private static final int ROWS_DESC = 6;
    private static final int ROW_H_ITEM = 18;
    private static final int ROW_H_DESC = 26;

    private final Catalog.Kind kind;
    private final Consumer<String> onPick;

    private EditBox searchBox;
    private List<Catalog.Entry> shown = List.of();
    private int scroll = 0;
    private int selected = 0;

    public CatalogPickerScreen(Catalog.Kind kind, Consumer<String> onPick) {
        super(Component.translatable(kind.titleKey));
        this.kind = kind;
        this.onPick = onPick;
    }

    private int rowH() { return kind == Catalog.Kind.ITEM ? ROW_H_ITEM : ROW_H_DESC; }
    private int rows() { return kind == Catalog.Kind.ITEM ? ROWS_ITEM : ROWS_DESC; }
    private int guiH() { return 46 + rows() * rowH() + 34; }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - guiH()) / 2; }
    private int listX() { return left() + 6; }
    private int listY() { return top() + 46; }
    private int listW() { return GUI_W - 12; }
    private int listH() { return rows() * rowH(); }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();

        this.searchBox = new EditBox(this.font, l + 6, t + 24, GUI_W - 12, 16,
                Component.translatable("inveditor.picker.search"));
        this.searchBox.setMaxLength(64);
        this.searchBox.setHint(Component.translatable(kind.searchHintKey));
        this.searchBox.setResponder(s -> {
            scroll = 0;
            selected = 0;
            refresh();
        });
        this.addRenderableWidget(this.searchBox);
        this.setInitialFocus(this.searchBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.back"),
                b -> this.onClose())
                .pos(l + GUI_W - 70, t + guiH() - 24).size(64, 18).build());

        refresh();
    }

    private void refresh() {
        String q = this.searchBox == null ? "" : this.searchBox.getValue();
        this.shown = Catalog.search(kind, q, 512);
        int max = Math.max(0, shown.size() - rows());
        if (scroll > max) scroll = max;
        if (selected >= shown.size()) selected = Math.max(0, shown.size() - 1);
    }

    private void pick(String id) {
        onPick.accept(id);
        this.onClose();
    }

    // ── 渲染 ────────────────────────────────────────────────────────────────

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int l = left();
        int t = top();
        int lx = listX();
        int ly = listY();
        int lw = listW();
        int lh = listH();
        int rh = rowH();

        Panel.frame(g, l, t, GUI_W, guiH());
        Panel.title(g, this.font, this.title, l, t, GUI_W);

        g.fill(lx, ly, lx + lw, ly + lh, 0x80000000);
        g.outline(lx, ly, lw, lh, Panel.SEPARATOR);

        int hoveredRow = -1;
        if (mouseX >= lx && mouseX < lx + lw && mouseY >= ly && mouseY < ly + lh) {
            hoveredRow = (int) ((mouseY - ly) / rh);
        }

        for (int i = 0; i < rows(); i++) {
            int idx = scroll + i;
            if (idx >= shown.size()) break;
            Catalog.Entry e = shown.get(idx);
            int ry = ly + i * rh;
            int bg = (idx == selected) ? 0x80304070
                    : (i == hoveredRow ? 0x40FFFFFF : 0);
            if (bg != 0) {
                g.fill(lx + 1, ry + 1, lx + lw - 1, ry + rh - 1, bg);
            }
            drawRow(g, e, lx, ry, lw, rowH());
        }

        if (shown.isEmpty()) {
            Panel.hint(g, this.font, Component.translatable("inveditor.picker.empty"),
                    lx + 6, ly + 5);
        }

        // 结果计数
        Panel.hint(g, this.font,
                Component.literal(shown.size() + (shown.size() >= 512 ? "+" : "")),
                l + GUI_W - 46, t + 30);

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void drawRow(GuiGraphicsExtractor g, Catalog.Entry e, int lx, int ry, int lw, int rh) {
        int x = lx + 4;
        if (kind == Catalog.Kind.ITEM) {
            ItemStack icon = Catalog.icon(e.id());
            if (!icon.isEmpty()) {
                g.item(icon, lx + 3, ry + 1);
                x = lx + 22;
            }
        }

        g.text(this.font, e.name(), x, ry + 2, Panel.VALUE, false);
        int nameW = this.font.width(e.name());
        int idX = x + nameW + 6;
        int room = lx + lw - 8 - idX;
        if (room > 16) {
            String idText = this.font.plainSubstrByWidth(e.id(), room);
            g.text(this.font, Component.literal(idText), idX, ry + 2, Panel.HINT, false);
        }

        if (rh > ROW_H_ITEM && e.hasDescription()) {
            String desc = this.font.plainSubstrByWidth(e.description(), lx + lw - 8 - x);
            g.text(this.font, Component.literal(desc), x, ry + 13, Panel.DESC, false);
        }
    }

    // ── 交互 ────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (mx >= listX() && mx < listX() + listW()
                && my >= listY() && my < listY() + listH()) {
            int row = (int) ((my - listY()) / rowH());
            int idx = scroll + row;
            if (idx >= 0 && idx < shown.size()) {
                pick(shown.get(idx).id());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int max = Math.max(0, shown.size() - rows());
        scroll = (int) Math.max(0, Math.min(max, scroll - Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case InputConstants.KEY_DOWN -> {
                if (!shown.isEmpty()) {
                    selected = Math.min(shown.size() - 1, selected + 1);
                    if (selected >= scroll + rows()) scroll = selected - rows() + 1;
                }
                return true;
            }
            case InputConstants.KEY_UP -> {
                if (!shown.isEmpty()) {
                    selected = Math.max(0, selected - 1);
                    if (selected < scroll) scroll = selected;
                }
                return true;
            }
            case InputConstants.KEY_RETURN, InputConstants.KEY_TAB -> {
                if (!shown.isEmpty() && selected >= 0 && selected < shown.size()) {
                    pick(shown.get(selected).id());
                    return true;
                }
            }
            default -> { }
        }
        return super.keyPressed(event);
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
