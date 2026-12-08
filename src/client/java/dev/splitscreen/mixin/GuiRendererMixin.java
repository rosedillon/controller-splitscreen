package dev.splitscreen.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.splitscreen.Figure;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The game draws GUI entities through one offscreen texture, so two in the same frame both show whichever was
 * drawn last. Vanilla never shows two at once; our screens show several figures side by side, so each figure
 * slot gets a renderer (and texture) of its own.
 */
@Mixin(GuiRenderer.class)
abstract class GuiRendererMixin {
	@Unique private final GuiEntityRenderer[] ss$figures = new GuiEntityRenderer[Figure.SLOTS];

	@WrapOperation(method = "preparePictureInPictureState", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
	private Object ss$figureRenderer(Map<?, ?> renderers, Object type, Operation<Object> original, @Local(argsOnly = true) PictureInPictureRenderState state) {
		int slot = state instanceof GuiEntityRenderState e ? Figure.slotOf(e.renderState()) : -1;
		if (slot < 0) return original.call(renderers, type);
		if (this.ss$figures[slot] == null) this.ss$figures[slot] = new GuiEntityRenderer(Minecraft.getInstance().getEntityRenderDispatcher());
		return this.ss$figures[slot];
	}

	@Inject(method = "close", at = @At("TAIL"))
	private void ss$closeFigures(CallbackInfo ci) {
		for (GuiEntityRenderer r : this.ss$figures) if (r != null) r.close();
	}
}
