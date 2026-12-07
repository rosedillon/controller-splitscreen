package dev.splitscreen.mixin;

import java.util.Map;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
	@Accessor("ALL")
	static Map<String, KeyMapping> ss$all() {
		throw new AssertionError();
	}

	@Accessor("clickCount") int ss$clickCount();
	@Accessor("clickCount") void ss$setClickCount(int value);
}
