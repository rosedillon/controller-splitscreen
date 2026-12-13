package dev.splitscreen;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileItem;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.jspecify.annotations.Nullable;

/**
 * Button hints that say what each button does right now, as the console editions show them: what the triggers
 * will do to whatever you're looking at with what you're holding, and in an inventory, what A, X and Y will do
 * with the slot under the pointer. Each player can turn them off.
 */
final class Hints {
	private Hints() {}

	// ---- in the world ----

	/** {button, label} pairs for the current player, most important first. */
	static List<Object[]> world(Ctx c) {
		Minecraft mc = Minecraft.getInstance();
		LocalPlayer player = mc.player;
		List<Object[]> out = new ArrayList<>();
		if (player == null || player.isSpectator()) return out;
		Profile p = c.profile();
		String use = use(mc, player);
		if (use != null) out.add(new Object[] {p.bind(Controls.Bind.USE), use});
		HitResult hit = mc.hitResult;
		if (hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) out.add(new Object[] {p.bind(Controls.Bind.ATTACK), "Mine"});
		else if (hit instanceof EntityHitResult e && e.getEntity() instanceof LivingEntity) out.add(new Object[] {p.bind(Controls.Bind.ATTACK), "Attack"});
		if (player.isPassenger()) out.add(new Object[] {p.bind(Controls.Bind.SNEAK), "Get off"});
		else if (player.isInWater()) out.add(new Object[] {p.bind(Controls.Bind.JUMP), "Swim up"});
		else if (player.getAbilities().flying) out.add(new Object[] {p.bind(Controls.Bind.JUMP), "Fly up"});
		else out.add(new Object[] {p.bind(Controls.Bind.JUMP), "Jump"});
		if (p.toggleSneak && c.sneakToggled && !player.isPassenger()) out.add(new Object[] {p.bind(Controls.Bind.SNEAK), "Stand up"});
		out.add(new Object[] {p.bind(Controls.Bind.INVENTORY), "Inventory"});
		return out;
	}

