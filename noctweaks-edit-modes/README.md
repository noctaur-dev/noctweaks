# Editor: Edit Modes Strip

Part of **NocTweaks** by noctaur.

**[Download the latest release](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-edit-modes-0.4.0)** (0.4.0), then add the zip in Patchbay with *Add Mod…*.

**New in 0.4.0:** the modes are native buttons in the editor's side column, under Bitwig's mode button and styled
like its Snap and Follow Playback buttons, with Bitwig's names as tooltips and each mode's shortcut in the info bar.
Thanks to [Dimik2](https://github.com/Dimik2) ([#5](https://github.com/noctaur-dev/noctweaks/pull/5)).

**New in 0.3.0:** click the lit mode to switch edit mode off, and a mode to switch it back on; the strip now
replaces Bitwig's hold-to-open button, with a setting to keep the button too. Thanks to
[Dimik2](https://github.com/Dimik2) for both
([#1](https://github.com/noctaur-dev/noctweaks/pull/1), [#2](https://github.com/noctaur-dev/noctweaks/pull/2)).

Bitwig 6 hides the editor's edit modes behind a hold-to-open button in the editor's bottom-left corner: the
note expressions in the piano roll, and Stretch, Gain, Pan, Transpose, Formant and Onsets in the audio
editor. This mod replaces that button with one button per mode, so each mode is one click away. A lit button
is the mode that's on; click it again to switch edit mode off.

The buttons look and behave like the editor's own Snap and Auto-Fades buttons: dimmed while off, lit while
on, with Bitwig's name for each mode as the tooltip. Hovering one shows it in the info bar the way Bitwig's
toggles do (**GAIN** On), plus the mode's keyboard shortcut in square brackets when the active shortcut
preset has one (**GAIN** On [G]).

To keep Bitwig's own hold-to-open button as well, untick **Settings > User Interface > Edit Modes Strip >
Hide the hold-to-open mode button**.

![The edit modes strip in the piano roll](images/edit-modes.gif)

It works the same in the audio editor, with Stretch, Gain, Pan, Transpose, Formant and Onsets:

![The edit modes strip in the audio editor](images/edit-modes-audio.png)

## Notes

- The buttons drive Bitwig's own mode button, so clicking one is the same as picking the mode from its menu.
- The shortcut comes from the keys the mode's action has in the active preset (Settings > Shortcuts, "Toggle
  Edit Note Gain" and so on). Velocity, Release Velocity and Chance have no action, so no shortcut.
- The setting needs Patchbay's **Settings** framework, part of Patchbay.
- Thanks to [Dimik2](https://github.com/Dimik2) for the on/off fix and hiding the original button.
- Built against Bitwig 6.1.4, Patchbay's reference version, so Patchbay can run it on every Bitwig version it
  supports (6.0 to 6.1.7) on Windows, macOS and Linux. So far it has only been tested on Windows with 6.1.7.
- Not affiliated with Bitwig: an unofficial community project, not made, endorsed or supported by Bitwig GmbH.
