package io.github.frequin.strongholdmap.map;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Finds the nearest Target Stronghold to a position, or {@code null} if there is none. */
@FunctionalInterface
public interface StrongholdLocator {

	@Nullable BlockPos locate(ServerLevel level, BlockPos origin);

}
