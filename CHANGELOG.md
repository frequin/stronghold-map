## Version 1.0.0
#### Fabric 26.3
First release.
- Throwing an Ender eye does nothing (gamerule `stronghold_map:block_eye_throw`).
- Loot containers may hold a Waypoint; the chance follows the loot value of the table and drops with each Waypoint already found in the same structure.
- Eight Waypoints around an empty map craft a Stronghold Map, which locates the nearest stronghold on first use.
- The wandering trader buys one Waypoint for an enchanted golden apple.
- Imposed loot values by datapack, with `fabric:load_conditions` support.
- `/lootvalue audit` and `/lootvalue export` commands.
