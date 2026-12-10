package io.github.noctaur.editmodes;

import bitwig.obf.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * NocTweaks: Edit Modes. The editor's edit modes always visible.
 *
 * Bitwig 6 hides the editor's edit modes (audio: Stretch, Gain, Pan, Transpose, Formant, Onsets;
 * notes: the note expressions) behind a hold-to-open button in the editor's bottom-left corner. That
 * button is a stock option button (dCm) whose choices are those modes. This puts one native button per
 * mode (NocModeButton, styled like the column's Snap and Auto-Fades buttons) right under it, so every
 * mode is one click away. The original hold-to-open button is hidden, the buttons replacing it, unless
 * Settings > User Interface > Edit Modes Strip keeps it.
 */
public final class NocModes {
   private NocModes() {
   }

   private static final Map<Object, Object[]> DONE = Collections.synchronizedMap(new WeakHashMap<>());
   private static volatile boolean disabled;
   private static volatile boolean loggedLayout;
   private static int stripsLogged;

   public static void drawn(Object button) {
      try {
         if (disabled || !(button instanceof dCm n)) {
            return;
         }
         Object[] state = DONE.get(n);
         if (state != null && state[0] == Boolean.TRUE) {
            return;   // already handled; the buttons follow the mode button by themselves
         }
         List<Object> options = new ArrayList<>();
         n.cfM((java.util.function.Consumer<Object>)options::add);
         if (options.isEmpty() || !isEditMode(options.get(0))) {
            DONE.put(n, new Object[]{Boolean.TRUE});   // some other option button: leave it alone
            return;
         }
         Object[] mine = {Boolean.TRUE, null};
         DONE.put(n, mine);
         Fq.cfM(() -> mine[1] = insertButtons(n, options));
      } catch (Throwable t) {
         disabled = true;
         EditModes.log("Edit mode strip disabled", t);
      }
   }

   static boolean isEditMode(Object option) {
      return option instanceof Xx1 || option instanceof hJh;
   }

   private static String text(Object value) {
      try {
         if (value instanceof LJt v) {
            Object s = v.get();
            return s == null ? null : s.toString();
         }
      } catch (Throwable ignored) {
      }
      return null;
   }

   private static List<NocModeButton> insertButtons(dCm n, List<Object> options) {
      try {
         Object up = n.RbC();
         if (!(up instanceof dvW parent)) {
            EditModes.log("Edit mode buttons: the mode button has no parent", null);
            return null;
         }
         dru labels = n.Hnt instanceof dru r ? r : null;   // the mode button's label provider (notes only)
         dqL icons = n.FzB instanceof dqL q ? q : null;    // the mode button's icon provider
         List<NocModeButton> buttons = new ArrayList<>();
         int at = parent.jm_().indexOf(n);
         int pos = at < 0 ? parent.jm_().size() : at + 1;
         StringBuilder names = new StringBuilder();
         for (Object o : options) {
            String icon = icons == null ? null : text(icons.getIconName(o));
            String name = null;
            try {
               name = text(n.qoU(o));   // the name Bitwig's own mode menu shows
            } catch (Throwable t) {
               EditModes.log("Edit mode buttons: no name for " + o, t);
            }
            if ((name == null || name.isEmpty()) && labels != null) {
               name = text(labels.getLabel(o));
            }
            if (name == null || name.isEmpty()) {
               String raw = String.valueOf(o).replace('_', ' ').toLowerCase();
               name = raw.isEmpty() ? raw : Character.toUpperCase(raw.charAt(0)) + raw.substring(1);
            }
            NocModeButton b = NocModeButton.create(n, o, icon, name, actionFor(o));
            parent.IwV(b, pos++);
            b.sync();
            buttons.add(b);
            names.append(o).append(' ');
         }
         if (hideButton()) {
            showButton(n, false);   // the buttons replace the hold-to-open mode button
         }
         if (stripsLogged++ < 6) {
            EditModes.log("Edit mode buttons: " + names + "(button shows " + n.urM() + ")", null);
         }
         if (!loggedLayout) {
            loggedLayout = true;
            EditModes.log("Edit mode buttons added (" + options.size() + " modes, " + parent.getClass().getName()
               + ", labels " + (labels != null) + ", icons " + (icons != null) + ")", null);
         }
         return buttons;
      } catch (Throwable t) {
         disabled = true;
         EditModes.log("Edit mode buttons could not be added", t);
         return null;
      }
   }

   /**
    * Bitwig's own toggle action for a mode (Settings > Shortcuts: "Toggle Edit Note Gain" and so on), used
    * only to show its shortcut. Velocity, Release Velocity and Chance have none.
    */
   static dmX actionFor(Object o) {
      try {
         String m = String.valueOf(o);
         if (o instanceof Xx1) {   // audio editor
            switch (m) {
               case "STRETCH": return aMh.ODA;
               case "GAIN": return aMh.tp2;
               case "PAN": return aMh.Ucl;
               case "TRANSPOSE": return aMh.MIO;
               case "FORMANT": return aMh.iCS;
               case "ONSETS": return aMh.vpw;
               default: return null;
            }
         }
         if (o instanceof hJh) {   // notes (and notes + audio together)
            switch (m) {
               case "TRANSPOSE": return aMh.nVd;
               case "PRESSURE": return aMh.ucQ;
               case "GAIN": return aMh.qoU;
               case "PAN": return aMh.LaE;
               case "TIMBRE": return aMh.hbP;
               case "FORMANT": return aMh.iCS;
               case "STRETCH": return aMh.ODA;
               default: return null;
            }
         }
      } catch (Throwable t) {
         EditModes.log("Edit mode buttons: no action for " + o, t);
      }
      return null;
   }

   /** After a click, update every button of that mode button at once. */
   static void syncAll(dCm n) {
      try {
         Object[] state = DONE.get(n);
         if (state != null && state.length > 1 && state[1] instanceof List<?> list) {
            for (Object b : list) {
               if (b instanceof NocModeButton m) {
                  m.sync();
               }
            }
         }
      } catch (Throwable t) {
         EditModes.log("Edit mode buttons: sync failed", t);
      }
   }

   // ---------- hiding Bitwig's own mode button (Settings > User Interface > Edit Modes Strip) ----------

   private static final String HIDE_KEY = "hide-mode-button";

   /** Whether the strip replaces the hold-to-open mode button (the default) or sits beside it. */
   static boolean hideButton() {
      try {
         return Boolean.parseBoolean(EditModes.MOD.settings().get(HIDE_KEY, "true"));
      } catch (Throwable t) {
         return true;
      }
   }

   static void setHideButton(Boolean hide) {
      boolean h = hide == null || hide;
      try {
         EditModes.MOD.settings().put(HIDE_KEY, Boolean.toString(h));
         EditModes.MOD.settings().flush();
      } catch (Throwable t) {
         EditModes.log("Edit mode strip: could not save the setting", t);
      }
      // the editors already open follow straight away
      try {
         Fq.cfM(() -> {
            Object[] keys;
            synchronized (DONE) {
               keys = DONE.keySet().toArray();
            }
            for (Object k : keys) {
               Object[] state = DONE.get(k);
               if (k instanceof dCm n && state != null && state.length > 1 && state[1] != null) {
                  showButton(n, !h);
               }
            }
         });
      } catch (Throwable t) {
         EditModes.log("Edit mode strip: could not update the mode buttons", t);
      }
   }

   private static void showButton(dCm n, boolean show) {
      try {
         n.t_(show);
      } catch (Throwable t) {
         EditModes.log("Edit mode strip: could not " + (show ? "show" : "hide") + " the mode button", t);
      }
   }
}
