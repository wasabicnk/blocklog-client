package com.example.blocklog;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Predicate;

public class BlockLogClient implements ClientModInitializer {
    private static final int PAGE_SIZE = 15;
    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    private static boolean inspect = false;
    private static String inspectPlayer = null;   // null = all players
    private static FabricClientCommandSource out;   // used to print to chat

    private static LiteralArgumentBuilder<FabricClientCommandSource> lit(String name) {
        return LiteralArgumentBuilder.literal(name);
    }

    private static <T> RequiredArgumentBuilder<FabricClientCommandSource, T> arg(String name, ArgumentType<T> type) {
        return RequiredArgumentBuilder.argument(name, type);
    }

    @Override
    public void onInitializeClient() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, mc) -> {
            var srv = mc.getCurrentServer();
            BlockLogStore.open(srv != null ? srv.ip : "singleplayer");
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> {
            var inspectCmd = lit("inspect")
                .executes(c -> toggleInspect(null))
                .then(arg("player", StringArgumentType.word())
                    .executes(c -> toggleInspect(StringArgumentType.getString(c, "player"))));

            var atCmd = lit("at")
                .then(arg("x", IntegerArgumentType.integer())
                    .then(arg("y", IntegerArgumentType.integer())
                        .then(arg("z", IntegerArgumentType.integer())
                            .executes(c -> { showAt(pos(c), null); return 1; })
                            .then(arg("player", StringArgumentType.word())
                                .executes(c -> { showAt(pos(c), StringArgumentType.getString(c, "player")); return 1; })))));

            var playerCmd = lit("player")
                .then(arg("name", StringArgumentType.word())
                    .executes(c -> { byPlayer(StringArgumentType.getString(c, "name"), 1); return 1; })
                    .then(arg("page", IntegerArgumentType.integer(1))
                        .executes(c -> {
                            byPlayer(StringArgumentType.getString(c, "name"), IntegerArgumentType.getInteger(c, "page"));
                            return 1;
                        })));

            var rangeCmd = lit("range")
                .then(arg("blocks", IntegerArgumentType.integer(1, 512))
                    .executes(c -> {
                        BlockLogger.attributionRange = IntegerArgumentType.getInteger(c, "blocks");
                        msg("Attribution range: " + BlockLogger.attributionRange + " blocks");
                        return 1;
                    }));

            var clearCmd = lit("clear").executes(c -> {
                BlockLogStore.clear();
                msg("Log cleared.");
                return 1;
            });

            dispatcher.register(lit("blocklog").requires(s -> { out = s; return true; })       
                .then(inspectCmd)
                .then(atCmd)
                .then(playerCmd)
                .then(rangeCmd)
                .then(clearCmd));
        });

        AttackBlockCallback.EVENT.register((player, world, hand, pos, dir) -> {
            if (inspect && world.isClientSide()) { showAt(pos, inspectPlayer); return InteractionResult.FAIL; }
            return InteractionResult.PASS;
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (inspect && world.isClientSide()) { showAt(hit.getBlockPos(), inspectPlayer); return InteractionResult.FAIL; }
            return InteractionResult.PASS;
        });
    }

    private static BlockPos pos(CommandContext<FabricClientCommandSource> c) {
        return new BlockPos(IntegerArgumentType.getInteger(c, "x"),
                IntegerArgumentType.getInteger(c, "y"), IntegerArgumentType.getInteger(c, "z"));
    }

    private static int toggleInspect(String player) {
        if (player == null && inspect) { inspect = false; inspectPlayer = null; msg("Inspector: OFF"); return 1; }
        inspect = true; inspectPlayer = player;
        msg("Inspector: ON - " + (player == null ? "all players" : "player " + player) + ". Click a block.");
        return 1;
    }

    private static void showAt(BlockPos p, String player) {
        ClientLevel lvl = Minecraft.getInstance().level;
        if (lvl == null) return;
        String dim = BlockLogger.dimOf(lvl);
        Predicate<BlockLogEntry> f = e -> e.dim().equals(dim)
                && e.x() == p.getX() && e.y() == p.getY() && e.z() == p.getZ()
                && (player == null || e.player().equalsIgnoreCase(player));
        List<BlockLogEntry> list = BlockLogStore.query(f);
        msg("--- BlockLog " + p.getX() + " " + p.getY() + " " + p.getZ()
                + (player != null ? " [" + player + "]" : "") + " : " + list.size() + " entries ---");
        if (list.isEmpty()) msg("No placed/broken records seen for this block.");
        for (BlockLogEntry e : list) msg(fmt(e, false));
    }

    private static void byPlayer(String name, int page) {
        List<BlockLogEntry> list = BlockLogStore.query(e -> e.player().equalsIgnoreCase(name));
        int pages = Math.max(1, (list.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(page, pages);
        msg("--- BlockLog player " + name + " : " + list.size() + " entries, page " + page + "/" + pages + " ---");
        for (int i = (page - 1) * PAGE_SIZE; i < Math.min(list.size(), page * PAGE_SIZE); i++)
            msg(fmt(list.get(i), true));
    }

    private static String fmt(BlockLogEntry e, boolean withPos) {
        String what = e.action().equals("placed") ? e.newBlock()
                    : e.action().equals("broke") ? e.oldBlock() : e.oldBlock() + " -> " + e.newBlock();
        return TIME.format(java.time.Instant.ofEpochMilli(e.time())) + " | " + e.player() + " " + e.action() + " " + what
                + (withPos ? " (" + e.x() + " " + e.y() + " " + e.z() + ")" : "");
    }

       private static void msg(String s) {
        if (out != null) out.sendFeedback(Component.literal(s));
    }
}
