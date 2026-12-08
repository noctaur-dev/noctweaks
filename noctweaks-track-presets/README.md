# Tracks: Track Presets

Part of **NocTweaks** by noctaur. Save whole tracks as presets and add them back into any project.
**Experimental.**

> [!NOTE]
> **Retired for Bitwig 6.2 and later.** Bitwig 6.2 adds track presets of its own, so this mod isn't being
> developed further. It stays here for Bitwig 6.1.7, where 0.3.0 is the last version. Any later work will be
> small tweaks to Bitwig's own track presets rather than this mod.

**[Download the latest release](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-track-presets-0.3.0)** (0.3.0), then add the zip in Patchbay with *Add Mod…*.

▶ [Watch the full showcase](https://github.com/noctaur-dev/noctweaks/blob/main/noctweaks-track-presets/images/tp-showcase.mp4) (1 minute video)

## New in 0.3.0

Track presets can now live in **folders**, alongside collections or instead of them, if you'd rather keep
them out of your Collections. Thanks to [josepi909](https://github.com/josepi909) (Joe) for the Tracks
view work in [#4](https://github.com/noctaur-dev/noctweaks/pull/4).

**From Joe's pull request:**

- **Folders in the Tracks view.** The Location column lists every folder of Track Presets, empty ones
  included. Make folders with *New Folder…* (on a preset, on a folder row, or *New Track Preset Folder…* in
  the track and arranger menus), save straight into one, and move presets with *Move to Folder* or by
  dragging a preset onto a folder.
- **The preset overview panel.** Select a preset and the file-info pane shows what's in it: the track name,
  its device chain as chips (Bitwig's icons for instrument, audio FX and note FX, plus VST2, VST3 or CLAP for
  plug-ins), modulators, clips, size and date, read straight from the preset file.
- **Favorites and collections** work for track presets: the star and collection badges in the pane, and
  Bitwig's collections in the preset's right-click menu.
- **No more "Project folder needed popup"** when a preset is let go over the browser, the window or the project
  tabs.

  Folders ![Browsing folders in the Tracks view, with the preset overview](images/tp-tracks-view.gif)  Collections ![Adding a preset to collections from the Tracks view](images/tp-collections.gif)

**Built on top of it:**

- **Add from a folder.** *Add Track Preset Below…* and *Add Track Preset (at the End)* have a **Folders**
  submenu beside **Collections**: each folder as a submenu, nested folders nested, with its presets.

  ![The Folders submenu of Add Track Preset Below…](images/tp-folders-menu.gif)

- **Double-click to add.** Double-click a preset in the browser and it's added at the end of the project,
  like *Add Track Preset (at the End)*. Bitwig used to try to open it as a project and stop with a project
  error. A single click still only selects it.

  ![Double-clicking track presets to add them](images/tp-double-click.gif)

- **Deleting a folder keeps its presets.** They move up into the Track Presets folder first (a name already
  there gets a number), so you can reorganise freely. Only presets you select and delete are deleted.
- **Rename Folder…** on a folder's right-click menu in the Location column.

## What it adds

- A **Tracks** button in the browser sidebar listing your track presets. Drag one onto the tracks: a preset
  with one track adds that track, not a group.

  ![Dragging a track preset from the Tracks button in the side browser](images/tp-drag-drop.gif)

- **Save Track as Track Preset** in the track header's right-click menu: the track with its devices, plugin
  states, mixer settings, colour, name and clips.

  ![Saving a track as a track preset](images/tp-save.gif)

- **Saving again under the same name** asks first: *Replace* it (the old version is kept in
  `Track Presets/.previous/`), or *Save as New Variant* with a number added.

  ![Replacing a track preset or saving a new variant](images/tp-replace-variant.gif)

- **FX sends, if you want them** (new in 0.2.0). When the track sends to FX tracks (a reverb or delay
  return, say), saving offers *With FX Sends* or *Without FX Sends*, for *Replace* and *Save as New Variant*
  too; the menu shows how many FX tracks come along. With them, the FX tracks go in the preset too, with the
  send levels, and FX tracks those send on to are followed as well. Adding the preset, from the menus or by
  dragging it in, adds them as new FX tracks with the sends already set: your project's own FX tracks are
  never reused or changed. Tracks without sends save as before.

  ![Saving a track preset with or without its FX sends](images/tp-fx-sends.png)

- **Track presets in the new track browser:** press *+* under the tracks and the browser that opens has the
  Tracks button too. Pick a preset and press OK (or double-click it), and the preset's tracks are added in place
  of the new, empty track. Devices work there as usual. Switch it off from the browser's right-click menu
  (*Track Presets in New Track Browser*). The device popups don't get the button.

  ![Adding a track preset from the new track browser](images/tp-new-track-browser.gif)

- **Add Track Preset Below…** in the track header menu, and **Add Track Preset** in the arranger's and panels'
  background menus. Each has an **All** submenu with every preset, and a **Collections** submenu with each
  collection you've added presets to.

  ![Add Track Preset Below…](images/tp-add-below.gif)

  ![The Collections and All submenus of Add Track Preset](images/tp-collections-menu.gif)

- **Hide Tracks Button** / **Show Tracks Button** in the browser's right-click menu.

- **Folders** (new in 0.3.0). *Save Track as Track Preset* opens a submenu: the Track Presets folder, each
  folder inside it, and *New Folder…*; *Replace* or *Save as New Variant*, and *With* or *Without FX Sends*, are
  chosen per folder. In the Tracks view the Location column lists every folder of Track Presets, empty ones
  included, with Bitwig's own counts next to them. A preset's right-click menu has *Move to Folder* (folders
  inside folders show as "parent › child") and *New Folder…*, a folder row of the Location column has *New
  Folder…* and *Rename Folder…*, and the track header and arranger menus have *New Track Preset Folder…*.
  Folders are named with Bitwig's own name prompt. Deleting a folder moves its presets up into Track Presets
  rather than deleting them. The *Add Track Preset* menus have a *Folders* submenu beside *Collections*.

- **Double-click a preset** in the browser to add it at the end of the project (new in 0.3.0), as *Add Track
  Preset (at the End)* does; Bitwig used to try to open it as a project.

- **Drag a preset onto a folder** in the Location column to move it there; Bitwig's onto-row indicator shows
  where it will go. A preset let go over the browser panel, the window or the project tabs now does nothing
  (Bitwig used to open it as a project and ask for a project folder).

- **Favourites and collections**: the file-info pane shows a preset's favourite star and collection badges, and
  the preset's right-click menu has Bitwig's collections, so the favourites filter and the Collections section
  work for track presets.

- **A preview** in the file-info pane: the preset's track name, its device chain, modulators, how many clips
  and notes it holds, size and date, read from the `.bwproject` file itself. The device chain is a stack of
  chips in chain order, one per device, nested devices indented: each shows Bitwig's browser icon for the kind
  (instrument, audio FX, note FX), the name and, for a plug-in, its format's icon (VST2, VST3, CLAP), and is
  tinted by kind with the theme's own colours. A preset row has no "show contents" arrow in the Tracks view (the
  Projects in Browser mod's drill-in has no way back there); the pane is where to look.

## Notes

- Needs Patchbay **0.36.0-dev.17** or newer (some of its hooks use a loader feature added there).

- Presets are saved in your Bitwig library, in `My Library/Track Presets/`, one `.bwproject` file each, in the
  folders you make there, so you can back them up or share them.
- With [Browser: Collections and Icons](../noctweaks-browser-improvements) installed, the Tracks button's icon
  can be changed from the browser's *Sidebar Buttons* menu. Each mod works without the other.
- Built against Bitwig 6.1.4, Patchbay's reference version, so Patchbay can run it on every Bitwig version it
  supports (6.0 to 6.1.7) on Windows, macOS and Linux. So far it has been tested on Windows and macOS with 6.1.7.
- The first time you open the Tracks view, click *Location* to show the folder tree; after that it stays open.
- Not affiliated with Bitwig: an unofficial community project, not made, endorsed or supported by Bitwig GmbH.
