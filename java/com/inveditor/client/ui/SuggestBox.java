package com.inveditor.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 带自动补全下拉的输入框。
 *
 * 输入时实时检索 ID 池，下拉列表显示候选；支持
 * - 鼠标点击选中
 * - ↑ / ↓ 移动高亮
 * - Tab / Enter 补全当前高亮项
 * - Esc 关闭下拉
 *
 * 通过 {@link #setCatalog(Catalog.Kind)} 关联注册表目录后：
 * - 物品候选显示物品图标、本地化名称与注册名
 * - 附魔 / 药水效果 / 属性候选显示本地化名称、注册名与解释文本
 * - 可用名称、解释文本进行检索
 *
 * 下拉框的绘制需要在所有控件之后，因此由父 Screen 在
 * {@code super.extractRenderState(...)} 之后调用 {@link #renderDropdown}；
 * 鼠标点击同理，由父 Screen 先调用 {@link #handleClick}。
 */
public class SuggestBox extends EditBox {

    private static final int ROW_H_DEFAULT = 12;
    private static final int ROW_H_ITEM = 18;
    private static final int ROW_H_DESC = 26;

    private List<String> pool = List.of();
    private List<String> matches = List.of();
    private int selected = 0;
    private boolean open = false;
    private int scroll = 0;

    /** 非空时，候选的图标 / 名称 / 解释 / 检索字段都来自该目录。 */
    private Catalog.Kind catalogKind;
    /** 下拉框宽度；<= 0 表示与输入框等宽。 */
    private int dropdownWidth = -1;
    /** 本次获得焦点是否来自玩家点击（点击才主动展开候选）。 */
    private boolean focusFromClick = false;

    public SuggestBox(Font font, int x, int y, int width, int height, Component narration) {
        super(font, x, y, width, height, narration);
        this.setResponder(v -> refresh());
    }

    public void setPool(List<String> pool) {
        this.pool = pool;
        refresh();
    }

    /** 关联注册表目录后，候选会带上图标、中文名称与解释，并可按名称检索。 */
    public void setCatalog(Catalog.Kind kind) {
        this.catalogKind = kind;
        refresh();
    }

    public void setDropdownWidth(int width) {
        this.dropdownWidth = width;
    }

    public Catalog.Kind catalogKind() {
        return catalogKind;
    }

    private void refresh() {
        String q = getValue().trim();
        if (q.isEmpty() || !isFocused()) {
            matches = List.of();
            open = false;
            return;
        }
        List<String> found = filter(q);
        // 只有一个完全匹配时不必弹下拉
        if (found.size() == 1 && found.get(0).equalsIgnoreCase(q)) {
            matches = List.of();
            open = false;
            return;
        }
        matches = found;
        selected = 0;
        scroll = 0;
        open = !found.isEmpty();
    }

    private List<String> filter(String query) {
        if (catalogKind == null) {
            return RegistryIds.filter(pool, query, 64);
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        List<String> prefix = new ArrayList<>();
        List<String> contains = new ArrayList<>();
        for (String id : pool) {
            int rank = Catalog.matchRank(catalogKind, id, q);
            if (rank == 0) {
                prefix.add(id);
                if (prefix.size() >= 64) break;
            } else if (rank == 1) {
                contains.add(id);
            }
        }
        List<String> out = new ArrayList<>(Math.min(64, prefix.size() + contains.size()));
        out.addAll(prefix);
        for (String id : contains) {
            if (out.size() >= 64) break;
            out.add(id);
        }
        return out;
    }

    // ── 下拉几何 ────────────────────────────────────────────────────────────

    public boolean isDropdownOpen() {
        return open && !matches.isEmpty();
    }

    private int rowHeight() {
        if (catalogKind == null) return ROW_H_DEFAULT;
        return catalogKind == Catalog.Kind.ITEM ? ROW_H_ITEM : ROW_H_DESC;
    }

    private int maxVisible() {
        if (catalogKind == null) return 7;
        return catalogKind == Catalog.Kind.ITEM ? 7 : 5;
    }

    private int rowCount() {
        return Math.min(maxVisible(), matches.size());
    }

    private int dropX() { return getX(); }

    private int dropY() {
        int height = rowCount() * rowHeight();
        int below = getY() + getHeight();
        int screenHeight = Minecraft.getInstance().getWindow().getGuiScaledHeight();
        // 下方空间不足时翻到输入框上方
        if (below + height > screenHeight - 2) {
            int above = getY() - height;
            if (above >= 2) return above;
        }
        return below;
    }

    private int dropW() { return dropdownWidth > 0 ? dropdownWidth : getWidth(); }

    // ── 交互 ────────────────────────────────────────────────────────────────

    /** 由父 Screen 在分发鼠标事件前调用。返回 true 表示事件已被消费。 */
    public boolean handleClick(double mouseX, double mouseY) {
        if (!isDropdownOpen()) return false;
        int x = dropX();
        int y = dropY();
        if (mouseX < x || mouseX >= x + dropW()
                || mouseY < y || mouseY >= y + rowCount() * rowHeight()) {
            return false;
        }
        int row = (int) ((mouseY - y) / rowHeight());
        int idx = scroll + row;
        if (idx >= 0 && idx < matches.size()) {
            accept(idx);
        }
        return true;
    }

    /** 点击别处时关闭下拉。 */
    public void closeIfOutside(double mouseX, double mouseY) {
        if (isDropdownOpen() && !handleClick(mouseX, mouseY)) {
            open = false;
        }
    }

    public void accept(int index) {
        if (index < 0 || index >= matches.size()) return;
        setValue(matches.get(index));
        setCursorPosition(getValue().length());
        open = false;
    }

    private void move(int delta) {
        if (matches.isEmpty()) return;
        selected = Math.floorMod(selected + delta, matches.size());
        if (selected < scroll) scroll = selected;
        if (selected >= scroll + maxVisible()) scroll = selected - maxVisible() + 1;
    }

    @Override
    public void setFocused(boolean focused) {
        super.setFocused(focused);
        if (!focused) {
            // 失去焦点时收起下拉
            open = false;
            focusFromClick = false;
        } else if (focusFromClick) {
            // 玩家点击输入框获得焦点时才主动展开；打开界面 / 返回时的自动聚焦不展开
            focusFromClick = false;
            refresh();
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (isDropdownOpen()) {
            switch (event.key()) {
                case InputConstants.KEY_DOWN -> { move(1); return true; }
                case InputConstants.KEY_UP -> { move(-1); return true; }
                case InputConstants.KEY_TAB, InputConstants.KEY_RETURN -> { accept(selected); return true; }
                case InputConstants.KEY_ESCAPE -> { open = false; return true; }
                default -> { }
            }
        }
        boolean handled = super.keyPressed(event);
        // 编辑后（如退格）重新计算
        if (isFocused()) refresh();
        return handled;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        boolean handled = super.mouseClicked(event, doubleClick);
        if (handled) {
            if (isFocused()) {
                // 已经获得焦点时容器不会再调用 setFocused(true)，这里直接刷新
                refresh();
            } else {
                // 焦点由父容器在本方法返回后设置，见 setFocused(boolean)
                focusFromClick = true;
            }
        }
        return handled;
    }

    // ── 绘制 ────────────────────────────────────────────────────────────────

    /** 必须由父 Screen 在所有控件绘制完成后调用。 */
    public void renderDropdown(GuiGraphicsExtractor g, Font font, int mouseX, int mouseY) {
        if (!isDropdownOpen()) return;

        g.nextStratum();

        int x = dropX();
        int y = dropY();
        int w = dropW();
        int rowH = rowHeight();
        int rows = rowCount();

        g.fill(x, y, x + w, y + rows * rowH, 0xF0101010);
        g.outline(x, y, w, rows * rowH, Panel.BORDER);

        for (int i = 0; i < rows; i++) {
            int idx = scroll + i;
            if (idx >= matches.size()) break;

            int ry = y + i * rowH;
            boolean hovered = mouseX >= x && mouseX < x + w && mouseY >= ry && mouseY < ry + rowH;
            int bg = (idx == selected) ? 0x80304070 : (hovered ? 0x40FFFFFF : 0);
            if (bg != 0) {
                g.fill(x + 1, ry + 1, x + w - 1, ry + rowH - 1, bg);
            }
            drawRow(g, font, matches.get(idx), x, ry, w);
        }
    }

    private void drawRow(GuiGraphicsExtractor g, Font font, String id, int x, int ry, int w) {
        int tx = x + 3;

        if (catalogKind == null) {
            g.text(font, Component.literal(id), tx, ry + 2, Panel.VALUE, false);
            return;
        }

        if (catalogKind == Catalog.Kind.ITEM) {
            ItemStack icon = Catalog.icon(id);
            if (!icon.isEmpty()) {
                g.item(icon, x + 2, ry + 1);
                tx = x + 22;
            }
        }

        Catalog.Entry entry = Catalog.find(catalogKind, id);
        if (entry == null) {
            g.text(font, Component.literal(id), tx, ry + 2, Panel.VALUE, false);
            return;
        }

        g.text(font, entry.name(), tx, ry + 2, Panel.VALUE, false);
        int nameW = font.width(entry.name());
        int idX = tx + nameW + 6;
        int room = x + w - 4 - idX;
        if (room > 12) {
            String idText = font.plainSubstrByWidth(id, room);
            g.text(font, Component.literal(idText), idX, ry + 2, Panel.HINT, false);
        }

        if (rowHeight() > ROW_H_ITEM) {
            String d = entry.description();
            if (!d.isEmpty()) {
                String clipped = font.plainSubstrByWidth(d, x + w - 4 - tx);
                g.text(font, Component.literal(clipped), tx, ry + 13, Panel.DESC, false);
            }
        }
    }
}
