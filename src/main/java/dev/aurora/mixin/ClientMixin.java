package dev.aurora.mixin;

import dev.aurora.Aurora;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MinecraftClient.class)
public class ClientMixin {
    @Inject(method = "hasOutline", at = @At("HEAD"), cancellable = true)
    private void aurora$esp(Entity e, CallbackInfoReturnable<Boolean> cir) {
        if (Aurora.Mod.ESP.on && e instanceof PlayerEntity && e != MinecraftClient.getInstance().player) cir.setReturnValue(true);
    }
}
