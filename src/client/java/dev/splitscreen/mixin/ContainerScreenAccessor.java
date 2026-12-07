package dev.splitscreen.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos") int ss$leftPos();
	@Accessor("topPos") int ss$topPos();
	@Accessor("imageHeight") int ss$imageHeight();
}
