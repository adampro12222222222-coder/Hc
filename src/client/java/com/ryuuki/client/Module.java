package com.ryuuki.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.AxeItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SwordItem;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

public class Module {
	public enum Category {
		COMBAT("Combat"),
		MOVEMENT("Movement"),
		RENDER("Render"),
		MISC("Misc"),
		CONFIG("Config");

		public final String label;

		Category(String label) {
			this.label = label;
		}
	}

	public final String name;
	public final Category category;
	public final boolean singleplayerOnly;
	public boolean enabled = false;
	public int keyBind = -1;
	public double range = 4.2;
	public double cps = 10.0;
	private long lastAttackMs = 0L;
	private long lastCrystalMs = 0L;

	public Module(String name, Category category, boolean singleplayerOnly) {
		this.name = name;
		this.category = category;
		this.singleplayerOnly = singleplayerOnly;
	}

	public void toggle(MinecraftClient client) {
		if (singleplayerOnly && !client.isInSingleplayer() && !enabled) {
			return;
		}
		this.enabled = !this.enabled;
		if (!this.enabled && "Fly".equals(name) && client.player != null) {
			if (!client.player.isCreative() && !client.player.isSpectator()) {
				client.player.getAbilities().flying = false;
				client.player.getAbilities().allowFlying = false;
			}
		}
		RyuukiClient.saveConfig();
	}

	public void onTick(MinecraftClient client) {
		if (!enabled || client.player == null || client.world == null) {
			return;
		}
		if (singleplayerOnly && !client.isInSingleplayer()) {
			enabled = false;
			return;
		}

		switch (name) {
			case "Sprint" -> tickSprint(client);
			case "FullBright" -> tickFullBright(client);
			case "NoFall" -> tickNoFall(client);
			case "Speed" -> tickSpeed(client);
			case "Fly" -> tickFly(client);
			case "AutoTotem" -> tickAutoTotem(client);
			case "KillAura" -> tickKillAura(client);
			case "CrystalAura" -> tickCrystalAura(client);
			case "TriggerBot" -> tickTriggerBot(client);
			case "AutoShieldBreaker" -> tickAutoShieldBreaker(client);
			case "HitCrystal" -> tickHitCrystal(client);
			case "Velocity" -> tickVelocity(client);
			case "Criticals" -> tickCriticals(client);
			default -> {
			}
		}
	}

	private void tickSprint(MinecraftClient client) {
		if (client.player.input.movementForward > 0 && !client.player.horizontalCollision) {
			client.player.setSprinting(true);
		}
	}

	private void tickFullBright(MinecraftClient client) {
		client.options.getGamma().setValue(15.0);
	}

	private void tickNoFall(MinecraftClient client) {
		if (client.player.fallDistance > 2.5f && !client.player.isOnGround()) {
			client.player.setOnGround(true);
		}
	}

	private void tickSpeed(MinecraftClient client) {
		if (client.player.isOnGround() && (client.player.input.movementForward != 0 || client.player.input.movementSideways != 0)) {
			client.player.setVelocity(client.player.getVelocity().multiply(1.12, 1.0, 1.12));
		}
	}

	private void tickFly(MinecraftClient client) {
		if (!client.isInSingleplayer()) {
			enabled = false;
			return;
		}
		client.player.getAbilities().allowFlying = true;
		client.player.getAbilities().flying = true;
	}

	private void tickAutoTotem(MinecraftClient client) {
		ItemStack offhand = client.player.getOffHandStack();
		if (offhand.isOf(Items.TOTEM_OF_UNDYING)) {
			return;
		}
		for (int i = 0; i < 36; i++) {
			ItemStack stack = client.player.getInventory().getStack(i);
			if (stack.isOf(Items.TOTEM_OF_UNDYING)) {
				int slot = i < 9 ? i + 36 : i;
				client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId, slot, 0, SlotActionType.PICKUP, client.player);
				client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId, 45, 0, SlotActionType.PICKUP, client.player);
				if (!client.player.currentScreenHandler.getCursorStack().isEmpty()) {
					client.interactionManager.clickSlot(client.player.playerScreenHandler.syncId, slot, 0, SlotActionType.PICKUP, client.player);
				}
				break;
			}
		}
	}

	private void tickKillAura(MinecraftClient client) {
		long now = System.currentTimeMillis();
		long delayMs = (long) (1000.0 / Math.max(1.0, cps));
		if (now - lastAttackMs < delayMs) {
			return;
		}
		Entity target = null;
		double bestDist = range;
		for (Entity entity : client.world.getEntities()) {
			if (entity == client.player || !(entity instanceof LivingEntity living) || !living.isAlive()) {
				continue;
			}
			if (!(entity instanceof PlayerEntity)) {
				continue;
			}
			double dist = client.player.distanceTo(entity);
			if (dist <= bestDist) {
				bestDist = dist;
				target = entity;
			}
		}
		if (target != null && client.interactionManager != null) {
			client.interactionManager.attackEntity(client.player, target);
			client.player.swingHand(Hand.MAIN_HAND);
			lastAttackMs = now;
		}
	}

	private void tickCrystalAura(MinecraftClient client) {
		long now = System.currentTimeMillis();
		if (now - lastCrystalMs < 120L || client.interactionManager == null) {
			return;
		}
		for (Entity entity : client.world.getEntities()) {
			if (entity instanceof EndCrystalEntity crystal && client.player.distanceTo(crystal) <= range) {
				client.interactionManager.attackEntity(client.player, crystal);
				client.player.swingHand(Hand.MAIN_HAND);
				lastCrystalMs = now;
				break;
			}
		}
	}

	private void tickTriggerBot(MinecraftClient client) {
		HitResult hit = client.crosshairTarget;
		if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity living && living.isAlive()) {
			if (client.player.getAttackCooldownProgress(0.5f) >= 0.95f && client.interactionManager != null) {
				client.interactionManager.attackEntity(client.player, living);
				client.player.swingHand(Hand.MAIN_HAND);
			}
		}
	}

	private void tickAutoShieldBreaker(MinecraftClient client) {
		HitResult hit = client.crosshairTarget;
		if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof PlayerEntity target && target.isBlocking()) {
			for (int slot = 0; slot < 9; slot++) {
				ItemStack stack = client.player.getInventory().getStack(slot);
				if (stack.getItem() instanceof AxeItem) {
					client.player.getInventory().selectedSlot = slot;
					break;
				}
			}
		}
	}

	private void tickHitCrystal(MinecraftClient client) {
		HitResult hit = client.crosshairTarget;
		if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof EndCrystalEntity crystal) {
			if (client.interactionManager != null && client.player.distanceTo(crystal) <= range) {
				client.interactionManager.attackEntity(client.player, crystal);
				client.player.swingHand(Hand.MAIN_HAND);
			}
		}
	}

	private void tickVelocity(MinecraftClient client) {
		if (client.player.hurtTime > 0) {
			client.player.setVelocity(client.player.getVelocity().multiply(0.0, 1.0, 0.0));
		}
	}

	private void tickCriticals(MinecraftClient client) {
		ItemStack held = client.player.getMainHandStack();
		if (held.getItem() instanceof SwordItem && client.player.isOnGround() && client.player.handSwinging) {
			client.player.setOnGround(false);
		}
	}
}
