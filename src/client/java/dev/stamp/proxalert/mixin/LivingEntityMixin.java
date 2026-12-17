package dev.stamp.proxalert.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.stamp.proxalert.ProxAlertClient;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@Inject(method = "handleEntityEvent", at = @At("HEAD"))
	private void proxalert$onEvent(byte id, CallbackInfo ci) {
		if (!((Object) this instanceof Player p)) {
			return;
		}
		if (id == EntityEvent.PROTECTED_FROM_DEATH) {
			ProxAlertClient.onTotemPop(p);
		} else if (id == EntityEvent.DEATH) {
			ProxAlertClient.onDeath(p);
		}
	}
}
