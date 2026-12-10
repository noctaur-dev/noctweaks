package io.github.noctaur.video;

import bml.actions.ActionProvider;
import bml.actions.Actions;

/**
 * The mod's Bitwig actions (Framework: Actions and Menus), so they can have a shortcut in Settings > Shortcuts and
 * are found in the Commander. Toggle Video Window: opens the detached window; when it is open but behind Bitwig's
 * window (unpinned), brings it to the front; when it is in front, closes it.
 */
public final class VideoActions implements ActionProvider {
   @Override
   public void declare(Actions actions) {
      actions.category("noctweaks_video", "Video");
      actions.action("noctweaks_video_toggle_window", "Toggle Video Window")
             .category("noctweaks_video")
             .icon(VideoIcons.VIDEO)
             .onRun(context -> Detach.toggleWindow());
   }
}
