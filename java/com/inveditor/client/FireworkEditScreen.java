package com.inveditor.client;

import com.inveditor.client.ui.Panel;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

import java.util.ArrayList;
import java.util.List;

/**
 * 烟花编辑器。
 *
 * 两种目标：
 * - 火箭（{@code fireworks}）：飞行时长 + 多个爆裂效果，可增删改
 * - 烟花之星（{@code firework_explosion}）：直接编辑单个爆裂效果
 */
public class FireworkEditScreen extends Screen {

    private static final int GUI_W = 340;
    private static final int GUI_H = 250;
    private static final int ROW_H = 14;
    private static final int MAX_ROWS = 6;

    private final ItemEditScreen parent;
    private final ItemStack workingStack;

    private boolean starMode;

    private final List<FireworkExplosion> explosions = new ArrayList<>();
    private int flight = 1;
    private int selected = -1;

    // 编辑中的字段
    private FireworkExplosion.Shape shape = FireworkExplosion.Shape.SMALL_BALL;
    private boolean trail;
    private boolean twinkle;

    private EditBox flightBox;
    private EditBox colorBox;
    private EditBox fadeBox;
    private Button shapeBtn;
    private Button trailBtn;
    private Button twinkleBtn;

    public FireworkEditScreen(ItemEditScreen parent, ItemStack stack) {
        super(Component.translatable("screen.inveditor.firework"));
        this.parent = parent;
        this.workingStack = stack;
        // 本身带 firework_explosion（烟花之星）时默认进入单效果模式
        this.starMode = stack.has(DataComponents.FIREWORK_EXPLOSION)
                && !stack.has(DataComponents.FIREWORKS);
        loadFromStack();
    }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - GUI_H) / 2; }

    private void loadFromStack() {
        explosions.clear();
        if (starMode) {
            FireworkExplosion e = workingStack.get(DataComponents.FIREWORK_EXPLOSION);
            applyToFields(e == null ? FireworkExplosion.DEFAULT : e);
        } else {
            Fireworks fw = workingStack.get(DataComponents.FIREWORKS);
            if (fw != null) {
                flight = fw.flightDuration();
                explosions.addAll(fw.explosions());
            }
            selected = explosions.isEmpty() ? -1 : 0;
            applyToFields(selected >= 0 ? explosions.get(selected) : FireworkExplosion.DEFAULT);
        }
    }

    private void applyToFields(FireworkExplosion e) {
        shape = e.shape();
        trail = e.hasTrail();
        twinkle = e.hasTwinkle();
    }

    /** 从编辑框与开关构造一个爆裂效果。 */
    private FireworkExplosion buildFromFields() {
        return new FireworkExplosion(shape, parseColors(colorBox), parseColors(fadeBox), trail, twinkle);
    }

    private static IntList parseColors(EditBox box) {
        if (box == null) return IntList.of();
        String raw = box.getValue().trim();
        if (raw.isEmpty()) return IntList.of();
        IntArrayList out = new IntArrayList();
        for (String part : raw.split("[,\\s]+")) {
            String v = part.replace("#", "").trim();
            if (v.isEmpty()) continue;
            try {
                out.add(Integer.parseInt(v, 16) & 0xFFFFFF);
            } catch (NumberFormatException ignored) { }
        }
        return out;
    }

    private static String formatColors(IntList list) {
        if (list == null || list.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(Panel.hex(list.getInt(i)));
        }
        return sb.toString();
    }

    private Component shapeLabel() {
        return Component.translatable("inveditor.field.shape").append(": ").append(shape.getName());
    }

    private Component trailLabel() {
        return Component.translatable("inveditor.field.trail").append(": ")
                .append(Component.translatable(trail ? "inveditor.toggle.on" : "inveditor.toggle.off"));
    }

    private Component twinkleLabel() {
        return Component.translatable("inveditor.field.twinkle").append(": ")
                .append(Component.translatable(twinkle ? "inveditor.toggle.on" : "inveditor.toggle.off"));
    }

    private Component modeLabel() {
        return Component.translatable(starMode
                ? "inveditor.firework.mode.star" : "inveditor.firework.mode.rocket");
    }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();
        int x = l + 6;

        this.addRenderableWidget(Button.builder(modeLabel(), b -> {
            starMode = !starMode;
            loadFromStack();
            rebuild();
        }).pos(x, t + 20).size(170, 16).build());

        if (!starMode) {
            this.flightBox = new EditBox(this.font, x + 232, t + 20, 56, 16,
                    Component.translatable("inveditor.field.flight"));
            this.flightBox.setMaxLength(3);
            this.flightBox.setValue(String.valueOf(flight));
            this.addRenderableWidget(this.flightBox);

            int listY = t + 44;
            for (int i = 0; i < explosions.size() && i < MAX_ROWS; i++) {
                final int idx = i;
                this.addRenderableWidget(Button.builder(
                        Component.literal(i == selected ? ">" : " "),
                        b -> { selected = idx; applyToFields(explosions.get(idx)); refreshFields(); })
                        .pos(x, listY + i * ROW_H).size(14, 12).build());
                this.addRenderableWidget(Button.builder(
                        Component.translatable("inveditor.button.remove"),
                        b -> { explosions.remove(idx); commit(); rebuild(); })
                        .pos(l + GUI_W - 54, listY + i * ROW_H).size(48, 12).build());
            }
        }

        // 编辑区
        this.shapeBtn = Button.builder(shapeLabel(), b -> {
            FireworkExplosion.Shape[] all = FireworkExplosion.Shape.values();
            shape = all[(shape.ordinal() + 1) % all.length];
            shapeBtn.setMessage(shapeLabel());
        }).pos(x, t + 144).size(104, 16).build();
        this.addRenderableWidget(this.shapeBtn);

        this.trailBtn = Button.builder(trailLabel(), b -> {
            trail = !trail;
            trailBtn.setMessage(trailLabel());
        }).pos(x + 109, t + 144).size(104, 16).build();
        this.addRenderableWidget(this.trailBtn);

        this.twinkleBtn = Button.builder(twinkleLabel(), b -> {
            twinkle = !twinkle;
            twinkleBtn.setMessage(twinkleLabel());
        }).pos(x + 218, t + 144).size(104, 16).build();
        this.addRenderableWidget(this.twinkleBtn);

        this.colorBox = new EditBox(this.font, x, t + 164, 158, 16,
                Component.translatable("inveditor.field.colors"));
        this.colorBox.setMaxLength(128);
        this.colorBox.setHint(Component.literal("FF0000,00FF00"));
        this.colorBox.setValue(formatColors(
                selected >= 0 && selected < explosions.size() ? explosions.get(selected).colors() : IntList.of()));
        this.addRenderableWidget(this.colorBox);

        this.fadeBox = new EditBox(this.font, x + 164, t + 164, 158, 16,
                Component.translatable("inveditor.field.fade_colors"));
        this.fadeBox.setMaxLength(128);
        this.fadeBox.setHint(Component.literal("FFFFFF"));
        this.fadeBox.setValue(formatColors(
                selected >= 0 && selected < explosions.size() ? explosions.get(selected).fadeColors() : IntList.of()));
        this.addRenderableWidget(this.fadeBox);

        int by = t + 186;
        if (!starMode) {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("inveditor.button.add_explosion"),
                    b -> { explosions.add(buildFromFields()); selected = explosions.size() - 1; commit(); rebuild(); })
                    .pos(x, by).size(100, 20).build());
            this.addRenderableWidget(Button.builder(
                    Component.translatable("inveditor.button.update_explosion"),
                    b -> {
                        if (selected >= 0 && selected < explosions.size()) {
                            explosions.set(selected, buildFromFields());
                            commit();
                            rebuild();
                        }
                    })
                    .pos(x + 105, by).size(100, 20).build());
        } else {
            this.addRenderableWidget(Button.builder(
                    Component.translatable("inveditor.button.apply_star"),
                    b -> { workingStack.set(DataComponents.FIREWORK_EXPLOSION, buildFromFields()); rebuild(); })
                    .pos(x, by).size(100, 20).build());
            this.addRenderableWidget(Button.builder(
                    Component.translatable("inveditor.button.clear_all"),
                    b -> { workingStack.remove(DataComponents.FIREWORK_EXPLOSION); rebuild(); })
                    .pos(x + 105, by).size(100, 20).build());
        }

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.back"),
                b -> {
                    // 星模式没有单独的提交时机，返回时一并写入
                    if (starMode) {
                        workingStack.set(DataComponents.FIREWORK_EXPLOSION, buildFromFields());
                    } else {
                        commit();
                    }
                    parent.returnFromSubScreen(workingStack);
                })
                .pos(l + GUI_W - 86, t + GUI_H - 26).size(80, 20).build());
    }

    /** 仅刷新编辑框内容，不重建控件。 */
    private void refreshFields() {
        if (selected >= 0 && selected < explosions.size()) {
            FireworkExplosion e = explosions.get(selected);
            applyToFields(e);
            shapeBtn.setMessage(shapeLabel());
            trailBtn.setMessage(trailLabel());
            twinkleBtn.setMessage(twinkleLabel());
            colorBox.setValue(formatColors(e.colors()));
            fadeBox.setValue(formatColors(e.fadeColors()));
        }
    }

    private void commit() {
        if (starMode) return;
        int f = parseFlight();
        workingStack.set(DataComponents.FIREWORKS, new Fireworks(f, List.copyOf(explosions)));
    }

    private int parseFlight() {
        try {
            return Math.max(0, Math.min(255, Integer.parseInt(flightBox.getValue().trim())));
        } catch (Exception e) {
            return flight;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        int l = left();
        int t = top();
        int x = l + 6;

        Panel.frame(g, l, t, GUI_W, GUI_H);
        Panel.title(g, this.font, this.title, l, t, GUI_W);
        if (!starMode) {
            Panel.label(g, this.font, Component.translatable("inveditor.field.flight"), x + 178, t + 24);
        }

        if (!starMode) {
            int listY = t + 44;
            if (explosions.isEmpty()) {
                Panel.hint(g, this.font, Component.translatable("inveditor.label.none"), x + 18, listY + 3);
            } else {
                for (int i = 0; i < explosions.size() && i < MAX_ROWS; i++) {
                    FireworkExplosion e = explosions.get(i);
                    String line = e.shape().getName().getString()
                            + "  [" + formatColors(e.colors()) + "]"
                            + (e.hasTrail() ? " T" : "")
                            + (e.hasTwinkle() ? " F" : "");
                    int color = (i == selected) ? Panel.GOLD : Panel.VALUE;
                    g.text(this.font, Component.literal(line), x + 18, listY + i * ROW_H + 3, color, false);
                }
            }
            if (selected < 0) {
                Panel.hint(g, this.font, Component.translatable("inveditor.firework.pick"),
                        x, t + 132);
            }
        } else {
            Panel.hint(g, this.font, Component.translatable("inveditor.firework.star_hint"), x, t + 44);
        }

        Panel.separator(g, x, l + GUI_W - 6, t + 138);
        super.extractRenderState(g, mouseX, mouseY, partialTick);
    }

    private void rebuild() {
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
