# Changelog for Eco Stack Manager

## Note

This change log includes the summarized changes.
For the full changelog, please go to the [GitHub History][history] instead.

### 2.0.0

- Fixed #3 by reworking experience orb merging to no longer rely on internal field names.
- Fixed item merging being disabled on Forge and NeoForge when Clumps was installed.
- Fixed lost items and lost or duplicated experience when merging or saving large stacks or orbs.
- Fixed merged items and orbs despawning early, and merged orbs losing their entity tags.
- Fixed merging skipping drops at exactly `collect_radius` and reaching too far up or down.
- Fixed display items that can never be picked up being merged or removed by the limits.
- Fixed a memory leak and item limits removing too many items.
- Fixed duplicate list entries, spaces and invalid values breaking or resetting the config files.
- Changed item limits to apply only to new drops, no longer to items loaded with a chunk.
- Changed item limits to remove items with data, names or enchantments only above twice the limit.
- Changed experience orb `collect_radius` to be capped at 64.
- Changed player death drops to no longer be merged or limited (`protect_death_drops`).
- Changed experience orbs older than 100 minutes to be removed (`remove_stale_orbs`).
- Changed the default `deny_list` to keep valuables like diamonds and netherite separate.
  Existing configs keep their own list.
- Added support for Minecraft 26.1.2.
- Added tags and namespaces to allow and deny lists, and `dimension_deny_list` to skip dimensions.
- Added `despawn_seconds` per item, tag or mod and `death_drop_despawn_seconds` for death drops.
- Added `/eco_stack_manager collect [radius]` to pull nearby drops and experience to the player.
- Added `/eco_stack_manager compact` to pack inventory items into blocks, ops only by default.
- Added `oversized_stacks` to merge up to `max_oversized_count` items into one labeled pile.
- Added `/eco_stack_manager stats` for drop and pile counts, and `reload` to apply config changes.

### 1.4.1

- Fixed Fabric release type.

### 1.4.0

- Fixed race condition for `shouldMergeItems` and `shouldMergeExperienceOrbs`.
- Fixed null pointer exception for removed items.
- Fixed a small memory leak for removed items.
- Improved performance by reducing the number of unnecessary calculations.
- Improved thread safety and performance.

### 1.3.1

- Improved Forge compatibility by making sure correct mappings are used.

### 1.3.0

- Fixed #3 by trying multiple field names to adjust experience orb clustering.
- Fixed #2 by disabling item optimization when `maxNumberOfItemsPerWorld` or
  `maxNumberOfItemsPerType` is 0.
- Added automated game tests for better testing and quality assurance.
- Updated wiki to include more detailed information about the configuration options.

### 1.2.0

- Added basic configuration files under /config/eco_stack_manager to fine-tune settings.
- Added allow list to limit the optimization to specific items.
- Added deny list to exclude specific items from the optimization.
- Added feature to move existing experience orbs to the new "drop" location.
- Added feature to move existing item entities to the new "drop" location.
- Improved code quality and added more detailed debug messages.

### 1.1.0

- Added '/eco_stack_manager debug <true|false>' command to enable or disable debug mode.
- Added automatic item entity cleanup to prevent memory leaks.
- Added warning message and automatic deactivation for features which are incompatible with other
  mods.
- Improved memory usage and performance by reducing the number of unnecessary calculations.

### 1.0.0

- Released first beta version for more detailed live testing.

[history]: https://github.com/MarkusBordihn/BOs-Eco-Stack-Manager/commits/
