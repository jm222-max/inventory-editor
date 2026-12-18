package com.inveditor.client;

import com.inveditor.client.ui.Catalog;
import com.inveditor.client.ui.Panel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * 物品检索界面：输入关键字实时过滤全部物品，点击行即选中。
 * 另外提供「收藏」与「最近」两个页签，数据来自 {@link Favorites}。
 *
 * 每行显示物品图标、注册名与本地化名称；检索同时匹配注册名与中文名称。
 * 选中 / 取消都会通过 {@link ItemEditScreen#returnFromSubScreen(ItemStack)}
 * 回到主编辑界面（保留物品栏开启）。
 */
public class ItemPickerScreen extends Screen {

    private static final int GUI_W = 340;
    private static final int GUI_H = 244;
    private static final int ROW_H = 18;
    private static final int VISIBLE_ROWS = 8;

    private final ItemEditScreen parent;
    private final ItemStack carryStack;

    private EditBox searchBox;
    private int tab = 0;                 // 0=全部 1=收藏 2=最近
    private List<String> shown = List.of();
    private int scroll = 0;
    private int hoveredRow = -1;

    public ItemPickerScreen(ItemEditScreen parent, ItemStack carryStack) {
        super(Component.translatable("screen.inveditor.picker"));
        this.parent = parent;
        this.carryStack = carryStack;
    }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - GUI_H) / 2; }

    private int listX() { return left() + 6; }
    private int listY() { return top() + 62; }
    private int listW() { return GUI_W - 12; }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();

        this.searchBox = new EditBox(this.font, l + 6, t + 42, GUI_W - 12, 16,
                Component.translatable("inveditor.picker.search"));
        this.searchBox.setMaxLength(64);
        this.searchBox.setHint(Component.translatable("inveditor.catalog.item.hint"));
        this.searchBox.setResponder(s -> { scroll = 0; refresh(); });
        this.addRenderableWidget(this.searchBox);
        this.setInitialFocus(this.searchBox);

        // 页签
        String[] tabs = {"inveditor.picker.tab.all", "inveditor.picker.tab.fav", "inveditor.picker.tab.recent"};
        int tw = 88;
        for (int i = 0; i < tabs.length; i++) {
            final int idx = i;
            this.addRenderableWidget(Button.builder(
                    Component.translatable(tabs[i]),
                    b -> { tab = idx; scroll = 0; refresh(); })
                    .pos(l + 6 + i * (tw + 4), t + 20).size(tw, 16).build());
        }

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.back"),
                b -> backToEditor(carryStack))
                .pos(l + GUI_W - 70, t + GUI_H - 24).size(64, 18).build());

        refresh();
    }

    /** 重新计算当前页签下要显示的 ID 列表。 */
    private void refresh() {
        String q = this.searchBox == null ? "" : this.searchBox.getValue().trim();
        List<String> base = switch (tab) {
            case 1 -> Favorites.favorites();
            case 2 -> Favorites.history();
            default -> Catalog.entries(Catalog.Kind.ITEM).stream().map(Catalog.Entry::id).toList();
        };
        if (q.isEmpty()) {
            shown = base.size() <= 512 ? base : base.subList(0, 512);
        } else {
            shown = Catalog.searchIds(Catalog.Kind.ITEM, base, q, 512);
        }
        if (scroll > Math.max(0, shown.size() - VISIBLE_ROWS)) {
            scroll = Math.max(0, shown.size() - VISIBLE_ROWS);
        }
    }

    private void backToEditor(ItemStack stack) {
        parent.returnFromSubScreen(stack);
    }

    /** 选中某个物品 ID 并回到主编辑界面。 */
    private void pick(String id) {
        Identifier rl = Identifier.tryParse(id);
        if (rl == null) return;
        var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(rl);
        if (item == null || item == net.minecraft.world.item.Items.AIR) return;

        Favorites.pushHistory(id);

        ItemStack next;
        if (carryStack.isEmpty()) {
            next = new ItemStack(item);
        } else if (carryStack.getItem() == item) {
            next = carryStack.copy();
        } else {
            next = carryStack.transmuteCopy(item);
        }
        backToEditor(next);
    }

    // ── 渲染 ────────────────────────────────────────────────────────────────

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int l = left();
        int t = top();
        Panel.frame(g, l, t, GUI_W, GUI_H);
        Panel.title(g, this.font, this.title, l, t, GUI_W);

        // 列表底板
        int lx = listX();
        int ly = listY();
        int lw = listW();
        int lh = VISIBLE_ROWS * ROW_H;
        g.fill(lx, ly, lx + lw, ly + lh, 0x80000000);
        g.outline(lx, ly, lw, lh, Panel.SEPARATOR);

        hoveredRow = -1;
        if (mouseX >= lx && mouseX < lx + lw && mouseY >= ly && mouseY < ly + lh) {
            hoveredRow = (int) ((mouseY - ly) / ROW_H);
        }

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scroll + i;
            if (idx >= shown.size()) break;
            String id = shown.get(idx);
            int ry = ly + i * ROW_H;

            if (i == hoveredRow) {
                g.fill(lx + 1, ry + 1, lx + lw - 1, ry + ROW_H - 1, 0x40FFFFFF);
            }

            ItemStack icon = Catalog.icon(id);
            int tx = lx + 4;
            if (!icon.isEmpty()) {
                g.item(icon, lx + 3, ry + 1);
                tx = lx + 22;
            }

            g.text(this.font, Component.literal(id), tx, ry + 5, Panel.VALUE, false);

            Catalog.Entry entry = Catalog.find(Catalog.Kind.ITEM, id);
            if (entry != null) {
                int idW = this.font.width(id);
                int nameX = tx + idW + 6;
                int room = lx + lw - 16 - nameX;
                if (room > 12) {
                    String name = this.font.plainSubstrByWidth(entry.name().getString(), room);
                    g.text(this.font, Component.literal(name), nameX, ry + 5, Panel.HINT, false);
                }
            }

            if (Favorites.isFavorite(id)) {
                g.text(this.font, Component.literal("★"), lx + lw - 12, ry + 5, Panel.GOLD, false);
            }
        }

        if (shown.isEmpty()) {
            Panel.hint(g, this.font, Component.translatable("inveditor.picker.empty"),
                    lx + 6, ly + 5);
        }

        // 计数与滚动提示
        Panel.hint(g, this.font,
                Component.literal(shown.size() + (shown.size() >= 512 ? "+" : "")),
                l + GUI_W - 40, t + 48);

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    // ── 交互 ────────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (mx >= listX() && mx < listX() + listW()
                && my >= listY() && my < listY() + VISIBLE_ROWS * ROW_H) {
            int row = (int) ((my - listY()) / ROW_H);
            int idx = scroll + row;
            if (idx >= 0 && idx < shown.size()) {
                if (event.button() == 1) {
                    // 右键切换收藏
                    Favorites.toggleFavorite(shown.get(idx));
                } else {
                    pick(shown.get(idx));
                }
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int max = Math.max(0, shown.size() - VISIBLE_ROWS);
        scroll = (int) Math.max(0, Math.min(max, scroll - Math.signum(scrollY)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        switch (event.key()) {
            case com.mojang.blaze3d.platform.InputConstants.KEY_DOWN -> {
                int max = Math.max(0, shown.size() - VISIBLE_ROWS);
                scroll = Math.min(max, scroll + 1);
                return true;
            }
            case com.mojang.blaze3d.platform.InputConstants.KEY_UP -> {
                scroll = Math.max(0, scroll - 1);
                return true;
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
