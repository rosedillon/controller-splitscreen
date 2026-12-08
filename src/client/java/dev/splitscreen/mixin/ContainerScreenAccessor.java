package dev.splitscreen.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
	@Accessor("leftPos") int ss$leftPos();
	@Accessor("topPos") int ss$topPos();
	@Accessor("imageHeight") int ss$imageHeight();
	@Accessor("imageWidth") int ss$imageWidth();
	@Invoker("slotClicked") void ss$slotClicked(@org.jspecify.annotations.Nullable Slot slot, int slotId, int button, ContainerInput input);
}
