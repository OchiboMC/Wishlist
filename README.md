# Wishlist

Wishlist helps you track the items you want to craft and the materials you need in Minecraft.

## Supported Versions & Requirements

This mod only needs to be installed on the client. Recipe viewers (JEI / EMI) are optional; use a version matching your Minecraft version and mod loader.

| Target | Status | Requirements |
|---|---|---|
| Forge 1.19.2 | WIP | Java 17, Forge 43.5.2+ (Optional: JEI 11.81.0.1103 with Mezz Config 0.7.1, EMI 1.1.22, Create 0.5.1.i) |
| Fabric 1.20.1 | Released | Java 17, Fabric Loader 0.17.2+, Fabric API 0.92.6+1.20.1 (Optional: JEI 15.49.0.189, EMI 1.1.24+1.20.1) |
| Forge 1.20.1 | Released | Java 17, Forge 47.4.23+ (Optional: JEI 15.56.0.205, EMI 1.1.24) |
| Fabric 1.20.2 | Released | Java 17, Fabric Loader 0.17.2+, Fabric API 0.89.1+1.20.2 (Optional: JEI 16.0.0.2, EMI 1.1.22+1.20.2) |
| Forge 1.20.2 | Released | Java 17, Forge 48.1.0+ (Optional: JEI 16.0.0.2) |
| Fabric 1.20.4 | Released | Java 17, Fabric Loader 0.17.2+, Fabric API 0.97.1+1.20.4 (Optional: JEI 17.3.1.5, EMI 1.1.22+1.20.4) |
| Forge 1.20.4 | Released | Java 17, Forge 49.2.0+ (Optional: JEI 17.3.1.5) |
| NeoForge 1.20.4 | Released | Java 17, NeoForge 20.4.253+ (Optional: JEI 17.3.1.5, EMI 1.1.22+1.20.4) |
| Fabric 1.20.6 | Released | Java 21, Fabric Loader 0.17.2+, Fabric API 0.100.8+1.20.6 (Optional: JEI 18.0.0.66, EMI 1.1.22+1.20.6) |
| Forge 1.20.6 | Released | Java 21, Forge 50.2.0+ (Optional: JEI 18.0.0.66) |
| NeoForge 1.20.6 | Released | Java 21, NeoForge 20.6.144+ (Optional: JEI 18.0.0.66, EMI 1.1.22+1.20.6) |
| Fabric 1.21 | Released | Java 21, Fabric Loader 0.17.2+, Fabric API 0.102.0+1.21 (Optional: JEI 19.27.0.336, EMI 1.1.12+1.21) |
| Forge 1.21 | On Hold | Java 21, Forge 51.0.33 (On hold due to missing official item fluid capability API) |
| NeoForge 1.21 | Released | Java 21, NeoForge 21.0.167+ (Optional: JEI 19.27.0.336, EMI 1.1.12+1.21) |
| Fabric 1.21.1 | Released | Java 21, Fabric Loader 0.17.2+, Fabric API 0.116.7+1.21.1 (Optional: JEI 19.27.0.336, EMI 1.1.22+1.21.1) |
| Forge 1.21.1 | Released | Java 21, Forge 52.1.0+ (Optional: JEI 19.27.0.336) |
| NeoForge 1.21.1 | Released | Java 21, NeoForge 21.1.256+ (Optional: JEI 19.27.0.336, EMI 1.1.22+1.21.1) |
| Fabric 1.21.11 | WIP | Java 21, Fabric Loader 0.19.4+, Fabric API 0.141.6+1.21.11 (Optional: JEI 27.48.0.107) |
| NeoForge 1.21.11 | WIP | Java 21, NeoForge 21.11.45+ (Optional: JEI 27.48.0.107) |
| Fabric 26.2 | WIP | Java 25, Fabric Loader 0.19.4+, Fabric API 0.158.0+26.2 (Optional: JEI 30.42.0.237) |
| NeoForge 26.2 | WIP | Java 25, NeoForge 26.2.0.69+ (Optional: JEI 30.42.0.237) |

> **Status Legend:** `Released` = available / ready, `WIP` = under verification or in progress, `Planned` = planned for future support, `On Hold` = paused due to upstream API limitations.

## Installation

Place the Wishlist `.jar` file for your Minecraft version and mod loader in your Minecraft `mods` folder.

Release jars are named `wishlist-<mod_version>+<loader><mcversion>.jar` (for example, `wishlist-0.1.1+fabric1.20.1.jar`).

## Controls

- Press `O` to open Wishlist.
- Press `H` while a container is open to highlight required items.
- Hover an item in an inventory, container, JEI, or EMI and press `T` to add it to Wishlist. `Shift+T` adds one to the active Wishlist immediately.
- Use the star button on a recipe to add it to a wishlist.
- Search your Wishlist by item name or ID, such as `stick`, `minecraft:stick`, or `create`. Matching items keep their full material trees visible.

The Wishlist screen can open its settings from the title in the top-left corner. Settings include HUD visibility, size, item count, and background opacity.

Use recipe expansion to view the materials needed for an item. JEI or EMI is required when choosing between multiple recipes for an ingredient.

## Notes

- **Legacy Data Migration:** When loading older 1.20.1–1.20.4 lists in newer versions, Wishlist automatically migrates item identities and effects using Minecraft's DataFixer and creates a `.pre-<mcversion>.bak` backup before saving converted storage. Missing mod resources retain their original identities.
- **Mod Integrations:** Recipe viewer combinations without official upstream releases (such as EMI on Forge 1.20.2+ or on 1.21.11 / 26.2) are not bundled.

## License

MIT. See [LICENSE](LICENSE).
