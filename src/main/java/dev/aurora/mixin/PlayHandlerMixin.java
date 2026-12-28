package dev.aurora.mixin;

import dev.aurora.Ghost;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public class PlayHandlerMixin {
    // server moves you: leave the ghost world first
    @Inject(method = "onPlayerPositionLook", at = @At("HEAD"))
    private void aurora$pos(PlayerPositionLookS2CPacket p, CallbackInfo ci) {
        if (MinecraftClient.getInstance().isOnThread()) Ghost.exit("server moved you");
    }

    @Inject(method = "onPlayerRespawn", at = @At("HEAD"))
    private void aurora$respawn(PlayerRespawnS2CPacket p, CallbackInfo ci) {
        if (MinecraftClient.getInstance().isOnThread()) Ghost.exit("respawn");
    }
}
