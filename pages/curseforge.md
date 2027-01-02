# Void Paint

A Fabric mod for **Minecraft 1.21 to 26.4.1**, including all releases in between.  
It's written by AI.  
The world starts out empty, and you and your friends paint it back in.

It goes together with [Void Record](https://www.curseforge.com/minecraft/mc-mods/void-record), where you make the sounds of the world.  
You can use both at once or just one of them.

This is a port of [xuemetic/void-draw](https://github.com/xuemetic/void-draw), which is for Minecraft 1.21.5.

![Painting the Dirt block, with earlier faces on the left](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/painting-dirt.png)

At first, every block is a purple and black checkerboard.  
Mobs and boats look like an end portal, items and armour look like the world border, and you can't see liquids at all.  
If you'd rather have something else, you can change these looks when you first start the game, or draw your own.

The painter opens the first time anyone breaks a block, picks up an item, touches a liquid, puts on armour, or meets a mob or boat that nobody has painted yet.  
What you paint there is how every one of them looks from then on, for everyone.  
The others see **\<Drawing>** above your name while you're at it.

If you want to paint something again later, press **K** (you can change the key in Controls).  
It opens the painter for the mob or boat you're looking at, or else the item in your hand.  
With an empty hand, you get the block you're looking at.

![A house, trees, a pond and animals that were all painted](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/painted-world.png)

## Painting in 3D

You paint most things in 3D, right on their real shape.  
That goes for mobs, boats, armour, shields, beds, small blocks like torches and lanterns, and normal blocks too.  
If you'd rather paint a normal block on a flat canvas, one face at a time, use the 3D view button below the tools.  
Flowers and crops always have a single flat canvas.

![Painting the sides of a log in 3D](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/painter.png)

The buttons above the canvas choose which faces of a block you paint together.  
Click one to select only that face, or Shift-click to select several.  
You can also Shift-click the faces on the block itself.  
Whatever you paint goes on all the selected faces, on top of what's already there.

Faces that aren't selected are protected.  
If you want to draw on every face, but each one on its own, click Deselect.  
There's also an option that lets you draw on the other faces all the time.

The main face has a blue outline, and the others you selected have a green one.  
To make them look the same, click Copy from blue to selected.

Doors and tall plants like sunflowers have separate paintings for their top and bottom.  
When you wear armour, the helmet, chestplate, leggings and boots each have their own too.  
If a plant has several parts, like the flower and the stem of a sunflower, you can pick one above the canvas, and the same goes for the head or legs of a mob.

Some mobs wear something on top of their body, like the wool of a sheep.  
Slimes have their outside, drowned, strays, bogged and frostbites have clothes, horses have markings, tropical fish have patterns, and pets have collars.  
You paint these together with the mob, and you can pick them above the canvas as well.  
While all parts are shown, a button in the corner hides the outer ones, so you can get to the sheep below its wool.  
White sheep look exactly like you painted them, and dyed ones add their color to it.

With the 2nd view button below the canvas or 3D shape, you get another view and can paint in both.  
Items and liquids have it too, so you can zoom in on one and still see the whole picture in the other.  
The game remembers it separately for them.  
Each view has its own angle and zoom, and its own buttons for hiding parts, so you can have the sheep with its wool in one and without it in the other.  
Blocks can also be flat in one view and 3D in the other, because the 3D button next to it is only for the 2nd view.

![Painting a sheep in two views, one with its wool and one without](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/painting-wool.png)

## Tools

To turn a 3D shape, drag with the right mouse button or use the arrow keys.  
Strokes can start next to it, so you can move the mouse onto it while you hold the button.

Scroll to change the size of your brush, up to 16 pixels, and hold **Ctrl** while scrolling to zoom in, up to 800%.  
Zooming works on the canvas and the 3D shape, and also on the preview, the other side and the original.  
You can drag a zoomed view around with the middle mouse button, and **Ctrl+0** takes it back to normal.  
If you zoom more often than you change the brush, there's an option that swaps the two.

To pick a color, right-click or middle-click a pixel without dragging.

### Colors

Below the palette are the last colors you used, and below those is a place for your own.  
Click the **+** to save the color you're using.  
There's always room for one more, and you have them in every world.

Right-click a saved color to edit, favorite or delete it.  
Middle-click deletes it right away, unless it's a favorite.  
While you're editing one, it changes together with the current color until you press **Enter**, or **Esc** if you want the old one back.  
Favorites get a yellow corner and move to the front.  
To swap two colors, drag one onto the other.  
In small windows, the My Colors button shows them in place of the palette.

![Saved colors, with the menu of one of them](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/colors.png)

### All tools

| Tool | Key | What it does |
|---|---|---|
| Brush | B | Paints with hard edges. |
| Soft | G | A round brush with smooth edges that blend into what's already there.<br>Set its Cover low and use black and white for shading. |
| Spray | R | Hits random pixels for as long as you hold the button.<br>Amount sets how many. |
| Eraser | E | Makes pixels clear. |
| Fill | F | Raise its Spread to fill similar colors too. |
| Picker | Q | Picks the color you click, then goes back to the brush. |
| Select | S | For copying and for effects on one area. |

The settings of the tool you're using are below the tools.  
Both brushes, the spray and the fill tool also have Vary, which makes every pixel a slightly different color.

### Copy and paste

Drag a box over some pixels with the Select tool, press **Ctrl+C**, then **Ctrl+V**, and drag the copy where you want it.  
If nothing is selected, Ctrl+C copies the whole face.  
You can still paste it when you paint the next thing.

You can also copy a picture or a picture file on your computer and paste it here, or paste what you copied here in another program.  
Pictures that are too big are pixelized until they fit.

![A pasted picture with dots to resize it](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/pasting.png)

Before it's painted on, you can drag the picture around and resize it with the dots at its edges.  
The corners keep its proportions unless you hold **Shift**.  
Scrolling resizes it too.  
Hold **Shift** to change only the width, or **Ctrl** with the mouse over the picture to change only the height.  
Press **Enter** or click next to it when you're happy with it, or **Esc** to get rid of it.

### Effects

New Effect on the right adds an effect to what you're editing, or only to the selected area.  
There are 18 of them, including Mirror, Hue Shift, Invert, Tint, Noise, Blur, Bevel and Move.  
If you add several, they work one after the other.  
They stay separate from what you painted, so you can still change or delete them later, even after you paint over them.  
That also works when you or someone else paints the same thing again another day.  
The list shows the ones on the side you're editing.

![A chest with an effect](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/effects.png)

Mirror doesn't change what's already there.  
It shows a line, and while it's in the list, whatever you paint on one side of the line goes on the other side too.  
Drag the dots at its ends to move the line and to choose where it starts and stops.  
Add more of them to draw like in a kaleidoscope.  
On blocks, the same line is on every face.  
If you turn off **Mirror on all faces** in the list, there's only one line, and you can drag one of its dots onto another face to move it there.  
On the flat canvas, drag the dot onto the button of the other face.  
With **Always on current face**, it moves to the face with the blue outline whenever you select another one.  
You can also press **M** to add one or take it away again.

![A pattern with four mirrors](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/mirror.png)

### History and original

The history on the left has every face that was painted in this world, with the newest ones first, and you can search it by name.  
To use one again, click it, press Copy, and paste it with **Ctrl+V**.  
Delete only takes it off your own list, so the painting stays in the world for everyone.

Below the preview, you can see how the thing you're painting normally looks, turned the same way.  
You can pick colors from it too.  
The Original button hides it, and for mobs, armour and other 3D shapes, Other side shows your painting from behind.

![Painting a cow](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/painting-mob.png)

In small windows, the History button switches between the history and the tools, and the Effects button switches between the effects and the preview.

### Leaving things out

Later closes the painter for now.  
Let someone else do this leaves the block, item or mob to the others, and you can't paint it yourself for 2 minutes.

## Tutorial

The first time you paint, the painter asks if you want a short tutorial of its main features.  
If you skip it and change your mind, there's a button for it in the options.

![A step of the tutorial, which explains the tools](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/tutorial.png)

## Options

Open the pause menu and click **Void Paint...**, or use the settings button in [Mod Menu](https://www.curseforge.com/minecraft/mc-mods/modmenu).

These are only for you:

- **Style** (Minecraft) and **Theme** (Dark): how the screens of this mod look.  
  You can choose from Minecraft, Modern, Sleek, Glass, Retro, Neon and High Contrast.  
  Minecraft follows your resource packs, so it gets dark if you use a dark one.  
  All the others have a dark and a light theme.
- **On Empty Texture for Entity** (End Portal), **Block** (Missing Texture) and **Item** (World Border (Blue)): what mobs and boats, blocks, and items and worn armour look like where they have no painting.  
  Choose from Invisible, which always matches the sky behind it, Sky (Day), Sky (Night), Void, End Portal, Missing Texture, World Border (Blue, Red or Green) and Custom 1, 2 and 3.  
  To draw a custom one, use the Draw Custom button below the option.  
  Where you leave it clear, blocks and mobs show the sky and items show nothing.
- **Run Setup Again**: opens the setup from the first start again, where you can preview all three looks and then choose a style.
- **Show Tutorial Again**: you get the tutorial again with the next thing you paint.
- **Scroll Is Zoom, Ctrl+Scroll Is Size** (off): scroll to zoom, and hold Ctrl to change the size of the brush.
- **Show Original** (on): shows the normal look of what you paint below the preview.
- **Show Other Side** (off): also shows mobs, armour and other 3D shapes from the other side.
- **Show 2nd View** (off): shows blocks and other 3D shapes twice, and you can paint on both.
- **Show 2nd View for Items and Liquids** (off): the same for everything that only has a flat canvas.
- **Paint Blocks in 3D** (on): blocks are painted on their 3D shape instead of a flat canvas.  
  There's a button for it in the painter too.
- **Deselect Top/Front When It's Different** (on): if the top, bottom or front of a block looks different from its sides, the painter starts with only the sides selected.  
  You can paint the others separately then.
- **Can Draw Only on Selected Faces** (on): protects the faces of a block that aren't selected.

![Unpainted blocks as a checkerboard, mobs as an end portal, and items and armour as a world border](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/looks.png)

![The setup, with previews of a mob, a block and an item](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/setup.png)

![Choosing a style in the setup](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/styles.png)

![A cow in the Modern style](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/painter-modern.png)

![The options, with a button to draw Custom 1](https://raw.githubusercontent.com/xamionex/void-paint/refs/heads/main/screenshots/options.png)

Every world has its own settings for the rest.  
Only the host and operators can change them, here or with `/paintedvoid option`:

- **Invulnerable While Drawing** (on): players can't be hurt while they have the painter open.
- **Must Draw Mobs** (on): the painter opens when a player and a mob hurt each other, and the first time a player looks at a mob up close.  
  After that, they have to look at it and press **K**.  
  Mobs hold still while someone draws them.  
  All of the mob options also count for boats.
- **Mobs Invulnerable While Drawn** (on): nobody can hurt a mob while someone is drawing it.
- **Hide Unpainted Blocks** (on): turn it off to give unpainted blocks, items, liquids and armour their normal look.
- **Hide Unpainted Mobs** (on): the same for mobs, when they must be drawn.
- **Required Match: Colors** (off): how close the colors of a painting have to be to the original, in about the same places.  
  Single pixels don't matter.
- **Required Match: Outlines** (off): how close the shape of a painting has to be to the original, and its strongest lines.  
  They can be a few pixels off.  
  For whole blocks, this is about lines like the spots of an ore.  
  For items, mobs and other shapes, it's mostly about which parts are painted.

If you set a required match, the painter shows how close you are, and you can press Done once you reach the percentages.  
60% is a good start.

## Paintings of other worlds

If you're the host, you can bring over the paintings of another world.  
Open the options, click Import Paintings and choose the world they're from.  
Anything you've already painted here stays as it is, and the other world keeps its paintings.

On a server, copy the `paintedvoid` folder of the other world into the folder of the server's world first, and call it `paintedvoid_import`.

## How to install

1. Install [Fabric](https://fabricmc.net/use/) for your version of Minecraft.  
   It can be any release from **1.21 to 26.4.1**.
2. Put these two jars in your `.minecraft/mods` folder:
   - **`void-paint-*+*.jar`** from the [latest release](https://www.curseforge.com/minecraft/mc-mods/void-paint/files).  
     There are several, so take the one for your version of Minecraft.
   - [Fabric API](https://www.curseforge.com/minecraft/mc-mods/fabric-api/files) for your version of Minecraft
3. Start Minecraft with the **Fabric** profile.  
   The setup opens once on the title screen.  
   To turn it off, along with the tutorial, start the game with the program argument `--skip-onboarding`.

It also works with [Sodium](https://www.curseforge.com/minecraft/mc-mods/sodium), [Iris](https://www.curseforge.com/minecraft/mc-mods/irisshaders), [Better Block Entities](https://modrinth.com/mod/better-block-entities) and [Enhanced Block Entities](https://modrinth.com/mod/ebe).  
With Iris, unpainted things keep their looks in shader packs and get the light and shadows of the pack.  
On Minecraft 1.21 and 1.21.1, Sodium 0.5 only draws the blocks of this mod together with [Indium](https://modrinth.com/mod/indium), and newer versions of Sodium don't need that.  
On Minecraft 26.1, it needs Sodium 0.8.9 or newer, because 0.8.7 would leave out unpainted blocks.  
Invisible things then have the color of the sky, but clouds don't show through them.

To play together, everyone needs the mod installed.  
Worlds from void-draw keep their paintings.  
Worlds also keep them when you update Minecraft, but some mobs look different in newer versions and have to be painted again: magma cubes since 1.21.4, rabbits and most baby mobs since 26.1.
