# Void Draw

A Minecraft mod (Fabric, **Minecraft 1.21.5**) where the world starts out invisible and you and your friends paint it back in.

![Painting the Dirt block](screenshots/painting-dirt.png)

- Every block starts **see-through**. You can walk on it and mine it, but you can't see it.
- The first time anyone breaks a block nobody has painted yet, a **paint editor** opens.
- What you paint becomes how **every** block of that type looks, for everyone on the server, **forever**. Once something is painted, nobody can change it.
- Items work the same way: the first time someone picks up an unpainted item, they paint how it looks in the inventory.
- Water and lava are invisible too. The first time someone touches one, they paint it and choose how see-through it is.
- Mobs behind clear blocks stay hidden, just as they would behind normal blocks.

![The paint editor](screenshots/painter.png)
![A partly painted world](screenshots/painted-world.png)

---

## How to install

### Option 1: CurseForge app (easiest)

1. Go to the [**latest release**](../../releases/latest) and download **`Void-Draw-CurseForge-Modpack.zip`**. Don't unzip it.
2. Open the CurseForge app and choose **Minecraft**.
3. Click **Create Custom Profile**, then the small **Import** link next to "Create".
4. Pick the zip you downloaded.
5. Press **Play**.

CurseForge installs Minecraft 1.21.5, Fabric and Fabric API for you.

### Option 2: Install by hand (Fabric launcher / Prism / MultiMC)

1. Install **Fabric** for **Minecraft 1.21.5** from [fabricmc.net/use](https://fabricmc.net/use/).
2. Download **Fabric API** for 1.21.5 from [Modrinth](https://modrinth.com/mod/fabric-api/versions?g=1.21.5) or [CurseForge](https://www.curseforge.com/minecraft/mc-mods/fabric-api).
3. Download **`void-draw-1.3.0.jar`** from the [latest release](../../releases/latest).
4. Put both jars in your `.minecraft/mods` folder.
   On Windows, press `Win + R`, type `%appdata%\.minecraft\mods` and press Enter.
5. Start Minecraft with the **Fabric 1.21.5** profile.

You need **Java 21 or newer**. The normal Minecraft launcher already includes it.

**Don't combine it with** Sodium, the "Painted World" mod, or resource packs that change block textures.

---

## Playing with friends

Everyone needs the **same version** of Void Draw installed. Sending friends the same CurseForge zip is the easiest way.

- **Same Wi-Fi / house:** one person opens a world, presses **Esc** → **Open to LAN**, and the others join it from **Multiplayer**.
- **Over the internet:** run a Fabric 1.21.5 server with `void-draw-1.3.0.jar` and Fabric API in its `mods` folder. You can also open to LAN and use a tunnelling mod such as [e4mc](https://modrinth.com/mod/e4mc).

Paintings are saved with the world, as normal PNG files in `saves/<world>/paintedvoid/`.

---

## Painting

Blocks have six faces: Top, Bottom, North, South, West and East. The 3D preview next to the canvas shows the block as you paint it.

- **All faces: ON** (the default) paints every side at once.
- Click a face tab, or click a face on the 3D block, to paint just that side.
- Drag the 3D block to spin it.
- The canvas starts fully see-through. Any pixel you leave empty stays see-through in the world.
- For liquids, drag the **opacity bar** under the colours to choose how see-through the liquid is. It starts at 60%.

| Control | What it does |
|---|---|
| Left click / drag | Use the current tool (Brush, Eraser, Fill, Picker) |
| Right click a pixel | Pick its colour |
| B / E / F / I | Brush / Eraser / Fill / Picker |
| M | Mirror left↔right |
| 1–6 | Pick a face |
| A | All faces on/off |
| T | Trace: shows the normal Minecraft texture faintly |
| Ctrl+Z | Undo |
| Done → click again | Lock it in for good |
| Later / Esc | Skip for now. It asks again next time. |

`/paintedvoid` shows how much of the world has been painted so far.

![Each face painted separately](screenshots/painted-faces.png)
![Painted water you can see through](screenshots/painted-water.png)

---

## Building from source

```
./gradlew build
```

The jar ends up in `build/libs/`. To run the automated in-game test: `./gradlew runClientGameTest`.

Inspired by the "Painted World" mod and a reel of a similar mod someone made but never shared. All the code here is original.

License: MIT
