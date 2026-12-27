# Void Draw

A Minecraft mod (Fabric, **Minecraft 26.4.1**) where the world starts out invisible and you and your friends paint it back in.

This is a port of [xuemetic/void-draw](https://github.com/xuemetic/void-draw), which is for Minecraft 1.21.5.

![Painting the Dirt block](screenshots/painting-dirt.png)

Every block looks like the sky, and every item, liquid and piece of armour starts out invisible. The first time anyone breaks a block, picks up an item, touches a liquid or puts on armour that nobody has painted yet, a paint editor opens. Whatever you paint becomes how **every** one of those looks, for everyone, **forever**. Armour, shields, beds and small blocks like torches and lanterns are painted in 3D, straight onto their real shape, and flowers and crops on a single canvas. Later, press **K** (changeable in Controls) to re-paint the item in your hand, or the block you are looking at when your hand is empty.

Scroll to change the size of the brush. With the Select tool, drag a box over some pixels, press **Ctrl+C**, then **Ctrl+V** and click where they should go. What you copied stays there for the next things you paint. Without a selection, Ctrl+C copies the whole face.

## Options

Each world has its own options. While you are in it, press **J** (changeable in Controls), or with [Mod Menu](https://modrinth.com/mod/modmenu) installed, open the pause menu, then Mods, Void Draw and its settings button. `/paintedvoid option` works too. Only the host and operators can change them.

- **Invulnerable While Drawing** (on): players can't be hurt while they have the painter open.
- **Must Draw Mobs** (off): the painter opens when a player and a mob hurt each other, and the first time a player looks at a mob up close. After that, look at it and press **K**. Mobs hold still while they are drawn.
- **Mobs Invulnerable While Drawn** (on): nobody can hurt a mob while someone is drawing it.
- **Hide Unpainted Blocks** (on): turn it off to give unpainted blocks, items, liquids and armour their normal look.
- **Hide Unpainted Mobs** (on): the same for mobs, when they must be drawn.

## How to install

1. Install [Fabric](https://fabricmc.net/use/) for **Minecraft 26.4.1**.
2. Put these two jars in your `.minecraft/mods` folder:
   - **`void-draw-1.7.0+26.4.1.jar`** from the [latest release](../../releases/latest)
   - [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.4.1) for 26.4.1
3. Start Minecraft with the **Fabric 26.4.1** profile.

It works with [Sodium](https://modrinth.com/mod/sodium) 0.9 too.

To play together, everyone needs the mod installed. Worlds from the 1.21.5 version keep their paintings.
