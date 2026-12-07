package dev.splitscreen.mixin;

import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(CreativeModeInventoryScreen.class)
public interface CreativeScreenInvoker {
	@Accessor("selectedTab")
	static CreativeModeTab ss$selectedTab() {
		throw new AssertionError();
	}

	@Invoker("selectTab") void ss$selectTab(CreativeModeTab tab);
}
