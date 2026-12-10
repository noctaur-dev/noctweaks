Video Track

Part of **NocTweaks** by noctaur.

**[Download the latest release](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-video-0.1.4)** (0.1.4), then add the zip in Patchbay with *Add Mod…*,
or install **Video Track** from the [Patchbay Launcher](https://github.com/arius77R/patchbay-launcher)'s Mods
list. One zip for every computer: Windows, macOS (Apple silicon and Intel) and Linux, with ffmpeg included (see
[ffmpeg and mpv](#ffmpeg-and-mpv)).

**New in 0.1.4:** macOS fixes (the AV track icon's size and place on Retina screens), one film icon throughout, the
video's file name at the top of the clip's Video menu and *Remove Video from All Its Clips*, and a more native
detached window: Bitwig's own window header with the pin in it, titled with the clip's name, sized to the video's
shape (on macOS it keeps that shape while you resize it). New action: *Toggle Video Window*. Thanks to
[Dimik2](https://github.com/Dimik2) ([#6](https://github.com/noctaur-dev/noctweaks/pull/6)).

▶ [Watch the full showcase](https://github.com/noctaur-dev/noctweaks/blob/main/noctweaks-video/images/vid-showcase.mp4) (2½ minute video)

Video in Bitwig, the way video editors and other DAWs do it. Drop a video file on a track: its sound becomes
an audio clip that **is** the video, an AV track as I like to call it - and the picture plays in a **Video** panel that follows the clip wherever
it goes on the timeline.

![A video track in Bitwig, with the picture in the Video panel and in a detached window](images/top.png)

## What it adds

- **Drop a video on a track.** Drag a video file (`.mp4`, `.mov`, `.m4v`, `.mkv`, `.webm`, `.avi`) from
  Explorer or Finder onto the arranger. Its sound goes in as an ordinary audio clip, and the clip gets a
  **film strip** across its top with pictures of the video, so it reads as video at a glance. A video with no
  sound gets a clip of silence as long as the video.

  ![Dropping a video file onto the arranger](images/vid-drop.gif)

- **The film strip, your way.** Right-click a clip (or empty arranger space) > **Video** > **Film Strip**, or
  **Settings > User Interface > Video Clips**:

  **Over the waveform**: the pictures fill the whole clip, see-through, with the waveform showing
  underneath, at an opacity from 10 % to 100 %.

  ![Putting the film strip over the waveform and changing its opacity](images/vid-strip-over.gif)

  **Separate** (the default): the strip takes the top of the clip and the waveform moves down below it, so
  neither covers the other.

  ![Switching the film strip to separate, with the waveform below it](images/vid-strip-separate.gif)

- **The Video panel.** Its button is in the bottom bar, next to Bitwig's own panel buttons (with a panel layout
  mod on, it's with that mod's view buttons instead; see [Can't find the Video panel?](#cant-find-the-video-panel)).
  The picture follows Bitwig's transport: play, stop, scrub, jump and loop.

  ![Opening the Video panel and playing](images/vid-panel.gif)

- **The clip is the video.** Move the clip, cut it, trim it or slip it, and the picture follows: each piece
  shows its own part of the video, and between clips the panel is black. Effects on the track only change the
  sound.

  ![Moving, cutting and trimming video clips](images/vid-edits.gif)

- **Detach the picture.** The panel's **Detach** button opens the picture in a window of its own, in Bitwig's
  style, as well as in the panel. Drag it anywhere (a second screen, beside the piano roll) and resize it. It's
  **pinned** by default, staying in front of Bitwig while you work in the editor or mixer; the **pin** at the
  right of its title bar unpins it into an ordinary window and pins it again. **Attach** or the window's close
  button puts it away. The window is titled with the name of the clip it shows, keeps the video's shape when you
  resize it, and refits when a video of another shape comes up.
- **Toggle Video Window** (Settings > Shortcuts, category *Video*, and the Commander): give it a key to open the
  detached window, bring it in front of Bitwig when it's unpinned and behind, and close it when it's in front.

  ![Detaching the picture into its own window](images/vid-detach.gif)

  ![Writing notes in the piano roll with the video pinned on top](images/vid-pinned-piano-roll.gif)

- **Several videos.** Drop as many as you like, on any tracks: each becomes an **AV track** (a small film icon
  under its track icon in the header) and all their sound plays. As in a video editor, the **highest AV track
  shows** in the panel; where it has a gap, the next one down shows through.

  ![Two videos on two tracks: the top one shows, the lower one fills its gaps](images/vid-several.gif)

- **Mute to hide, groups count.** Muting an AV track hides its picture too, so the next one down shows. Tracks
  inside groups count in the order the arranger lists them, and muting a group mutes the videos in it.

  ![AV tracks in a group, muted and unmuted](images/vid-groups.gif)

## Where the sound copies go

Bitwig can't read sound straight out of a video file, so the mod makes a WAV of it (with ffmpeg or mpv) and that's what
the clip plays. By default the WAVs are kept out of the way in the mod's own data folder (`sounds/`, one
folder per video), not next to your videos. To change that, **Settings > Locations > Video > Sound copies of
videos**:

- **In the Video mod's folder** (default)
- **Next to each video** (as `<name> (sound).wav`)
- **In a folder you choose**: pick it with **Choose Folder for Sound Copies...** in the Video menu

A copy can be deleted once no project uses it; dropping the video again makes it again.

## The Video menu

Right-click a video clip, then **Video**:

- The video's file name, as the menu's title.
- **Remove Video from All Its Clips**: every clip of that video becomes a plain audio clip again.
- **Detach Video to a Window**: the same window as the panel's Detach button, without opening the panel.
- **Film Strip**: *Separate from the waveform* (the default) or *Over the waveform*, and its **Opacity Over the
  Waveform** (10 % to 100 %).
- **Open Sound Copies Folder**, **Choose Folder for Sound Copies...**
- **Describe This Clip**: a diagnostic (what Bitwig holds for the clip), written to the log.

Right-click empty arranger space for **Detach Video to a Window** and **Film Strip** too, and **Forget All
Videos**.

## ffmpeg and mpv

The mod needs one free program to decode the pictures and make the WAVs: **ffmpeg** or **mpv**. Either one does
everything. The zip comes with **ffmpeg** for Windows, macOS (Apple silicon and Intel) and Linux; the mod unpacks
the one for your computer the first time it needs it, so there's nothing else to install.

**mpv instead:** install mpv yourself (from [mpv.io](https://mpv.io/installation/), Homebrew, or your Linux
distribution; on Linux, [`install-mpv.sh`](linux/install-mpv.sh) installs it with your package manager:
`sh install-mpv.sh`) and choose it in **Settings > Locations > Video > Decode pictures with**. The mod finds an mpv
or ffmpeg on the PATH, in Homebrew or in `/usr/bin`. Otherwise ffmpeg comes first and mpv is the fallback.

Bitwig installed as a Flatpak isn't supported by Patchbay; on Linux use Bitwig's .deb or .tar.gz.

The included ffmpeg is FFmpeg 6.0, unchanged: the static builds packaged by
[ffmpeg-static](https://github.com/eugeneware/ffmpeg-static) (GPL). Its licence is in the zip's `tools` folder, and
its source code is attached to each release (`ffmpeg-6.0-source.tar.gz`) and at
[FFmpeg's n6.0 tag](https://github.com/FFmpeg/FFmpeg/tree/n6.0). To build the zip, `sh fetch-ffmpeg.sh all` puts
every system's ffmpeg in `package/tools` first. (Older releases also came as zips per computer, some with mpv
0.41.0; its source is attached to those releases too.)

## Needs

Patchbay's **Panels** framework (for the panel and its button) and **Settings** framework (for the sound copies
option), both part of Patchbay.

## Can't find the Video panel?

If video clips get their film strip but you don't see the Video panel's button:

- **Try the window first:** right-click a video clip > **Video** > **Detach Video to a Window**. It shows the same
  picture without the panel. If the picture plays there, decoding works and only the panel's button is missing.
- **A panel layout mod on** (such as Panel: Streamlined Views) puts the mods' panels in its own row of view
  buttons, not in the bottom bar. Look for **Video** there.
- **Still nothing?** Patchbay's Panels framework writes why it left a panel out to Bitwig's log:
  `BitwigStudio.log` in `%LOCALAPPDATA%\Bitwig Studio` on Windows, `~/Library/Logs/Bitwig` on macOS,
  `~/.BitwigStudio/log` on Linux. Look for lines with "Video" or "panel", and please
  [open an issue](https://github.com/noctaur-dev/noctweaks/issues) with them.

## Limits

- The videos are remembered after a restart, but they aren't tied to a project yet.
- The picture is decoded at up to 960 × 540 and scaled to the panel. Very large videos (4K HEVC or AV1) take more
  work to decode and may lag on slower computers.
- The preview steps through frames 30 times a second.

## Bitwig versions

Built against Bitwig 6.1.4, so Patchbay runs it on 6.0 to 6.1.7 on Windows, macOS and Linux. Tested on Bitwig
6.1.7 on Windows and macOS (Apple silicon).

Not currently tested on Linux. In theory it should work: the Linux zip comes with ffmpeg, so nothing
else is needed, or you can install mpv from your package manager with [`install-mpv.sh`](linux/install-mpv.sh)
(see [ffmpeg and mpv](#ffmpeg-and-mpv) above). The mod finds an installed mpv or ffmpeg in /usr/bin or
anywhere on the PATH.