	/** What using (LT) would do: to the entity or block in the crosshair first, then with the item in hand. */
	private static @Nullable String use(Minecraft mc, LocalPlayer player) {
		ItemStack hand = player.getMainHandItem();
		HitResult hit = mc.hitResult;
		if (hit instanceof EntityHitResult e) {
			Entity t = e.getEntity();
			if (t instanceof AbstractVillager) return "Trade";
			if (t instanceof Animal a && a.isFood(hand)) return "Feed";
			if (t instanceof AbstractHorse) return "Ride";
			if (t instanceof Mob m && m.isSaddled()) return "Ride";
			if (t instanceof VehicleEntity) return t instanceof ContainerEntity && !(t instanceof AbstractBoat) ? "Open" : "Get in";
		}
		if (hit instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && mc.level != null) {
			BlockPos pos = b.getBlockPos();
			BlockState s = mc.level.getBlockState(pos);
			if (!player.isSecondaryUseActive()) { // sneaking places against a block instead of using it
				if (s.getBlock() instanceof BedBlock) return "Sleep";
				if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock) {
					return s.hasProperty(BlockStateProperties.OPEN) && s.getValue(BlockStateProperties.OPEN) ? "Close" : "Open";
				}
				if (s.getBlock() instanceof ButtonBlock) return "Press";
				if (s.getBlock() instanceof LeverBlock) return "Pull";
				if (s.getMenuProvider(mc.level, pos) != null) return "Open";
			}
			if (hand.getItem() instanceof BlockItem) return "Place";
			if (hand.getItem() instanceof BucketItem) return "Use";
		}
		return switch (hand.getUseAnimation()) {
			case EAT -> {
				var food = hand.get(DataComponents.FOOD);
				yield food == null || player.canEat(food.canAlwaysEat()) ? "Eat" : null;
			}
			case DRINK -> "Drink";
			case BLOCK -> "Block";
			case BOW -> "Draw";
			case CROSSBOW -> "Load";
			case TRIDENT, SPEAR -> "Throw";
			case SPYGLASS -> "Zoom";
			case TOOT_HORN -> "Play";
			case BRUSH -> "Brush";
			default -> hand.getItem() instanceof ProjectileItem ? "Throw" : hand.getItem() instanceof FishingRodItem ? "Cast"
				: hand.getItem() instanceof BucketItem ? "Use" : null;
		};
	}

	/**
	 * In-game hints in the bottom right corner, beside the hotbar, out of the way of chat on the left. Only drawn
	 * if there's room beside the hotbar in this view. above: how far up to start, to clear a join prompt.
	 */
	static void drawWorld(GuiGraphicsExtractor g, Ctx c, int width, int height, int above) {
		List<Object[]> hints = world(c);
		if (hints.isEmpty()) return;
		Font font = Minecraft.getInstance().font;
		int style = Gfx.style(c);
		int room = (width - 182) / 2 - 10;
		int y = height - 12 - Split.hudLift() - above;
		for (Object[] h : hints) {
			MutableComponent line = Component.empty().append(Gfx.button((Integer) h[0], style)).append(" " + h[1]);
			int w = font.width(line);
			if (w > room) return; // too narrow a view for these
			g.text(font, line, width - 4 - w, y, 0xFFFFFFFF, true);
			y -= 11;
		}
	}

	// ---- in an inventory ----

	/** What A, X, Y and the triggers do with the slot under the pointer and what's being carried. */
	static List<Object[]> inventory(Ctx c, AbstractContainerScreen<?> screen) {
		var acc = (dev.splitscreen.mixin.ContainerScreenAccessor) screen;
		ItemStack carried = screen.getMenu().getCarried();
		boolean creative = screen instanceof CreativeModeInventoryScreen;
		int x = (int) c.cursorX, y = (int) c.cursorY;
		Slot under = Menus.slotAt(screen, x, y);
		boolean outside = x < acc.ss$leftPos() || y < acc.ss$topPos() || x >= acc.ss$leftPos() + acc.ss$imageWidth() || y >= acc.ss$topPos() + acc.ss$imageHeight();
		List<Object[]> out = new ArrayList<>();
		String console = Station.name(c, screen);
		if (carried.isEmpty()) {
			if (under != null && under.hasItem()) {
				boolean result = !under.mayPlace(under.getItem()); // a result slot: crafting, smelting, trading...
				out.add(new Object[] {Pad.A, result ? "Take" : "Pick up"});
				if (!result) out.add(new Object[] {Pad.X, "Take half"});
				boolean equip = screen instanceof InventoryScreen && under.getItem().has(DataComponents.EQUIPPABLE) && under.getContainerSlot() < 36;
				out.add(new Object[] {Pad.Y, equip ? "Equip" : "Quick move"});
			}
			if (console != null) out.add(new Object[] {Pad.LT, console});
			out.add(new Object[] {Pad.B, "Close"});
			if (under != null && under.hasItem()) {
				out.add(new Object[] {Pad.RT, "Drop one"});
				if (!creative) out.add(new Object[] {Pad.RB, "Drop stack"});
			}
		} else {
			boolean many = carried.getCount() > 1;
			if (under == null) {
				if (outside) {
					out.add(new Object[] {Pad.A, many ? "Drop all" : "Drop"});
					if (many) out.add(new Object[] {Pad.X, "Drop one"});
				}
			} else if (!under.hasItem() || ItemStack.isSameItemSameComponents(under.getItem(), carried)) {
				if (under.mayPlace(carried)) {
					out.add(new Object[] {Pad.A, many ? "Place all" : "Place"});
					if (many) out.add(new Object[] {Pad.X, "Place one"});
				}
			} else if (under.mayPlace(carried)) {
				out.add(new Object[] {Pad.A, "Swap"});
			}
			out.add(new Object[] {Pad.B, "Close"});
			out.add(new Object[] {Pad.RT, "Drop one"});
			if (!creative && many) out.add(new Object[] {Pad.RB, "Drop all"});
		}
		if (creative) out.add(new Object[] {new int[] {Pad.LB, Pad.RB}, "Tab"});
		return out;
	}
}
