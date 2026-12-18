package com.inveditor.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** 所有编辑界面共用的配色与绘制助手。 */
public final class Panel {

    private Panel() {}

    public static final int BG        = 0xDD000000;
    public static final int BORDER    = 0xFFAAAAAA;
    public static final int SEPARATOR = 0xFF555555;
    public static final int LABEL     = 0xFFAAAAAA;
    public static final int TITLE     = 0xFFFFFFFF;
    public static final int VALUE     = 0xFFEEEEEE;
    public static final int HINT      = 0xFF777777;
    public static final int WARN      = 0xFFFF5555;
    public static final int GOLD      = 0xFFFFD700;
    public static final int OK        = 0xFF55FF55;
    /** 解释文本（附魔 / 药水效果 / 属性的说明） */
    public static final int DESC      = 0xFF9AD2FF;

    /** 列表行高 */
    public static final int ROW_H = 12;

    public static void frame(GuiGraphicsExtractor g, int left, int top, int w, int h) {
        g.fill(left, top, left + w, top + h, BG);
        g.outline(left, top, w, h, BORDER);
    }

    public static void title(GuiGraphicsExtractor g, Font font, Component title,
                             int left, int top, int w) {
        g.centeredText(font, title, left + w / 2, top + 8, TITLE);
    }

    public static void separator(GuiGraphicsExtractor g, int x0, int x1, int y) {
        g.fill(x0, y, x1, y + 1, SEPARATOR);
    }

    public static void label(GuiGraphicsExtractor g, Font font, Component text, int x, int y) {
        g.text(font, text, x, y, LABEL, false);
    }

    public static void value(GuiGraphicsExtractor g, Font font, Component text, int x, int y) {
        g.text(font, text, x, y, VALUE, false);
    }

    public static void hint(GuiGraphicsExtractor g, Font font, Component text, int x, int y) {
        g.text(font, text, x, y, HINT, false);
    }

    public static void warn(GuiGraphicsExtractor g, Font font, Component text, int x, int y) {
        g.text(font, text, x, y, WARN, false);
    }

    /** 解释文本（浅蓝色）。 */
    public static void info(GuiGraphicsExtractor g, Font font, Component text, int x, int y) {
        g.text(font, text, x, y, DESC, false);
    }

    /** 颜色转 #RRGGBB 文本。 */
    public static String hex(int rgb) {
        return String.format("%06X", rgb & 0xFFFFFF);
    }
}
