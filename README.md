# NocTweaks

Mods for [Bitwig Studio](https://www.bitwig.com), for the
[Patchbay](https://github.com/shaboogen-dev/Patchbay) mod loader.

| Mod | What it does | Download |
| --- | --- | --- |
| [**Global Track View**](noctweaks-global-track-view) | Edit any track in the piano roll without going back to the arranger: the Track List panel in the Edit screen, an *Edit Tracks* menu, and layered editing when several tracks are open. | [0.2.0-dev.1](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-global-track-view-0.2.0-dev.1) |
| [**Expression Controls**](noctweaks-expression-controls) | Draw shapes over note expression points, simplify and melt them, copy a shape and paste it onto other notes' expressions or automation, and Ctrl+drag to copy points. | [0.3.0](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-expression-controls-0.3.0) |
| [**Edit Modes Strip**](noctweaks-edit-modes) | The editor's edit modes (note expressions, or Stretch, Gain, Pan and so on for audio) as a strip of buttons, each one click away, in place of the hold-to-open button (or beside it, in Settings). | [0.3.0](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-edit-modes-0.3.0) |
| [**Browser: Collections and Icons**](noctweaks-browser-improvements) | Folders and nested collections, your own icons (Lucide), collections pinned as quick sources, and each plugin listed once. | [0.2.0-dev.1](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-browser-improvements-0.2.0-dev.1) |
| [**Track Presets**](noctweaks-track-presets) | Save whole tracks as presets and add them back into any project: from track menus, a Tracks button in the browser, or the new track browser (+), with the FX tracks they send to if you like. Keep them in folders as well as collections, add from either by right-click, double-click to add, and see what a preset holds before adding it. **Retired:** for Bitwig 6.1.7 only; 6.2 has track presets of its own. | [0.3.0](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-track-presets-0.3.0) |
| [**Video Track**](noctweaks-video) | Drop a video on a track: its sound becomes a clip that is the video, with a film strip (above the waveform or over it), and the picture plays in a Video panel (or a detached window) that follows the clips through moves, cuts and trims. Several videos: the highest AV track shows. Windows, macOS and Linux, with ffmpeg or mpv included. | [0.1.3](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-video-0.1.3) |

Each mod is separate: install only the ones you want. Each one changes as little of Bitwig as it can, so it's
less likely to clash with other mods.

> **Not affiliated with Bitwig.** NocTweaks is an unofficial, community-made mod, built via the known LLM patches and then ported over to PatchBay.
> It isn't made, endorsed or supported by Bitwig GmbH. "Bitwig" and "Bitwig Studio" are
> trademarks of Bitwig GmbH. Use the mods at your own risk, and please don't send Bitwig support requests
> about problems they cause: open an issue here instead. Using any community patch is still uncharted territory, proceed with caution. 

## Install

1. Install [Patchbay](https://github.com/shaboogen-dev/Patchbay/releases) and set it up for your Bitwig.
2. Download a mod's zip from [Releases](../../releases) (each mod has its own release).
3. In Patchbay, **Add Mod…** and pick the zip, then start Bitwig through Patchbay.

To update, add the newer zip the same way.

## Tested with

Only tested alongside these Patchbay frameworks, all enabled together with the NocTweaks mods:

| Framework | Version |
| --- | --- |
| Actions and Menus | 0.8.0-dev.1 |
| Browser | 0.3.0-dev.1 |
| Inspector | 0.3.0-dev.2 |
| Nitro Devices | 1.3.0-dev.3 |
| Notifications | 0.3.0-dev.1 |
| Panels | 0.2.0-dev.2 |
| Piano Roll | 0.2.0-dev.1 |
| Settings | 1.0.0 |

They haven't been tested or verified with any other Patchbay mods or frameworks (Plug-in Panels and Themes
included). Most should be fine, but mods that change the same parts of Bitwig (the browser, the piano roll's
expression editing, the Inspector) could clash. If something breaks with another mod enabled, please open an
issue saying which one.

## Bitwig versions

The mods are built against Bitwig **6.1.4**, Patchbay's reference version. Patchbay translates them to every
version it supports (6.0 up to 6.1.7) on **Windows, macOS and Linux**. So far they've only been tested on
Windows with 6.1.7. If one doesn't work on your setup, please open an issue with your platform and Bitwig
version.

## Building from source

Each folder is a Patchbay mod (`mod.json`, `build.json`, `src/`, `package/`). Put it in a Patchbay build
workspace's `Mods/` folder and run `python3 BML/tools/build_mod.py <mod id>`; see Patchbay's
[building docs](https://github.com/shaboogen-dev/Patchbay/blob/main/docs/sdk/building.md).


## License

[MIT](LICENSE). The Browser mod includes [Lucide](https://lucide.dev) icons (ISC). The Video mod's release zip
includes [ffmpeg](https://ffmpeg.org) (GPL), unchanged (older releases: ffmpeg or [mpv](https://mpv.io), GPL 2 or
later); the licenses are in the zips and the source code is attached to each Video release.

The MIT license covers NocTweaks' own code and files only. Bitwig Studio's source code is proprietary and
belongs to Bitwig GmbH: none of it is included here, and nothing here grants any rights to it. These mods and
other community additions aren't affiliated with or part of the real product; they're unofficial, made by
fans, and meant only as a fun resource for the Bitwig community.

## AI Disclosure

Most of the recent Bitwig modification scene is done with LLM assistance. I believe in being open about AI use for those that choose to abstain from engaging with it. While I believe it is a useful tool when applied correctly, I understand others wishes to avoid it.
Much of these mods are made using iterative processing with Claude and other LLMs. While I have menial coding experience from 6 years in IT related tech fields, I'm hardly what I would personally consider a professional hardware cracker / modder / programmer. I am doing this only as a fun side project with the goal to add stuff to Bitwig that I personally have always wanted.


## Support

I expect nothing for this, it was made for myself mainly, but those Claude subscriptions are not cheap ;) ...so if you ***do*** want to donate, here you go

[![Support me on Ko-fi](https://img.shields.io/badge/Ko--fi-Support%20noctaur-FF5E5B?logo=ko-fi&logoColor=white)](https://ko-fi.com/noctaur)
