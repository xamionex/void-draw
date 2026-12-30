# Void Paint

A Minecraft mod (Fabric, **Minecraft 26.4.1**) where the world starts out empty and you and your friends paint it back in.

This is a port of [xuemetic/void-draw](https://github.com/xuemetic/void-draw), which is for Minecraft 1.21.5. Up to version 2.8.1, this port was called Void Draw too.

![Painting the Dirt block, with earlier faces on the left](screenshots/painting-dirt.png)

Every block is a purple and black checkerboard, mobs and boats look like an end portal, items and armour like the world border, and liquids are invisible. When you first start the game with it, you choose how all of that looks, or draw it yourself. The first time anyone breaks a block, picks up an item, touches a liquid, puts on armour, or meets a mob or boat that nobody has painted yet, a paint editor opens. Whatever you paint becomes how **every** one of those looks, for everyone. While you paint, the others see **\<Drawing>** above your name. Mobs, boats, armour, shields, beds and small blocks like torches and lanterns are painted in 3D, straight onto their real shape, and flowers and crops on a single canvas. Other blocks are painted in 3D too, and **3D view** below the tools switches to a flat canvas for one face at a time. Doors and tall plants like sunflowers have separate paintings for their top and bottom, and so do the helmet, chestplate, leggings and boots of worn armour. If a plant has several parts, like the flower and the stem of a sunflower, you can choose one above the canvas, just like with mobs. Later, press **K** (changeable in Controls) to re-paint the mob or boat you are looking at, the item in your hand, or the block you are looking at when your hand is empty.

![A house, trees, a pond and animals that were all painted](screenshots/painted-world.png)

Above the canvas you choose the faces that are painted together. Click one to select only that one, or **Shift**-click several, there or on the block itself. In 3D you can also paint on any other face, which only changes that one.

![Painting the sides of a log in 3D](screenshots/painter.png)

Some mobs wear something on top of their body: the wool of sheep, the outside of slimes, the clothes of drowned, strays, bogged and frostbites, the markings of horses, the patterns of tropical fish and the collars of pets. They're painted together with the mob and can be chosen above the canvas like its head and legs. When all parts are shown, a button in the corner hides them, so you can paint the sheep below its wool. Dyed sheep color what you painted, and white ones show it exactly like that.

![Painting a sheep, with a button to hide its wool](screenshots/painting-wool.png)

**Later** closes the painter for now. **Let someone else do this** leaves it to the others: you can't paint that block, item or mob for 2 minutes.

Scroll to change the size of the brush. Below the tools are the settings of the one you're using:

- **Vary** gives every pixel a slightly different color, for the brushes, the spray and the fill tool.
- **Soft** is a round brush with smooth edges that blend into what's already there. With a low **Cover**, black and white add shading.
- **Spray** hits random pixels for as long as you hold the button. **Amount** sets how many.
- **Fill** also goes over similar colors if you raise its **Spread**.

**New Effect** on the right puts effects on what you're editing, or only on what's selected: Hue Shift, Invert, Tint, Noise, Blur, Bevel, Move and 10 more. They work one after the other and you can still change their settings, until you paint again or go on to another side. Undo takes them back. In small windows, the **Effects** button switches between them and the preview.

![A chest with an effect](screenshots/effects.png)

With the Select tool, drag a box over some pixels, press **Ctrl+C**, then **Ctrl+V** and drag them to where they should go. What you copied stays there for the next things you paint. Without a selection, Ctrl+C copies the whole face.

This uses the clipboard of your computer, so you can also copy a picture in any other program, or a picture file, and paste it here. Pictures from outside that are too big are pixelized until they fit. Drag the picture to move it and the dots around it to resize it. The corners keep its proportions unless you hold **Shift**. You can also scroll, with **Shift** for only the width and **Ctrl** for only the height. **Enter** or a click next to it pastes it, and **Esc** takes it away again. What you copy here can be pasted in other programs too.

![A pasted picture with dots to resize it](screenshots/pasting.png)

The history on the left has the faces of everything that was painted in this world, newest first. Search for one by its name. Click it, then **Copy**, and put it on what you are painting with **Ctrl+V**. **Delete** only takes it off your list, the painting stays in the world. In small windows, the History button switches between the list and the tools.

Below the preview you see how it normally looks, turned the same way. Right-click it to pick a color. **Original** hides it. For mobs, armour and other 3D shapes, **Other side** also shows your painting from behind.

![Painting a cow](screenshots/painting-mob.png)

## Options

Open the pause menu and click **Void Paint...**, or use the settings button in [Mod Menu](https://modrinth.com/mod/modmenu).

These are only for you:

- **On Empty Texture for Entity** (End Portal), **Block** (Missing Texture) and **Item** (World Border (Blue)): what mobs and boats, blocks, and items and worn armour look like where they have no painting. Choose from Invisible, which always matches the sky behind it, Sky (Day), Sky (Night), Void, End Portal, Missing Texture, World Border (Blue, Red or Green) and Custom 1, 2 and 3. With a custom one, the **Draw Custom** button below the option opens the painter to draw it. Pixels that you leave clear show the sky on blocks and mobs, and nothing on items.
- **Run Setup Again**: opens what you saw when you first started the game, with a preview of all three.
- **Show Original** (on): shows the normal look of what you paint below the preview.
- **Show Other Side** (off): also shows mobs, armour and other 3D shapes from the other side.
- **Paint Blocks in 3D** (on): blocks are painted on their 3D shape instead of a flat canvas. The painter has a button for it too.
- **Deselect Top/Front When It's Different** (on): if the top, bottom or front of a block looks different from its sides, the painter starts with only the sides selected. You can paint the others separately then.

![Unpainted blocks as a checkerboard, mobs as an end portal, and items and armour as a world border](screenshots/looks.png)

![The setup, with previews of a mob, a block and an item](screenshots/setup.png)

![The options, with a button to draw Custom 1](screenshots/options.png)

The others are different in each world. Only the host and operators can change them, here or with `/paintedvoid option`:

- **Invulnerable While Drawing** (on): players can't be hurt while they have the painter open.
- **Must Draw Mobs** (on): the painter opens when a player and a mob hurt each other, and the first time a player looks at a mob up close. After that, look at it and press **K**. Mobs hold still while they are drawn. All of the mob options also count for boats.
- **Mobs Invulnerable While Drawn** (on): nobody can hurt a mob while someone is drawing it.
- **Hide Unpainted Blocks** (on): turn it off to give unpainted blocks, items, liquids and armour their normal look.
- **Hide Unpainted Mobs** (on): the same for mobs, when they must be drawn.
- **Required Match: Colors** (off): how close the colors of a painting have to be to the original, in about the same places. Single pixels don't matter.
- **Required Match: Outlines** (off): how close the shape of a painting has to be to the original, and its strongest lines. They can be a few pixels off. For whole blocks that's lines like the spots of an ore, for items, mobs and other shapes mostly which parts are painted.

With a required match, the painter shows how close you are, and **Done** works once you reach the percentages. 60% is a good start.

## Paintings of other worlds

The host can bring over the paintings of another world: open the options, click **Import Paintings** and choose the world they're from. Everything that's painted already stays as it is, and the other world keeps its paintings. On a server, copy the `paintedvoid` folder of the other world into the folder of the server's world first, and call it `paintedvoid_import`.

## How to install

1. Install [Fabric](https://fabricmc.net/use/) for **Minecraft 26.4.1**.
2. Put these two jars in your `.minecraft/mods` folder:
   - **`void-paint-2.8.2+26.4.1.jar`** from the [latest release](../../releases/latest)
   - [Fabric API](https://modrinth.com/mod/fabric-api/versions?g=26.4.1) for 26.4.1
3. Start Minecraft with the **Fabric 26.4.1** profile. The setup opens on the title screen once. The program argument `--skip-onboarding` turns it off.

It works with [Sodium](https://modrinth.com/mod/sodium) 0.9 too. With [Iris](https://modrinth.com/mod/iris) 1.12, unpainted things keep their looks in shader packs and get the light and shadows of the pack. Invisible things then have the color of the sky, but clouds don't show through them.

To play together, everyone needs the mod installed. Worlds from the 1.21.5 version keep their paintings.
