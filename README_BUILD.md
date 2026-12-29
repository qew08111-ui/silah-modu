# Building Precision Sidearms (Minecraft 26.3 Fabric)

## Option A — GitHub Actions (Zero Local Setup)
1. Upload this folder to a GitHub repository.
2. Open the **Actions** tab → run **Build Precision Sidearms (Minecraft 26.3 Fabric)** (it also runs automatically on push).
3. Download the `precision-sidearms-1.0.0-mc26.3-fabric` artifact containing the verified, compiled `precision-sidearms-1.0.0.jar`.
4. Drop the `.jar` into `.minecraft/mods` (requires Fabric Loader `0.19.5+` and Fabric API `0.162.0+26.3` on Minecraft 26.3).

## Option B — Local Windows One-Click Build
1. Ensure **JDK 25** (Eclipse Temurin) and **Gradle 9.7.1+** are installed.
2. Double-click `BUILD_MOD.bat`.
3. It compiles the project and copies the playable `precision-sidearms-1.0.0.jar` directly into this folder.

## Swapping Custom Assets (Optional)
- **3D Meshes:** Replace `src/main/resources/assets/precision_sidearms/models/mesh/glock17.obj` or `desert_eagle.obj` (preserve named groups: `frame`, `slide`, `trigger`, `magazine`, `magazine_round`, `sights`, `muzzle_flash`, plus `barrel`/`recoil_rod`/`slide_stop` for Glock 17 or `barrel_shroud`/`grip`/`hammer`/`safety` for Desert Eagle).
- **Textures:** Replace 512×512 PNGs under `assets/precision_sidearms/textures/weapon/`.
- **Audio:** Replace mono 44.1 kHz `.ogg` files under `assets/precision_sidearms/sounds/`.
