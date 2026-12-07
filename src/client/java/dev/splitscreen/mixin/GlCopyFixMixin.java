package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.backend.opengl.DirectStateAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla bug: GL copyTextureToTexture hands width/height to glBlitFramebuffer as the end corner,
 * so any copy with a non-zero offset is empty. Vanilla only copies at (0,0); tiling viewports doesn't.
 * The Vulkan backend already does this right.
 */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlCommandEncoder")
abstract class GlCopyFixMixin {
	@WrapOperation(method = "copyTextureToTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/backend/opengl/DirectStateAccess;blitFrameBuffers(IIIIIIIIIIII)V"))
	private void ss$endCorner(DirectStateAccess dsa, int src, int dst, int sx, int sy, int w, int h, int dx, int dy, int w2, int h2, int mask, int filter, Operation<Void> original) {
		original.call(dsa, src, dst, sx, sy, sx + w, sy + h, dx, dy, dx + w2, dy + h2, mask, filter);
	}
}
