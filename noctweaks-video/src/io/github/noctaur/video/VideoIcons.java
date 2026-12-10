package io.github.noctaur.video;

import bitwig.obf.dKW;   // a menu

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

/**
 * The mod's own SVG icons (mod.json resources) as names Bitwig's icon widgets and menus load, from the panel
 * framework (bml.panels.Views.icon from 0.3.0-dev.8, bml.panels.Icons.name before; either renders the mod's SVG
 * with Bitwig's own renderer and tints it as Bitwig's icons). Looked up by reflection: without them, no icon.
 */
final class VideoIcons {
   private VideoIcons() {
   }

   static final String VIDEO = "video_icon";        // the film frame with a play triangle (the Video panel's button)
   static final String AV_TRACK = "av_track_icon";  // a film strip drawn like Bitwig's track icons

   private static final Map<String, String> NAMES = new HashMap<>();
   private static Method icon;
   private static boolean looked;

   /** The icon name for one of the mod's icon resources, or null when it can't be had. */
   static synchronized String name(String resource) {
      if (NAMES.containsKey(resource)) {
         return NAMES.get(resource);
      }
      String n = null;
      try {
         if (!looked) {
            looked = true;
            try {   // Panel framework 0.3.0-dev.8 and later
               icon = Class.forName("bml.panels.Views").getMethod("icon", String.class, String.class);
            } catch (ClassNotFoundException | NoSuchMethodException e) {   // earlier: the same, not public yet
               icon = Class.forName("bml.panels.Icons").getDeclaredMethod("name", String.class, String.class);
               icon.setAccessible(true);
            }
         }
         if (icon != null) {
            n = (String) icon.invoke(null, "noctweaks-video", resource);
         }
      } catch (Throwable t) {
         Video.log("Video: icon " + resource + " (needs a newer Panel Management framework)", t);
      }
      NAMES.put(resource, n);
      return n;
   }

   /** A submenu with the Video icon, as Bitwig's own submenus with icons are made; without one if it can't. */
   static dKW submenu(dKW menu, String text) {
      String i = name(VIDEO);
      if (i != null) {
         try {
            return menu.cfM(text, i);
         } catch (Throwable t) {
            Video.log("Video: submenu icon", t);
         }
      }
      return menu.Hnt(text);
   }
}
