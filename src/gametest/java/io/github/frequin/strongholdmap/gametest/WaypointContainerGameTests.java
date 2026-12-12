package io.github.frequin.strongholdmap.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BrushableBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import net.minecraft.world.level.storage.loot.LootTable;

import io.github.frequin.strongholdmap.item.ModItems;
import io.github.frequin.strongholdmap.waypoint.StructureWaypoints;
import io.github.frequin.strongholdmap.waypoint.WaypointPlacement;

/** Waypoints in containers: draw, placement, excluded containers and places. */
public class WaypointContainerGameTests {

	private static final String REFERENCE = "minecraft:chests/end_city_treasure";
	private static final String BURIED = "minecraft:chests/buried_treasure";
	/** Imposed at 1 by the game test data. */
	private static final String MINESHAFT = "minecraft:chests/abandoned_mineshaft";

	@GameTest
	public void aboutHalfOfAThousandChestsPlacedByCommandWithTheReferenceTableGetAWaypoint(GameTestHelper helper) {
		int waypoints = chestsPlacedByCommand(helper, REFERENCE, 1000);

		helper.assertTrue(waypoints > 400 && waypoints < 600, "Waypoints in 1000 reference chests: " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void aboutOneInEightOfAThousandBuriedTreasureChestsGetAWaypoint(GameTestHelper helper) {
		int waypoints = chestsPlacedByCommand(helper, BURIED, 1000);

		helper.assertTrue(waypoints > 92 && waypoints < 160, "Waypoints in 1000 buried treasure chests: " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void decoratedPotsDispensersHoppersAndCopperChestsNeverGetAWaypoint(GameTestHelper helper) {
		for (Block block : List.<Block>of(Blocks.DECORATED_POT, Blocks.DISPENSER, Blocks.DROPPER, Blocks.HOPPER, Blocks.COPPER_CHEST.asList().getFirst())) {
			int waypoints = unpackedTimes(helper, block, REFERENCE, 200);
			helper.assertTrue(waypoints == 0, "Waypoints in 200 " + block + ": " + waypoints);
		}
		helper.succeed();
	}

	@GameTest
	public void chestsTrappedChestsAndBarrelsCanGetAWaypoint(GameTestHelper helper) {
		for (Block block : List.<Block>of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL)) {
			int waypoints = unpackedTimes(helper, block, REFERENCE, 200);
			helper.assertTrue(waypoints > 50 && waypoints < 150, "Waypoints in 200 " + block + ": " + waypoints);
		}
		helper.succeed();
	}

	@GameTest(dimension = "minecraft:the_end")
	public void endCityChestsInTheEndNeverGetAWaypoint(GameTestHelper helper) {
		int waypoints = chestsPlacedByCommand(helper, REFERENCE, 200);

		helper.assertTrue(waypoints == 0, "Waypoints in 200 end city chests in the End: " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void chestsInAPieceOfAnExcludedStructureNeverGetAWaypoint(GameTestHelper helper) {
		BlockPos chest = helper.absolutePos(new BlockPos(1, 1, 1));
		List<BlockPos> checked = new ArrayList<>();

		int waypoints = WaypointPlacement.withExcludedStructureCheck((level, pos) -> {
			checked.add(pos);
			return true;
		}, () -> chestsPlacedByCommand(helper, REFERENCE, 200));

		helper.assertTrue(waypoints == 0, "Waypoints in 200 chests of an excluded structure: " + waypoints);
		helper.assertTrue(!checked.isEmpty() && checked.stream().allMatch(chest::equals), "checked " + checked.stream().distinct().toList() + ", chest at " + chest);
		helper.succeed();
	}

	@GameTest
	public void eachWaypointInAStructureInstanceDividesTheChanceOfItsOtherChests(GameTestHelper helper) {
		String instance = "test/" + helper.absolutePos(BlockPos.ZERO).toShortString();

		int waypoints = WaypointPlacement.withStructureInstanceLookup((level, pos) -> Optional.of(instance),
				() -> chestsPlacedByCommand(helper, REFERENCE, 200));

		// Chances 1/2, 1/8, 1/32, 1/128…: about 4 Waypoints in 200 chests, against about 100 without structure.
		helper.assertTrue(waypoints >= 2 && waypoints <= 9, "Waypoints in 200 reference chests of one structure: " + waypoints);
		int saved = helper.getLevel().getServer().overworld().getDataStorage().computeIfAbsent(StructureWaypoints.TYPE).count(instance);
		helper.assertTrue(saved == waypoints, "saved count " + saved + ", placed " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void chestsOfDifferentStructureInstancesKeepTheirFullChance(GameTestHelper helper) {
		String prefix = "test/" + helper.absolutePos(BlockPos.ZERO).toShortString() + "/";
		int[] next = {0};

		int waypoints = WaypointPlacement.withStructureInstanceLookup((level, pos) -> Optional.of(prefix + next[0]++),
				() -> chestsPlacedByCommand(helper, REFERENCE, 1000));

		helper.assertTrue(waypoints > 400 && waypoints < 600, "Waypoints in 1000 reference chests of 1000 structures: " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void theStrongholdIsAnExcludedStructure(GameTestHelper helper) {
		boolean excluded = helper.getLevel().registryAccess().lookupOrThrow(Registries.STRUCTURE).getOrThrow(BuiltinStructures.STRONGHOLD)
				.is(WaypointPlacement.EXCLUDED_STRUCTURES);
		helper.assertTrue(excluded, "minecraft:stronghold is not in #stronghold_map:waypoint_excluded_structures");
		helper.succeed();
	}

	@GameTest
	public void aMineshaftChestMinecartWithAnImposedValueOfOneCanGetAWaypoint(GameTestHelper helper) {
		int waypoints = vehicleUnpackedTimes(helper, EntityTypes.CHEST_MINECART, MINESHAFT, 200);

		helper.assertTrue(waypoints > 50 && waypoints < 150, "Waypoints in 200 mineshaft chest minecarts: " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void hopperMinecartsAndChestBoatsNeverGetAWaypoint(GameTestHelper helper) {
		for (EntityType<?> type : List.<EntityType<?>>of(EntityTypes.HOPPER_MINECART, EntityTypes.DARK_OAK_CHEST_BOAT)) {
			int waypoints = vehicleUnpackedTimes(helper, type, MINESHAFT, 200);
			helper.assertTrue(waypoints == 0, "Waypoints in 200 " + type + ": " + waypoints);
		}
		helper.succeed();
	}

	@GameTest
	public void aDoubleChestIsTwoContainersWithOneDrawEach(GameTestHelper helper) {
		BlockPos left = new BlockPos(1, 1, 1);
		BlockPos right = left.east();
		helper.setBlock(left, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.LEFT));
		helper.setBlock(right, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH).setValue(ChestBlock.TYPE, ChestType.RIGHT));
		ChestBlockEntity leftHalf = helper.getBlockEntity(left, ChestBlockEntity.class);
		ChestBlockEntity rightHalf = helper.getBlockEntity(right, ChestBlockEntity.class);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		int waypoints = 0;
		for (int i = 0; i < 200; i++) {
			for (ChestBlockEntity half : List.of(leftHalf, rightHalf)) {
				half.clearContent();
				half.setLootTable(lootTable(REFERENCE), helper.getLevel().getRandom().nextLong());
			}
			MenuProvider menu = helper.getBlockState(left).getMenuProvider(helper.getLevel(), helper.absolutePos(left));
			helper.assertTrue(menu != null && menu.createMenu(0, player.getInventory(), player) != null, "the double chest does not open");
			helper.assertTrue(waypoints(leftHalf) <= 1 && waypoints(rightHalf) <= 1, "more than one Waypoint in a half");
			waypoints += waypoints(leftHalf) + waypoints(rightHalf);
		}

		// One draw per half: about 1 Waypoint per double chest (one draw for both would give about 0.5).
		helper.assertTrue(waypoints > 150 && waypoints < 250, "Waypoints in 200 reference double chests: " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void aContainerLeftFullByItsLootWithNothingToRegroupGetsNoWaypoint(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.CHEST);
		ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
		for (int i = 0; i < 100; i++) {
			chest.clearContent();
			chest.setLootTable(lootTable("stronghold_map-gametest:full_of_swords"), helper.getLevel().getRandom().nextLong());
			chest.unpackLootTable(null);
			helper.assertTrue(waypoints(chest) == 0, "a Waypoint in a chest full of swords");
			helper.assertTrue(count(chest, Items.IRON_SWORD) == 27, "swords " + count(chest, Items.IRON_SWORD));
		}
		helper.succeed();
	}

	@GameTest
	public void aFullContainerRegroupsTwoStacksOfItsLootToMakeRoomForTheWaypointWithoutLosingAnything(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.CHEST);
		ChestBlockEntity chest = helper.getBlockEntity(pos, ChestBlockEntity.class);
		int waypoints = 0;
		for (int i = 0; i < 200; i++) {
			chest.clearContent();
			chest.setLootTable(lootTable("stronghold_map-gametest:full_of_stone"), helper.getLevel().getRandom().nextLong());
			chest.unpackLootTable(null);
			waypoints += waypoints(chest);
			helper.assertTrue(count(chest, Items.STONE) == 27, "stone " + count(chest, Items.STONE));
		}

		helper.assertTrue(waypoints > 50 && waypoints < 150, "Waypoints in 200 chests full of stone: " + waypoints);
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void aHopperUnderANeverOpenedChestCanFindAWaypoint(GameTestHelper helper) {
		List<ChestBlockEntity> chests = new ArrayList<>();
		List<BlockPos> hoppers = new ArrayList<>();
		for (int x = 0; x < 8; x += 2) {
			for (int z = 0; z < 8; z += 2) {
				BlockPos hopper = new BlockPos(x, 1, z);
				helper.setBlock(hopper, Blocks.HOPPER);
				helper.setBlock(hopper.above(), Blocks.CHEST);
				ChestBlockEntity chest = helper.getBlockEntity(hopper.above(), ChestBlockEntity.class);
				chest.setLootTable(lootTable(MINESHAFT), helper.getLevel().getRandom().nextLong());
				chests.add(chest);
				hoppers.add(hopper);
			}
		}

		// 16 chests whose loot only the hoppers generate, each with a chance of 1/2: at least one Waypoint.
		helper.succeedWhen(() -> {
			helper.assertTrue(chests.stream().allMatch(chest -> chest.getLootTable() == null), "a chest is not unpacked yet");
			int waypoints = chests.stream().mapToInt(WaypointContainerGameTests::waypoints).sum()
					+ hoppers.stream().mapToInt(hopper -> waypoints(helper.getBlockEntity(hopper, HopperBlockEntity.class))).sum();
			helper.assertTrue(waypoints > 0, "no Waypoint in 16 chests emptied by hoppers");
		});
	}

	@GameTest
	public void aChestMinecartBrokenBeforeBeingOpenedCanDropAWaypoint(GameTestHelper helper) {
		for (int i = 0; i < 16; i++) {
			MinecartChest minecart = helper.spawn(EntityTypes.CHEST_MINECART, new BlockPos(1 + i % 4, 1, 1 + i / 4));
			minecart.setLootTable(lootTable(MINESHAFT), helper.getLevel().getRandom().nextLong());
			minecart.hurtServer(helper.getLevel(), helper.getLevel().damageSources().generic(), 1000);
			helper.assertTrue(minecart.isRemoved(), "the minecart is not broken");
		}

		// 16 minecarts with a chance of 1/2 each: at least one Waypoint among the drops.
		int waypoints = helper.getEntities(EntityTypes.ITEM).stream()
				.filter(item -> item.getItem().is(ModItems.MAP_WAYPOINT)).mapToInt(item -> item.getItem().getCount()).sum();
		helper.assertTrue(waypoints > 0, "no Waypoint dropped by 16 broken mineshaft chest minecarts");
		helper.succeed();
	}

	@GameTest
	public void aNeverOpenedChestSavedBeforeTheModDrawsWhenItGeneratesItsLoot(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, Blocks.CHEST);
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		int waypoints = 0;
		for (int i = 0; i < 200; i++) {
			CompoundTag saved = new CompoundTag();
			saved.putString("id", "minecraft:chest");
			saved.putString("LootTable", REFERENCE);
			saved.putLong("LootTableSeed", helper.getLevel().getRandom().nextLong());
			BlockEntity chest = BlockEntity.loadStatic(helper.absolutePos(pos), helper.getBlockState(pos), saved, helper.getLevel().registryAccess());
			helper.getLevel().setBlockEntity(chest);
			helper.getBlockState(pos).getMenuProvider(helper.getLevel(), helper.absolutePos(pos)).createMenu(0, player.getInventory(), player);
			waypoints += waypoints((Container) helper.getBlockEntity(pos, BlockEntity.class));
		}

		helper.assertTrue(waypoints > 50 && waypoints < 150, "Waypoints in 200 old reference chests: " + waypoints);
		helper.succeed();
	}

	@GameTest
	public void suspiciousSandAndGravelNeverGiveAWaypoint(GameTestHelper helper) {
		BlockPos pos = new BlockPos(1, 1, 1);
		Player player = helper.makeMockPlayer(GameType.SURVIVAL);
		for (Block block : List.of(Blocks.SUSPICIOUS_SAND, Blocks.SUSPICIOUS_GRAVEL)) {
			for (int i = 0; i < 100; i++) {
				helper.setBlock(pos, block);
				BrushableBlockEntity brushable = helper.getBlockEntity(pos, BrushableBlockEntity.class);
				brushable.setLootTable(lootTable(REFERENCE), helper.getLevel().getRandom().nextLong());
				brushable.brush(helper.getLevel().getGameTime(), helper.getLevel(), player, Direction.UP, new ItemStack(Items.BRUSH));
				helper.assertTrue(!brushable.getItem().isEmpty() && !brushable.getItem().is(ModItems.MAP_WAYPOINT),
						block + " gives " + brushable.getItem());
			}
		}
		helper.succeed();
	}

	@GameTest
	public void theWaypointTagsHoldTheirDefaults(GameTestHelper helper) {
		helper.assertTrue(blocksIn(WaypointPlacement.CONTAINERS).equals(List.of(Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL)),
				"waypoint containers " + blocksIn(WaypointPlacement.CONTAINERS));
		helper.assertTrue(!Blocks.VAULT.defaultBlockState().is(WaypointPlacement.CONTAINERS), "the vault is a waypoint container");
		List<EntityType<?>> entities = new ArrayList<>();
		BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(WaypointPlacement.CONTAINER_ENTITIES).forEach(holder -> entities.add(holder.value()));
		helper.assertTrue(entities.equals(List.of(EntityTypes.CHEST_MINECART)), "waypoint container entities " + entities);
		helper.succeed();
	}

	private static List<Block> blocksIn(TagKey<Block> tag) {
		List<Block> blocks = new ArrayList<>();
		BuiltInRegistries.BLOCK.getTagOrEmpty(tag).forEach(holder -> blocks.add(holder.value()));
		return blocks;
	}

	static int count(Container container, Item item) {
		int count = 0;
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (container.getItem(slot).is(item)) {
				count += container.getItem(slot).getCount();
			}
		}
		return count;
	}

	/** Spawns a container entity, then {@code times} times: gives it {@code table}, unpacks it and counts its Waypoints. */
	static int vehicleUnpackedTimes(GameTestHelper helper, EntityType<?> type, String table, int times) {
		ContainerEntity vehicle = (ContainerEntity) helper.spawn(type, new BlockPos(1, 1, 1));
		int waypoints = 0;
		for (int i = 0; i < times; i++) {
			vehicle.clearItemStacks();
			vehicle.setContainerLootTable(lootTable(table));
			vehicle.setContainerLootTableSeed(helper.getLevel().getRandom().nextLong());
			vehicle.unpackChestVehicleLootTable(null);
			waypoints += waypoints(vehicle);
		}
		((Entity) vehicle).discard();
		return waypoints;
	}

	/** Places {@code block}, then {@code times} times: gives it {@code table}, unpacks it and counts its Waypoints. */
	static int unpackedTimes(GameTestHelper helper, Block block, String table, int times) {
		BlockPos pos = new BlockPos(1, 1, 1);
		helper.setBlock(pos, block);
		RandomizableContainer container = (RandomizableContainer) helper.getBlockEntity(pos, BlockEntity.class);
		int waypoints = 0;
		for (int i = 0; i < times; i++) {
			((Container) container).clearContent();
			container.setLootTable(lootTable(table), helper.getLevel().getRandom().nextLong());
			container.unpackLootTable(null);
			waypoints += waypoints((Container) container);
		}
		return waypoints;
	}

	static ResourceKey<LootTable> lootTable(String table) {
		return ResourceKey.create(Registries.LOOT_TABLE, Identifier.parse(table));
	}

	/** Places {@code count} chests with {@code table} by command at the same spot, unpacks each one and counts the Waypoints. */
	static int chestsPlacedByCommand(GameTestHelper helper, String table, int count) {
		BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
		String at = pos.getX() + " " + pos.getY() + " " + pos.getZ();
		int waypoints = 0;
		for (int i = 0; i < count; i++) {
			if (helper.getLevel().getBlockEntity(pos) instanceof Container old) {
				old.clearContent();
				command(helper, "setblock " + at + " air");
			}
			command(helper, "setblock " + at + " chest{LootTable:\"" + table + "\"}");
			RandomizableContainer chest = (RandomizableContainer) helper.getLevel().getBlockEntity(pos);
			chest.unpackLootTable(null);
			waypoints += waypoints(chest);
		}
		return waypoints;
	}

	static int waypoints(Container container) {
		int waypoints = 0;
		for (int slot = 0; slot < container.getContainerSize(); slot++) {
			if (container.getItem(slot).is(ModItems.MAP_WAYPOINT)) {
				waypoints += container.getItem(slot).getCount();
			}
		}
		return waypoints;
	}

	static void command(GameTestHelper helper, String command) {
		MinecraftServer server = helper.getLevel().getServer();
		try {
			server.getCommands().getDispatcher().execute(command, server.createCommandSourceStack().withLevel(helper.getLevel()).withSuppressedOutput());
		} catch (CommandSyntaxException e) {
			throw new IllegalStateException("/" + command + ": " + e.getMessage(), e);
		}
	}
}
