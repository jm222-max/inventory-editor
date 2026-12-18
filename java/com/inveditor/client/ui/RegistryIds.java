package com.inveditor.client.ui;

import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 各注册表的 ID 字符串池，用于输入框自动补全。
 * 惰性构建并缓存；附魔是动态注册表，需要当前世界，因此单独处理。
 */
public final class RegistryIds {

    private RegistryIds() {}

    private static List<String> items;
    private static List<String> effects;
    private static List<String> attributes;
    private static List<String> enchantments;

    public static List<String> items() {
        if (items == null) items = sorted(BuiltInRegistries.ITEM.keySet());
        return items;
    }

    public static List<String> effects() {
        if (effects == null) effects = sorted(BuiltInRegistries.MOB_EFFECT.keySet());
        return effects;
    }

    public static List<String> attributes() {
        if (attributes == null) attributes = sorted(BuiltInRegistries.ATTRIBUTE.keySet());
        return attributes;
    }

    /** 附魔为动态注册表，世界未加载时返回空列表。 */
    public static List<String> enchantments() {
        if (enchantments != null) return enchantments;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return List.of();
        enchantments = sorted(mc.level.registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).keySet());
        return enchantments;
    }

    /** 世界切换后需要让附魔缓存失效。 */
    public static void invalidateDynamic() {
        enchantments = null;
    }

    private static List<String> sorted(Set<Identifier> ids) {
        List<String> out = new ArrayList<>(ids.size());
        for (Identifier id : ids) out.add(id.toString());
        out.sort(null);
        return List.copyOf(out);
    }

    /**
     * 过滤 ID 池：先给前缀命中的，再补包含命中的。
     *
     * @param limit 最多返回条数
     */
    public static List<String> filter(List<String> pool, String query, int limit) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return List.of();

        List<String> out = new ArrayList<>(Math.min(limit, 32));

        for (String id : pool) {
            if (id.toLowerCase(Locale.ROOT).startsWith(q)) {
                out.add(id);
                if (out.size() >= limit) return out;
            }
        }
        for (String id : pool) {
            String lower = id.toLowerCase(Locale.ROOT);
            if (!lower.startsWith(q) && lower.contains(q)) {
                out.add(id);
                if (out.size() >= limit) return out;
            }
        }
        return out;
    }

    /** 是否是一个存在于给定池中的完整 ID。 */
    public static boolean isExact(List<String> pool, String query) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return false;
        for (String id : pool) {
            if (id.toLowerCase(Locale.ROOT).equals(q)) return true;
        }
        return false;
    }
}
