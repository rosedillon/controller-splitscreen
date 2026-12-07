package dev.splitscreen.mixin;

import com.mojang.blaze3d.platform.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The real window size, since WindowMixin makes the getters report the current player's viewport. */
@Mixin(Window.class)
public interface WindowAccessor {
	@Accessor("framebufferWidth") int ss$framebufferWidth();
	@Accessor("framebufferHeight") int ss$framebufferHeight();
	@Accessor("width") int ss$screenWidth();
	@Accessor("height") int ss$screenHeight();
}
