package io.github.frequin.strongholdmap.mixin.waypoint;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.level.storage.loot.LootTable;

import io.github.frequin.strongholdmap.waypoint.WaypointPlacement;

/**
 * Places the Waypoint after the vanilla loot of container entities (minecarts…). The table key is captured at the head:
 * vanilla clears it before filling.
 */
@Mixin(ContainerEntity.class)
public interface ContainerEntityMixin {

	@Inject(method = "unpackChestVehicleLootTable", at = @At("HEAD"))
	private void strongholdMap$captureLootTable(Player player, CallbackInfo ci, @Share("lootTable") LocalRef<ResourceKey<LootTable>> lootTable) {
		lootTable.set(((ContainerEntity) this).getContainerLootTable());
	}

	@Inject(method = "unpackChestVehicleLootTable", at = @At("TAIL"))
	private void strongholdMap$placeWaypoint(Player player, CallbackInfo ci, @Share("lootTable") LocalRef<ResourceKey<LootTable>> lootTable) {
		ContainerEntity self = (ContainerEntity) this;
		if (lootTable.get() != null && self.getContainerLootTable() == null && self instanceof Entity entity) {
			WaypointPlacement.afterLootGenerated(entity, lootTable.get());
		}
	}
}
