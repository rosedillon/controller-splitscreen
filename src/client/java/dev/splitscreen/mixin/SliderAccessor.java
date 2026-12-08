package dev.splitscreen.mixin;

import net.minecraft.client.gui.components.AbstractSliderButton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractSliderButton.class)
public interface SliderAccessor {
	@Accessor("canChangeValue") boolean ss$canChange();
	@Accessor("canChangeValue") void ss$setCanChange(boolean on);
}
