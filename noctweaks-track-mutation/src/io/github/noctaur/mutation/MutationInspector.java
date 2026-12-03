package io.github.noctaur.mutation;

import bml.inspector.BlockContext;
import bml.inspector.Blocks;
import bml.inspector.Context;
import bml.inspector.InspectorProvider;
import bml.inspector.Rows;


/**
 * Track Mutation's block in the Track Inspector: the same options as the Mutate Track menu's checkboxes, folded
 * into a few dropdown rows that can be changed one after another (a menu closes on every click), and what the
 * last mutation did.
 */
public final class MutationInspector implements InspectorProvider {
   private static final String[] OFF_ON = { "Off", "On" };

   public MutationInspector() {
   }

   @Override
   public void declare(Blocks blocks) {
      blocks.block("mutation", "Track Mutation")
            .in(Context.TRACK)
            .bottom()
            .content(MutationInspector::rows);
   }

   private static final MutationMenu.Option[] SOURCES = { MutationMenu.USE_BITWIG, MutationMenu.USE_PLUGINS,
      MutationMenu.USE_PRESETS };
   /** Which of Bitwig's devices, plug-ins and presets each Sources choice uses. */
   private static final boolean[][] SOURCE_SETS = {
      { true, true, true }, { true, false, false }, { false, true, false }, { false, false, true },
      { true, false, true }, { true, true, false }, { false, true, true } };
   private static final String[] SOURCE_LABELS = { "All", "Bitwig", "Plug-ins", "Presets", "Bitwig + Presets",
      "Bitwig + Plug-ins", "Plug-ins + Presets" };

   /** Eight short rows (the options folded together), so the block stays short in the Inspector. */
   private static Object rows(BlockContext c) {
      return Rows.column(
         Rows.choice(c, "Settings", new String[] { "Off", "Keep tone", "Any" }, MutationInspector::settings,
            MutationInspector::setSettings).row(),
         Rows.choice(c, "Effects", new String[] { "Off", "Add", "Replace", "Both" }, MutationInspector::effects,
            MutationInspector::setEffects).row(),
         onOff(c, "Note FX", MutationMenu.NOTE_EFFECTS),
         onOff(c, "Glitch", MutationMenu.GLITCH),
         onOff(c, "Listen", MutationMenu.LISTEN),
         Rows.choice(c, "Sources", SOURCE_LABELS, MutationInspector::sources, MutationInspector::setSources).row(),
         Rows.text(c, "Last", () -> Mutate.lastSummary.isEmpty() ? "Right-click a track > Mutate Track" : Mutate.lastSummary),
         Rows.choice(c, "Rate", new String[] { "–", "Good", "Not this" }, () -> Learn.lastRating, i -> {
            if (i == 1) {
               Learn.rate(null, 1);
            } else if (i == 2) {
               Learn.rate(null, -1);
            }
         }).row());
   }

   private static Object onOff(BlockContext c, String label, MutationMenu.Option o) {
      return Rows.choice(c, label, OFF_ON, () -> o.on() ? 1 : 0, i -> Mutation.setFlag(o.key(), i == 1)).row();
   }

   private static int settings() {
      return !MutationMenu.CHANGE_SETTINGS.on() ? 0 : MutationMenu.KEEP_TONE.on() ? 1 : 2;
   }

   private static void setSettings(int i) {
      Mutation.setFlag(MutationMenu.CHANGE_SETTINGS.key(), i > 0);
      if (i > 0) {
         Mutation.setFlag(MutationMenu.KEEP_TONE.key(), i == 1);
      }
   }

   private static int effects() {
      return (MutationMenu.ADD_EFFECTS.on() ? 1 : 0) + (MutationMenu.REPLACE_EFFECTS.on() ? 2 : 0);
   }

   private static void setEffects(int i) {
      Mutation.setFlag(MutationMenu.ADD_EFFECTS.key(), (i & 1) != 0);
      Mutation.setFlag(MutationMenu.REPLACE_EFFECTS.key(), (i & 2) != 0);
   }

   private static int sources() {
      for (int i = 0; i < SOURCE_SETS.length; i++) {
         boolean same = true;
         for (int k = 0; k < SOURCES.length; k++) {
            same &= SOURCES[k].on() == SOURCE_SETS[i][k];
         }
         if (same) {
            return i;
         }
      }
      return 0;   // none on: shown as All (a mutation with no source adds nothing new)
   }

   private static void setSources(int i) {
      for (int k = 0; k < SOURCES.length; k++) {
         Mutation.setFlag(SOURCES[k].key(), SOURCE_SETS[i][k]);
      }
   }
}
