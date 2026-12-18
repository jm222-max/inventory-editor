package com.inveditor.client;

import com.inveditor.InventoryEditorMod;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 收藏夹与最近使用记录，持久化到 {@code config/inveditor/} 下的纯文本文件。
 * 每行一个物品 ID；读写失败只记录日志，不影响游戏。
 */
public final class Favorites {

    private Favorites() {}

    private static final int HISTORY_LIMIT = 40;

    private static final LinkedHashSet<String> FAVORITES = new LinkedHashSet<>();
    private static final List<String> HISTORY = new ArrayList<>();
    private static boolean loaded = false;

    private static Path dir() {
        return FMLPaths.CONFIGDIR.get().resolve("inveditor");
    }

    private static Path favFile() {
        return dir().resolve("favorites.txt");
    }

    private static Path histFile() {
        return dir().resolve("history.txt");
    }

    private static synchronized void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        FAVORITES.addAll(readLines(favFile()));
        HISTORY.addAll(readLines(histFile()));
    }

    private static List<String> readLines(Path p) {
        try {
            if (!Files.exists(p)) return List.of();
            List<String> out = new ArrayList<>();
            for (String line : Files.readAllLines(p, StandardCharsets.UTF_8)) {
                String s = line.trim();
                if (!s.isEmpty() && !s.startsWith("#")) out.add(s);
            }
            return out;
        } catch (IOException e) {
            InventoryEditorMod.LOGGER.warn("read {} failed", p, e);
            return List.of();
        }
    }

    private static void writeLines(Path p, Iterable<String> lines) {
        try {
            Files.createDirectories(dir());
            StringBuilder sb = new StringBuilder();
            for (String s : lines) sb.append(s).append('\n');
            Files.writeString(p, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            InventoryEditorMod.LOGGER.warn("write {} failed", p, e);
        }
    }

    // ── 收藏夹 ──────────────────────────────────────────────────────────────

    public static List<String> favorites() {
        ensureLoaded();
        return new ArrayList<>(FAVORITES);
    }

    public static boolean isFavorite(String id) {
        ensureLoaded();
        return FAVORITES.contains(id);
    }

    /** @return 操作后是否处于收藏状态 */
    public static boolean toggleFavorite(String id) {
        ensureLoaded();
        boolean now;
        if (FAVORITES.contains(id)) {
            FAVORITES.remove(id);
            now = false;
        } else {
            FAVORITES.add(id);
            now = true;
        }
        writeLines(favFile(), FAVORITES);
        return now;
    }

    // ── 历史记录 ────────────────────────────────────────────────────────────

    public static List<String> history() {
        ensureLoaded();
        return new ArrayList<>(HISTORY);
    }

    public static void pushHistory(String id) {
        if (id == null || id.isBlank()) return;
        ensureLoaded();
        HISTORY.remove(id);
        HISTORY.add(0, id);
        while (HISTORY.size() > HISTORY_LIMIT) {
            HISTORY.remove(HISTORY.size() - 1);
        }
        writeLines(histFile(), HISTORY);
    }
}
