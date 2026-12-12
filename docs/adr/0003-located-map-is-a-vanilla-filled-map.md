# The located map is a vanilla filled map, not a mod item

The crafted **Unlocated Map** is a mod item, but on its first use it is replaced by a plain `minecraft:filled_map` carrying a translated `item_name` and a persistent `map_decorations` marker. A dedicated "located map" item was rejected: the cartography table and the vanilla clone recipe already copy every component of a filled map, so copying and sharing the map work without any extra code.
