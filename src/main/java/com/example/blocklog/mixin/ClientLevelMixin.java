package com.example.blocklog.mixin;

import com.example.blocklog.BlockLogger;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientLevel.class)
public abstract class ClientLevelMixin {
    // Called when the server sends a block update / section update.
    @Inject(method = "setServerVerifiedBlockState", at = @At("HEAD"))
    private void blocklog$onServerBlock(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        BlockLogger.onBlockChange((ClientLevel) (Object) this, pos.immutable(), state);
    }
}
