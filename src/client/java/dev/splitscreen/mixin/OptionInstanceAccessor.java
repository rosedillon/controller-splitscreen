package dev.splitscreen.mixin;

import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(OptionInstance.class)
public interface OptionInstanceAccessor {
	@Accessor("value") Object ss$value();
	@Accessor("value") void ss$setValue(Object value);
}
