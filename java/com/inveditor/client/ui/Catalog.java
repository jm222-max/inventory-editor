package com.inveditor.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 可检索注册表条目的统一目录。
 *
 * 每个条目包含：
 * - id：完整注册名，例如 {@code minecraft:sharpness}
 * - name：当前语言的本地化名称（原版语言文件）
 * - description：本模组补充的解释文本（见 {@code inveditor.desc.*} 语言键）
 *
 * 物品条目额外提供图标（{@link #icon(String)}）。
 * 附魔是动态注册表，世界切换后缓存会自动失效。
 */
public final class Catalog {

    private Catalog() {}

    public enum Kind {
        ITEM("item"),
        ENCHANTMENT("enchantment"),
        EFFECT("effect"),
        ATTRIBUTE("attribute");

        /** 语言键中的类别段，例如 inveditor.desc.enchantment.minecraft.sharpness */
        public final String key;
        public final String titleKey;
        public final String searchHintKey;

        Kind(String key) {
            this.key = key;
            this.titleKey = "inveditor.catalog." + key;
            this.searchHintKey = "inveditor.catalog." + key + ".hint";
        }
    }

    public record Entry(String id, Component name, String description) {
        public boolean hasDescription() {
            return !description.isEmpty();
        }
    }

    private static final EnumMap<Kind, List<Entry>> ENTRIES = new EnumMap<>(Kind.class);
    private static final EnumMap<Kind, Map<String, Entry>> BY_ID = new EnumMap<>(Kind.class);
    private static final Map<String, ItemStack> ICONS = new HashMap<>();
    /** 附魔缓存对应的注册表实例，用于世界切换后失效。 */
    private static RegistryAccess enchantAccess;

    // ── 条目构建 ────────────────────────────────────────────────────────────

    public static List<Entry> entries(Kind kind) {
        List<Entry> cached = ENTRIES.get(kind);
        if (cached != null) {
            if (kind != Kind.ENCHANTMENT || !enchantCacheStale()) return cached;
        }
        List<Entry> built = switch (kind) {
            case ITEM -> buildItems();
            case ENCHANTMENT -> buildEnchantments();
            case EFFECT -> buildEffects();
            case ATTRIBUTE -> buildAttributes();
        };
        ENTRIES.put(kind, built);
        Map<String, Entry> byId = new HashMap<>(built.size() * 2);
        for (Entry e : built) byId.put(e.id(), e);
        BY_ID.put(kind, byId);
        if (kind == Kind.ENCHANTMENT) {
            Minecraft mc = Minecraft.getInstance();
            enchantAccess = mc.level == null ? null : mc.level.registryAccess();
        }
        return built;
    }

    private static boolean enchantCacheStale() {
        Minecraft mc = Minecraft.getInstance();
        RegistryAccess now = mc.level == null ? null : mc.level.registryAccess();
        return now != enchantAccess;
    }

    private static List<Entry> buildItems() {
        List<Entry> out = new ArrayList<>(BuiltInRegistries.ITEM.size());
        for (Identifier id : BuiltInRegistries.ITEM.keySet()) {
            Item item = BuiltInRegistries.ITEM.getValue(id);
            if (item == null || item == Items.AIR) continue;
            out.add(new Entry(id.toString(), Component.translatable(item.getDescriptionId()), ""));
        }
        out.sort(Comparator.comparing(Entry::id));
        return List.copyOf(out);
    }

    private static List<Entry> buildEnchantments() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return List.of();
        Registry<Enchantment> reg = mc.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        List<Entry> out = new ArrayList<>();
        for (Identifier id : reg.keySet()) {
            Enchantment ench = reg.getValue(id);
            if (ench == null) continue;
            out.add(new Entry(id.toString(), ench.description(), desc(Kind.ENCHANTMENT, id)));
        }
        out.sort(Comparator.comparing(Entry::id));
        return List.copyOf(out);
    }

    private static List<Entry> buildEffects() {
        List<Entry> out = new ArrayList<>();
        for (Identifier id : BuiltInRegistries.MOB_EFFECT.keySet()) {
            MobEffect effect = BuiltInRegistries.MOB_EFFECT.getValue(id);
            if (effect == null) continue;
            out.add(new Entry(id.toString(), effect.getDisplayName(), desc(Kind.EFFECT, id)));
        }
        out.sort(Comparator.comparing(Entry::id));
        return List.copyOf(out);
    }

    private static List<Entry> buildAttributes() {
        List<Entry> out = new ArrayList<>();
        for (Identifier id : BuiltInRegistries.ATTRIBUTE.keySet()) {
            Attribute attr = BuiltInRegistries.ATTRIBUTE.getValue(id);
            if (attr == null) continue;
            out.add(new Entry(id.toString(),
                    Component.translatable(attr.getDescriptionId()), desc(Kind.ATTRIBUTE, id)));
        }
        out.sort(Comparator.comparing(Entry::id));
        return List.copyOf(out);
    }

    /** 取本模组为某个注册项提供的解释文本；没有则返回空串。 */
    private static String desc(Kind kind, Identifier id) {
        String key = "inveditor.desc." + kind.key + "." + id.getNamespace() + "." + id.getPath();
        return I18n.exists(key) ? I18n.get(key) : "";
    }

    // ── 单条查询 ────────────────────────────────────────────────────────────

    public static Entry find(Kind kind, String id) {
        if (id == null) return null;
        entries(kind);
        Map<String, Entry> m = BY_ID.get(kind);
        return m == null ? null : m.get(id);
    }

    /** 本地化名称；找不到条目时返回 {@code null}。 */
    public static Component name(Kind kind, String id) {
        Entry e = find(kind, id);
        return e == null ? null : e.name();
    }

    /** 解释文本组件；没有解释时返回 {@code null}。 */
    public static Component description(Kind kind, String id) {
        Entry e = find(kind, id);
        if (e == null || e.description().isEmpty()) return null;
        return Component.literal(e.description());
    }

    /** 物品图标。仅对 {@link Kind#ITEM} 有意义，其它类别返回空物品。 */
    public static ItemStack icon(String id) {
        if (id == null) return ItemStack.EMPTY;
        return ICONS.computeIfAbsent(id, k -> {
            Identifier rl = Identifier.tryParse(k);
            if (rl == null) return ItemStack.EMPTY;
            Item item = BuiltInRegistries.ITEM.getValue(rl);
            if (item == null || item == Items.AIR) return ItemStack.EMPTY;
            try {
                return new ItemStack(item);
            } catch (Throwable t) {
                // 注册表组件尚未绑定时（不应发生）静默降级
                return ItemStack.EMPTY;
            }
        });
    }

    // ── 检索 ────────────────────────────────────────────────────────────────

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * 返回匹配等级：0 = 前缀命中，1 = 包含命中，-1 = 不匹配。
     * 同时匹配注册名、本地化名称与解释文本。
     */
    public static int matchRank(Kind kind, String id, String query) {
        String q = normalize(query);
        if (q.isEmpty()) return 0;
        Entry e = find(kind, id);
        String name = e == null ? "" : e.name().getString();
        String desc = e == null ? "" : e.description();
        return rank(id, name, desc, q);
    }

    private static int rank(String id, String name, String desc, String q) {
        String lid = id.toLowerCase(Locale.ROOT);
        String lname = name.toLowerCase(Locale.ROOT);
        String ldesc = desc.toLowerCase(Locale.ROOT);
        if (lid.startsWith(q) || lname.startsWith(q)) return 0;
        if (lid.contains(q) || lname.contains(q) || ldesc.contains(q)) return 1;
        return -1;
    }

    public static List<Entry> search(Kind kind, String query, int limit) {
        List<Entry> all = entries(kind);
        String q = normalize(query);
        if (q.isEmpty()) {
            return all.size() <= limit ? all : all.subList(0, limit);
        }
        List<Entry> prefix = new ArrayList<>();
        List<Entry> contains = new ArrayList<>();
        for (Entry e : all) {
            int r = rank(e.id(), e.name().getString(), e.description(), q);
            if (r == 0) {
                prefix.add(e);
                if (prefix.size() >= limit) break;
            } else if (r == 1) {
                contains.add(e);
            }
        }
        List<Entry> out = new ArrayList<>(Math.min(limit, prefix.size() + contains.size()));
        out.addAll(prefix);
        for (Entry e : contains) {
            if (out.size() >= limit) break;
            out.add(e);
        }
        return out;
    }

    /** 在给定 ID 子集内检索（用于收藏 / 最近页签），保持原有顺序。 */
    public static List<String> searchIds(Kind kind, List<String> ids, String query, int limit) {
        String q = normalize(query);
        List<String> prefix = new ArrayList<>();
        List<String> contains = new ArrayList<>();
        for (String id : ids) {
            int r = matchRank(kind, id, q);
            if (r < 0) continue;
            if (r == 0) {
                prefix.add(id);
                if (prefix.size() >= limit) break;
            } else {
                contains.add(id);
            }
        }
        List<String> out = new ArrayList<>(Math.min(limit, prefix.size() + contains.size()));
        out.addAll(prefix);
        for (String id : contains) {
            if (out.size() >= limit) break;
            out.add(id);
        }
        return out;
    }
}
