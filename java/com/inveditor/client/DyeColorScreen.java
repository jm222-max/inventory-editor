package com.inveditor.client;

import com.inveditor.client.ui.Panel;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/**
 * 染色编辑器（皮革护甲等可染色物品的 {@code dyed_color} 组件）。
 * 支持手写十六进制颜色，或点选 16 个染料预设色。
 */
public class DyeColorScreen extends Screen {

    private static final int GUI_W = 268;
    private static final int GUI_H = 176;
    private static final int SW = 29;     // 色块宽
    private static final int SH = 16;     // 色块高
    private static final int GAP = 2;
    private static final int COLS = 8;

    private final ItemEditScreen parent;
    private final ItemStack workingStack;

    private EditBox hexBox;
    private int currentRgb;

    public DyeColorScreen(ItemEditScreen parent, ItemStack stack) {
        super(Component.translatable("screen.inveditor.dye"));
        this.parent = parent;
        this.workingStack = stack;
        DyedItemColor existing = stack.get(DataComponents.DYED_COLOR);
        this.currentRgb = existing != null ? existing.rgb() : DyedItemColor.LEATHER_COLOR;
    }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - GUI_H) / 2; }

    private int gridX() { return left() + 6; }
    private int gridY() { return top() + 62; }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();

        this.hexBox = new EditBox(this.font, l + 6, t + 34, 80, 16,
                Component.translatable("inveditor.field.color"));
        this.hexBox.setMaxLength(6);
        this.hexBox.setValue(Panel.hex(currentRgb));
        this.hexBox.setResponder(s -> {
            Integer parsed = parseHex(s);
            if (parsed != null) currentRgb = parsed;
        });
        this.addRenderableWidget(this.hexBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.dye_clear"),
                b -> { workingStack.remove(DataComponents.DYED_COLOR); finish(); })
                .pos(l + 6, t + GUI_H - 26).size(80, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.back"),
                b -> {
                    workingStack.set(DataComponents.DYED_COLOR, new DyedItemColor(currentRgb));
                    finish();
                })
                .pos(l + GUI_W - 86, t + GUI_H - 26).size(80, 20).build());
    }

    private void finish() {
        parent.returnFromSubScreen(workingStack);
    }

    private static Integer parseHex(String s) {
        String v = s.trim().replace("#", "");
        if (v.isEmpty() || v.length() > 6) return null;
        try {
            return Integer.parseInt(v, 16) & 0xFFFFFF;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    // ── 渲染 ────────────────────────────────────────────────────────────────

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int l = left();
        int t = top();

        Panel.frame(g, l, t, GUI_W, GUI_H);
        Panel.title(g, this.font, this.title, l, t, GUI_W);
        Panel.label(g, this.font, Component.translatable("inveditor.field.color"), l + 6, t + 23);

        // 预览
        int pvX = l + 94;
        int pvY = t + 34;
        g.fill(pvX - 1, pvY - 1, pvX + 23, pvY + 17, Panel.BORDER);
        g.fill(pvX, pvY, pvX + 22, pvY + 16, 0xFF000000 | currentRgb);

        Panel.label(g, this.font, Component.translatable("inveditor.label.presets"), l + 6, t + 50);

        // 16 个染料预设
        DyeColor[] colors = DyeColor.values();
        for (int i = 0; i < colors.length; i++) {
            int cx = gridX() + (i % COLS) * (SW + GAP);
            int cy = gridY() + (i / COLS) * (SH + GAP);
            int rgb = colors[i].getTextColor();
            g.fill(cx, cy, cx + SW, cy + SH, 0xFF000000 | rgb);
            boolean hovered = mouseX >= cx && mouseX < cx + SW && mouseY >= cy && mouseY < cy + SH;
            g.outline(cx, cy, SW, SH, hovered ? Panel.TITLE : Panel.SEPARATOR);
        }

        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        DyeColor[] colors = DyeColor.values();
        for (int i = 0; i < colors.length; i++) {
            int cx = gridX() + (i % COLS) * (SW + GAP);
            int cy = gridY() + (i / COLS) * (SH + GAP);
            if (event.x() >= cx && event.x() < cx + SW && event.y() >= cy && event.y() < cy + SH) {
                currentRgb = colors[i].getTextColor();
                hexBox.setValue(Panel.hex(currentRgb));
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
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
