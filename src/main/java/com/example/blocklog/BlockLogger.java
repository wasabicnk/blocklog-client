package com.example.blocklog;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockLogger {
    /** Max distance (blocks) between a changed block and the player it is attributed to. */
    public static volatile double attributionRange = 8.0;

    public static void onBlockChange(ClientLevel level, BlockPos pos, BlockState now) {
        BlockState old = level.getBlockState(pos);
        if (old == now) return;
        if (old.getBlock() == now.getBlock()) return;   // state-only change (redstone, growth...)
        if (old.getBlock() instanceof LiquidBlock || now.getBlock() instanceof LiquidBlock) return;

        String action;
        if (old.isAir() && !now.isAir()) action = "placed";
        else if (!old.isAir() && now.isAir()) action = "broke";
        else action = "replaced";

        String who = "?";
        double best = attributionRange * attributionRange;
        for (Player p : level.players()) {
            double d = p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (d < best) { best = d; who = p.getName().getString(); }
        }

        BlockLogStore.add(new BlockLogEntry(System.currentTimeMillis(), dimOf(level),
                pos.getX(), pos.getY(), pos.getZ(), who, action,
                BuiltInRegistries.BLOCK.getKey(old.getBlock()).toString(),
                BuiltInRegistries.BLOCK.getKey(now.getBlock()).toString()));
    }

    public static String dimOf(ClientLevel level) {
        String s = level.dimension().toString();
        int i = s.lastIndexOf("/ ");
        return (i >= 0 ? s.substring(i + 2) : s).replace("]", "").trim();
    }
}
