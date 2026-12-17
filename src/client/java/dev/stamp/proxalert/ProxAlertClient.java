package dev.stamp.proxalert;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;

public class ProxAlertClient implements ClientModInitializer {
	// Set by the kill-sound build: only the kill sound, nothing else.
	private static final boolean KILL_ONLY = FabricLoader.getInstance().getModContainer("proxalert")
			.map(m -> m.getMetadata().getCustomValue("proxalert:kill_only"))
			.map(v -> v.getType() == CustomValue.CvType.STRING && v.getAsString().equals("true"))
			.orElse(false);

	private static final SoundEvent WARNING = sound("warning");
	private static final SoundEvent NEVERLOSE = sound("neverlose");
	private static final SoundEvent STEAM = sound("steam");
	private static final SoundEvent CSS = sound("css");

	// Count a death as our kill only if we hit them this recently.
	private static final int KILL_WINDOW_TICKS = 100;
	// End crystal explosions (power 6) hurt anything within 12 blocks.
	private static final double CRYSTAL_RANGE_SQ = 12 * 12;

	// Players hovering at the edge of tracking range keep despawning and respawning.
	// Don't announce them again unless they've been gone for a while.
	private static final int REENTER_TICKS = 100;
	private static final int WARNING_COOLDOWN = 20;

	private static final Map<UUID, Long> lastSeen = new HashMap<>();
	private static final Map<UUID, Integer> pops = new HashMap<>();
	private static final Map<UUID, Long> lastHit = new HashMap<>();
	private static ClientLevel lastLevel;
	private static long ticks;
	private static long lastWarning = -WARNING_COOLDOWN;
	// Client-only entities get negative ids so they never collide with server ids.
	private static int nextFakeId = -1_000_000;

	@Override
	public void onInitializeClient() {
		ClientTickEvents.END_CLIENT_TICK.register(ProxAlertClient::tick);
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			if (!level.isClientSide()) {
				return InteractionResult.PASS;
			}
			if (target instanceof Player p && p != player) {
				lastHit.put(p.getUUID(), ticks);
			} else if (target instanceof EndCrystal crystal) {
				for (Player p : level.players()) {
					if (p != player && p.distanceToSqr(crystal) <= CRYSTAL_RANGE_SQ) {
						lastHit.put(p.getUUID(), ticks);
					}
				}
			}
			return InteractionResult.PASS;
		});
	}

	private static void tick(Minecraft mc) {
		ticks++;
		ClientLevel level = mc.level;
		if (level != lastLevel) {
			lastLevel = level;
			lastSeen.clear();
			pops.clear();
			lastHit.clear();
		}
		lastHit.values().removeIf(t -> ticks - t > KILL_WINDOW_TICKS);
		if (KILL_ONLY || level == null || mc.player == null) {
			return;
		}

		boolean alert = false;
		for (AbstractClientPlayer p : level.players()) {
			if (p == mc.player || p.isSpectator()) {
				continue;
			}
			Long seen = lastSeen.put(p.getUUID(), ticks);
			if (seen == null || ticks - seen > REENTER_TICKS) {
				int dist = Math.round(p.distanceTo(mc.player));
				notify(name(p) + " is " + dist + "m away");
				alert = true;
			}
		}
		// Joining a busy server brings in lots of players at once; one beep is enough.
		if (alert && ticks - lastWarning >= WARNING_COOLDOWN) {
			play(WARNING);
			lastWarning = ticks;
		}
		lastSeen.values().removeIf(t -> ticks - t > REENTER_TICKS);
	}

	public static void onTotemPop(Player p) {
		if (KILL_ONLY || isSelf(p)) {
			return;
		}
		int n = pops.merge(p.getUUID(), 1, Integer::sum);
		play(n % 2 == 0 ? STEAM : NEVERLOSE);
		notify(name(p) + " popped " + n + (n == 1 ? " totem" : " totems"));
	}

	public static void onDeath(Player p) {
		if (isSelf(p)) {
			return;
		}
		UUID id = p.getUUID();
		pops.remove(id);
		Long hit = lastHit.remove(id);
		if (hit == null || ticks - hit > KILL_WINDOW_TICKS) {
			return;
		}
		play(CSS);
		if (KILL_ONLY) {
			return;
		}
		notify("Killed " + name(p));
		strike(p);
	}

	private static void strike(Player p) {
		ClientLevel level = Minecraft.getInstance().level;
		if (level == null) {
			return;
		}
		LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
		if (bolt == null) {
			return;
		}
		bolt.setId(nextFakeId--);
		bolt.setVisualOnly(true);
		bolt.snapTo(p.position());
		level.addEntity(bolt);
	}

	private static boolean isSelf(Player p) {
		return p == Minecraft.getInstance().player;
	}

	private static String name(Player p) {
		return p.getGameProfile().name();
	}

	private static void play(SoundEvent s) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, 1.0f));
	}

	private static void notify(String text) {
		Component msg = Component.literal("Notification: ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(text).withStyle(ChatFormatting.WHITE));
		Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(msg);
	}

	private static SoundEvent sound(String path) {
		return SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("proxalert", path));
	}
}
