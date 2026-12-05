package io.github.noctaur.editmodes;

import bitwig.obf.*;
import com.bitwig.graphics.SYo;

/**
 * One edit mode as a native editor button, in the style of the side column's Snap, Follow Playback and
 * Auto-Fades buttons ("Borderless"): icon only, dimmed while off, lit while that mode is on.
 *
 * - click an unlit button: its mode is selected and edit mode switches on;
 * - click the lit button: edit mode switches off.
 *
 * On/off goes through the mode button's own click (xcy), as Bitwig's button does. The info pane shows
 * "NAME On/Off" like Bitwig's toggles, plus the mode's keyboard shortcut from the active preset.
 */
public class NocModeButton extends dAd {
   private dCm mode;      // Bitwig's hold-to-open mode button
   private Object choice; // this button's edit mode
   private String name;   // Bitwig's name for it
   private dmX action;    // Bitwig's toggle action for this mode (for its shortcut), or null

   static NocModeButton create(dCm mode, Object choice, String icon, String name, dmX action) {
      NocModeButton b = new NocModeButton();
      b.Hnt(x3t(), TMF);   // as a plain toggle button is built
      b.H_();
      b.mode = mode;
      b.choice = choice;
      b.name = name;
      b.action = action;
      if (icon != null && !icon.isEmpty()) {
         b.TMF(icon);
      } else if (name != null) {
         b.IwV(name);
      }
      if (name != null) {
         b.z3I(name);
      }
      b.iHb("Borderless");   // as the side column's Snap / Follow / Auto-Fades buttons
      b.a_(w3.cfM);
      b.MRY(w3.cfM);
      b.lYc(0.5f);
      b.Hnt((Runnable) b::click);   // with a Runnable set, the toggle doesn't flip itself
      return b;
   }

   /** Lit = edit mode on and this is the selected mode. */
   boolean shouldBeLit() {
      try {
         return mode != null && mode.wuu() && choice.equals(mode.urM());
      } catch (Throwable t) {
         return false;
      }
   }

   void sync() {
      try {
         boolean lit = shouldBeLit();
         if (wuu() != lit) {
            uWE(lit);
         }
      } catch (Throwable t) {
         EditModes.log("Edit mode button: highlight sync failed", t);
      }
   }

   /**
    * The shortcut assigned to this mode's action in the active preset, as Bitwig writes it (" [X]"), or "".
    * lYc() is the keys the action has now; the binding's single default key (what Bitwig's own button hints read)
    * can be a key the preset has since given to another action.
    */
   String shortcut() {
      try {
         if (action == null) {
            return "";
         }
         dRm binding = dpN.TVZ().Dr().FzB(action);
         java.util.List<?> keys = binding == null ? null : binding.lYc();
         if (keys == null || keys.isEmpty() || keys.get(0) == null) {
            return "";
         }
         String first = keys.get(0).toString();
         return first == null || first.isEmpty() ? "" : " [" + first + "]";
      } catch (Throwable t) {
         return "";
      }
   }

   /** Info pane title, as Bitwig's own toggles show it ("GAIN On"): the mode's name. */
   @Override
   public LJt iE_() {
      return new enK((java.util.function.Supplier<String>) () -> name == null ? "" : name);
   }

   /**
    * Info pane value: On / Off, then the shortcut if one is assigned. Built as Bitwig's toggles build it
    * (over the button's "is_selected" value), so the pane updates the moment the button switches.
    */
   @Override
   public LJt iF_() {
      String keys = shortcut();
      return new ioI(LIK(), "Off" + keys, "On" + keys);
   }

   /** No "CLICK <tooltip>" entry in the info pane (the click hint falls back to this text). */
   @Override
   public String abo() {
      return null;
   }

   /** Painted: follow the mode button's state (a shortcut or Undo can change it too). */
   @Override
   public void cfM(SYo g) {
      sync();
      super.cfM(g);
   }

   /** Clicked. */
   void click() {
      dCm n = mode;
      if (n == null) {
         return;
      }
      try {
         if (n.wuu() && choice.equals(n.urM())) {
            n.xcy();   // switch edit mode off, as clicking Bitwig's own button does
            if (n.wuu()) {
               n.uWE(false);
            }
         } else {
            if (!choice.equals(n.urM())) {
               n.tp2(choice);   // the mode button's own "select this choice"
            }
            if (!n.wuu()) {
               n.uWE(true);     // what the mode button's menu does after a mode is picked
               if (!n.wuu()) {
                  n.xcy();
               }
            }
         }
      } catch (Throwable t) {
         EditModes.log("Edit mode button: could not switch the mode", t);
      }
      NocModes.syncAll(n);
   }
}
