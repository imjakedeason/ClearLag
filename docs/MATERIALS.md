# Material Names for Item Configuration

ClearLag material-based settings use Bukkit/Paper `Material` constants. Use the exact, current constant names for the Paper version running your server. Do not rely on old numeric IDs or pre-flattening names such as `LOG`, `WOOD`, `GRASS`, or `WOOL`.

## Official Paper 26.3 reference

- [Paper 26.3 `Material` API](https://jd.papermc.io/paper/26.3/org/bukkit/Material.html)
- [Paper 26.3 `EntityType` API](https://jd.papermc.io/paper/26.3/org/bukkit/entity/EntityType.html)

## Examples

The following names are examples for `item-spawn-age-setter.items`. This setting is disabled by default. Values are example ages in seconds, not recommended universal timings.

```yaml
item-spawn-age-setter:
  enabled: false
  items:
    OAK_LOG: 240
    SPRUCE_LOG: 240
    BIRCH_LOG: 240
    JUNGLE_LOG: 240
    ACACIA_LOG: 240
    DARK_OAK_LOG: 240
    MANGROVE_LOG: 240
    CHERRY_LOG: 240
    CRIMSON_STEM: 240
    WARPED_STEM: 240
    WOODEN_AXE: 240
    STONE_AXE: 240
    IRON_AXE: 240
    GOLDEN_AXE: 240
    DIAMOND_AXE: 240
    NETHERITE_AXE: 240
    WHITE_WOOL: 180
    ORANGE_WOOL: 180
    MAGENTA_WOOL: 180
    LIGHT_BLUE_WOOL: 180
    YELLOW_WOOL: 180
    LIME_WOOL: 180
    PINK_WOOL: 180
    GRAY_WOOL: 180
    LIGHT_GRAY_WOOL: 180
    CYAN_WOOL: 180
    PURPLE_WOOL: 180
    BLUE_WOOL: 180
    BROWN_WOOL: 180
    GREEN_WOOL: 180
    RED_WOOL: 180
    BLACK_WOOL: 180
```

## Naming guidance

- Logs are separate materials: `OAK_LOG`, `SPRUCE_LOG`, `BIRCH_LOG`, `JUNGLE_LOG`, `ACACIA_LOG`, `DARK_OAK_LOG`, `MANGROVE_LOG`, and `CHERRY_LOG`. Nether wood uses `CRIMSON_STEM` and `WARPED_STEM`.
- Tool materials are separate for each tier, for example `WOODEN_AXE`, `STONE_AXE`, `IRON_AXE`, `GOLDEN_AXE`, `DIAMOND_AXE`, and `NETHERITE_AXE`. The same tier naming pattern applies to pickaxes and swords.
- Wool is colour-specific, such as `WHITE_WOOL`, `RED_WOOL`, and `BLACK_WOOL`; there is no generic modern `WOOL` material.
- Use uppercase names with underscores exactly as shown in the Paper API.
- A material can represent an item, a block, or both; choose a material appropriate for the item stack being configured.
- Check the API for the exact Paper/Minecraft version you run, because available constants evolve.
