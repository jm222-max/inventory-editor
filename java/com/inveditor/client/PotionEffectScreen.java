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
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 药水效果编辑器：编辑 {@code potion_contents} 的自定义效果列表。
 * 保留原有的基础药水 / 自定义颜色 / 自定义名称不变。
 *
 * 效果输入框支持按注册名 / 中文名称 / 中文解释实时检索，
 * 「浏览」打开可检索的完整列表。
 */
public class PotionEffectScreen extends Screen {

    private static final int GUI_W = 340;
    private static final int GUI_H = 240;
    private static final int ROW_H = 14;
    private static final int MAX_ROWS = 8;

    private final ItemEditScreen parent;
    private final ItemStack workingStack;

    private final List<MobEffectInstance> effects = new ArrayList<>();

    private SuggestBox idBox;
    private EditBox durationBox;
    private EditBox amplifierBox;

    /** 重建控件时保留输入内容 */
    private String typedId = "";
    private String typedDuration = "200";
    private String typedAmplifier = "0";

    public PotionEffectScreen(ItemEditScreen parent, ItemStack stack) {
        super(Component.translatable("screen.inveditor.potion"));
        this.parent = parent;
        this.workingStack = stack;
        reload();
    }

    private int left() { return (this.width - GUI_W) / 2; }
    private int top()  { return (this.height - GUI_H) / 2; }

    private PotionContents current() {
        return workingStack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
    }

    private void reload() {
        effects.clear();
        effects.addAll(current().customEffects());
    }

    /** 用新的效果列表写回，保留其它字段。 */
    private void commit() {
        PotionContents c = current();
        workingStack.set(DataComponents.POTION_CONTENTS,
                new PotionContents(c.potion(), c.customColor(), List.copyOf(effects), c.customName()));
    }

    @Override
    protected void init() {
        super.init();
        int l = left();
        int t = top();
        int x = l + 6;

        int listY = t + 42;
        for (int i = 0; i < effects.size() && i < MAX_ROWS; i++) {
            final int idx = i;
            this.addRenderableWidget(Button.builder(
                    Component.translatable("inveditor.button.remove"),
                    b -> { effects.remove(idx); commit(); rebuild(); })
                    .pos(l + GUI_W - 54, listY + i * ROW_H).size(48, 12).build());
        }

        this.idBox = new SuggestBox(this.font, x, t + 180, 150, 16,
                Component.translatable("inveditor.field.effect_id"));
        this.idBox.setMaxLength(128);
        this.idBox.setHint(Component.literal("minecraft:speed"));
        this.idBox.setCatalog(Catalog.Kind.EFFECT);
        this.idBox.setPool(RegistryIds.effects());
        this.idBox.setDropdownWidth(320);
        if (!typedId.isEmpty()) this.idBox.setValue(typedId);
        this.addRenderableWidget(this.idBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.browse"),
                b -> openPicker())
                .pos(x + 154, t + 180).size(44, 16).build());

        this.durationBox = new EditBox(this.font, x + 202, t + 180, 54, 16,
                Component.translatable("inveditor.field.duration"));
        this.durationBox.setMaxLength(7);
        this.durationBox.setValue(typedDuration.isBlank() ? "200" : typedDuration);
        this.addRenderableWidget(this.durationBox);

        this.amplifierBox = new EditBox(this.font, x + 260, t + 180, 50, 16,
                Component.translatable("inveditor.field.amplifier"));
        this.amplifierBox.setMaxLength(3);
        this.amplifierBox.setValue(typedAmplifier.isBlank() ? "0" : typedAmplifier);
        this.addRenderableWidget(this.amplifierBox);

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.add_effect"),
                b -> add())
                .pos(x, t + 210).size(82, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.clear_all"),
                b -> { effects.clear(); commit(); rebuild(); })
                .pos(x + 88, t + 210).size(82, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.translatable("inveditor.button.back"),
                b -> parent.returnFromSubScreen(workingStack))
                .pos(l + GUI_W - 86, t + 210).size(80, 20).build());
    }

    private void openPicker() {
        if (this.minecraft == null) return;
        this.minecraft.pushGuiLayer(new CatalogPickerScreen(Catalog.Kind.EFFECT,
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

        if (effects.isEmpty()) {
            Panel.hint(g, this.font, Component.translatable("inveditor.label.none"), x, listY + 3);
        } else {
            for (int i = 0; i < effects.size() && i < MAX_ROWS; i++) {
                MobEffectInstance e = effects.get(i);
                String name = Component.translatable(e.getDescriptionId()).getString();
                String line = name + "  " + (e.getAmplifier() + 1)
                        + "  " + (e.getDuration() / 20) + "s";
                g.text(this.font, Component.literal(line), x, listY + i * ROW_H + 3, Panel.VALUE, false);
            }
            if (effects.size() > MAX_ROWS) {
                Panel.hint(g, this.font, Component.literal("+" + (effects.size() - MAX_ROWS)),
                        x, listY + MAX_ROWS * ROW_H + 3);
            }
        }

        Panel.separator(g, x, l + GUI_W - 6, t + 164);
        Panel.label(g, this.font, Component.translatable("inveditor.label.effect_add"), x, t + 166);

        // 当前输入 ID 的中文解释
        String typed = idBox.getValue().trim();
        Component desc = typed.isEmpty() ? null : Catalog.description(Catalog.Kind.EFFECT, typed);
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

    private void add() {
        Identifier id = Identifier.tryParse(idBox.getValue().trim());
        if (id == null || !BuiltInRegistries.MOB_EFFECT.containsKey(id)) return;
        MobEffect effect = BuiltInRegistries.MOB_EFFECT.getValue(id);
        if (effect == null) return;

        Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.get(id);
        if (holder.isEmpty()) return;

        int duration = parse(durationBox.getValue(), 200, 1, 1_000_000);
        int amplifier = parse(amplifierBox.getValue(), 0, 0, 255);
        durationBox.setValue(String.valueOf(duration));
        amplifierBox.setValue(String.valueOf(amplifier));

        effects.add(new MobEffectInstance(holder.get(), duration, amplifier));
        commit();
        rebuild();
    }

    private static int parse(String s, int fallback, int min, int max) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(s.trim())));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void rebuild() {
        if (idBox != null) typedId = idBox.getValue();
        if (durationBox != null) typedDuration = durationBox.getValue();
        if (amplifierBox != null) typedAmplifier = amplifierBox.getValue();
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
