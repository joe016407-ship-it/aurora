package dev.aurora.mixin;

import dev.aurora.Aurora;
import dev.aurora.Fx;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class RenderMixin {
    // zoom, and remember the real world fov so drawn effects line up
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void aurora$fov(Camera camera, float tickDelta, boolean changing, CallbackInfoReturnable<Float> cir) {
        if (!changing) return;
        float fov = cir.getReturnValueF() * Aurora.zoom(tickDelta);
        Fx.fov = fov;
        cir.setReturnValue(fov);
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    private void aurora$hurt(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
        if (Aurora.Mod.NOSHAKE.on) ci.cancel();
    }
}
