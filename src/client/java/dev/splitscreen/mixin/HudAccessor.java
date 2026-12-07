package dev.splitscreen.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.client.resources.WaypointStyleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Extra HUDs borrow player 1's loaded waypoint styles instead of reloading resources; the action bar for clearing and the test. */
@Mixin(Hud.class)
public interface HudAccessor {
	@Accessor("waypointStyles") WaypointStyleManager ss$waypointStyles();
	@Accessor("waypointStyles") @Mutable void ss$setWaypointStyles(WaypointStyleManager value);
	@Accessor("overlayMessageString") net.minecraft.network.chat.@org.jspecify.annotations.Nullable Component ss$overlayMessage();
	@Accessor("overlayMessageTime") void ss$setOverlayMessageTime(int value);
}
