package com.example.blocklog;

import com.google.gson.Gson;
import net.fabricmc.loader.api.FabricLoader;

import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

public final class BlockLogStore {
    private static final Gson GSON = new Gson();
    private static final List<BlockLogEntry> ENTRIES = new ArrayList<>();
    private static Path file;

    public static synchronized void open(String serverKey) {
        ENTRIES.clear();
        try {
            Path dir = FabricLoader.getInstance().getConfigDir().resolve("blocklog");
            Files.createDirectories(dir);
            file = dir.resolve(serverKey.replaceAll("[^a-zA-Z0-9._-]", "_") + ".jsonl");
            if (Files.exists(file)) {
                for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                    try { ENTRIES.add(GSON.fromJson(line, BlockLogEntry.class)); } catch (Exception ignored) {}
                }
            }
        } catch (Exception e) { file = null; e.printStackTrace(); }
    }

    public static synchronized void add(BlockLogEntry e) {
        ENTRIES.add(e);
        if (file == null) return;
        try (BufferedWriter w = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            w.write(GSON.toJson(e));
            w.newLine();
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    /** All matching entries, newest first. No time or distance limit. */
    public static synchronized List<BlockLogEntry> query(Predicate<BlockLogEntry> filter) {
        List<BlockLogEntry> out = new ArrayList<>();
        for (int i = ENTRIES.size() - 1; i >= 0; i--)
            if (filter.test(ENTRIES.get(i))) out.add(ENTRIES.get(i));
        return out;
    }

    public static synchronized void clear() {
        ENTRIES.clear();
        try { if (file != null) Files.deleteIfExists(file); } catch (Exception ignored) {}
    }
}
