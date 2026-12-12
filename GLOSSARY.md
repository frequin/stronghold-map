# Stronghold Map

Minecraft (Fabric) mod in which the End portal stronghold is located with a map crafted from Waypoints found in chests, instead of by throwing Ender eyes.

## Language

**Stronghold Map**:
Map that leads to the nearest End portal stronghold; the only reliable way to locate it.
_Avoid_: treasure map, explorer map

**Unlocated Map**:
**Stronghold Map** just crafted, which does not point anywhere yet. It locates itself on its first use in the Overworld.
_Avoid_: empty map, blank map

**Target Stronghold**:
Structure the **Stronghold Map** can locate (tag `stronghold_map:target_strongholds`), always an Overworld portal stronghold.
_Avoid_: target structure

**Waypoint**:
Item found in structure chests; eight Waypoints around an empty map craft the **Stronghold Map**, and the wandering trader takes one for an enchanted golden apple.
_Avoid_: fragment, piece, map shard

**Loot Value**:
Score from 0 to 1 given to every loot table according to how rich its loot is; the higher it is, the more likely the container holds a **Waypoint**.
_Avoid_: rarity, tier, difficulty

**Computed Value**:
**Loot Value** derived from the **Scale** when data is loaded.
_Avoid_: automatic value, score

**Imposed Value**:
**Loot Value** set by a datapack file; it replaces the **Computed Value**.
_Avoid_: forced value, override

**Reference Table**:
Loot table whose **Computed Value** is 1 by definition; every other table is measured against it.
_Avoid_: benchmark table, maximum table

**Scale**:
List of the items that count towards the **Loot Value**, with their points (roughly one diamond = 1 point), plus the point rules for enchantments.
_Avoid_: grid, weights, price list
