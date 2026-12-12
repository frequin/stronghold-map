package io.github.frequin.strongholdmap.mixin.waypoint;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;

import io.github.frequin.strongholdmap.waypoint.WaypointPlacement;

/** Places the Waypoint after the vanilla loot of block containers (chests, barrels…). */
@Mixin(RandomizableContainer.class)
public interface RandomizableContainerMixin {

	@WrapOperation(method = "unpackLootTable", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/world/level/storage/loot/LootTable;fill(Lnet/minecraft/world/Container;Lnet/minecraft/world/level/storage/loot/LootParams;J)V"))
	private void strongholdMap$placeWaypoint(LootTable table, Container container, LootParams params, long seed, Operation<Void> original,
			@Local(name = "lootTableKey") ResourceKey<LootTable> key) {
		original.call(table, container, params, seed);
		if ((Object) this instanceof BlockEntity blockEntity) {
			WaypointPlacement.afterLootGenerated(blockEntity, key);
		}
	}
}
