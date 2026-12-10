package com.example.blocklog;

public record BlockLogEntry(long time, String dim, int x, int y, int z,
                            String player, String action, String oldBlock, String newBlock) {}
