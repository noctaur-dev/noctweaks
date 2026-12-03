package io.github.noctaur.mutation;

import bitwig.obf.AQw;   // a value a menu checkbox row shows and sets
import bitwig.obf.VGL;   // Bitwig's value-changed event
import bitwig.obf.dKW;   // a menu
import bitwig.obf.foz;   // a value listener

import com.bitwig.flt.document.core.iface.WSA; // a track

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The Mutate Track submenu: the four amounts, then checkboxes for what a mutation may do and where new devices
 * may come from. The settings are kept between sessions.
 */
final class MutationMenu {
   private MutationMenu() {
   }

   /** One option: its saved key, its label and its default. */
   record Option(String key, String label, boolean def) {
      boolean on() {
         return Mutation.flag(key, def);
      }
   }

   static final Option CHANGE_SETTINGS = new Option("change-settings", "Change Settings", true);
   static final Option KEEP_TONE = new Option("keep-tone", "Keep the Tone (pitch and tuning stay)", true);
   static final Option ADD_EFFECTS = new Option("add-effects", "Add Effects", true);
   static final Option REPLACE_EFFECTS = new Option("replace-effects", "Replace Effects", false);
   static final Option NOTE_EFFECTS = new Option("note-effects", "Add Note Effects", false);
   static final Option GLITCH = new Option("glitch", "Add Glitch and Stutter", false);
   static final Option LISTEN = new Option("listen", "Listen While Mutating (undoes changes that go too far)", true);
   static final Option USE_BITWIG = new Option("use-bitwig", "Use Bitwig's Devices", true);
   static final Option USE_PLUGINS = new Option("use-plugins", "Use My Plug-ins", true);
   static final Option USE_PRESETS = new Option("use-presets", "Use Presets (Bitwig's and Mine)", true);

   private static final List<List<Option>> SECTIONS = List.of(
      List.of(LISTEN),
      List.of(CHANGE_SETTINGS, KEEP_TONE),
      List.of(ADD_EFFECTS, REPLACE_EFFECTS, NOTE_EFFECTS, GLITCH),
      List.of(USE_BITWIG, USE_PLUGINS, USE_PRESETS));

   static final List<Option> ALL = List.of(LISTEN, CHANGE_SETTINGS, KEEP_TONE, ADD_EFFECTS, REPLACE_EFFECTS, NOTE_EFFECTS, GLITCH,
      USE_BITWIG, USE_PLUGINS, USE_PRESETS);

   static void fill(dKW sub) {
      Library.start();   // presets read in the background, ready by the time they're needed
      Learn.load();      // and what was learned before
      List<WSA> tracks = MutationActions.current();
      for (Mutate.Amount a : Mutate.Amount.values()) {
         sub.cfM(a.label + (a.hint.isEmpty() ? "" : " (" + a.hint + ")"), () -> Mutate.start(tracks, a));
      }
      for (List<Option> section : SECTIONS) {
         sub.ELS();
         for (Option o : section) {
            sub.cfM(o.label(), new Check(o));
         }
      }
      sub.ELS();
      // teaching it: ratings, and examples made by hand
      sub.cfM("Good Mutation (learn from it)", () -> Learn.rate(tracks, 1));
      sub.cfM("Not This One (learn from it)", () -> Learn.rate(tracks, -1));
      dKW teach = sub.Hnt("Teach by Example");
      teach.cfM("Copy This Track to Edit by Hand", () -> Learn.teachCopy(tracks));
      teach.ELS();
      for (Mutate.Amount a : Mutate.Amount.values()) {
         teach.cfM("This Edited Copy Is a Good " + a.label, () -> Learn.teach(tracks, a));
      }
      sub.ELS();
      sub.cfM("Listen to This Track (test: writes what it hears to the log)", () -> Listen.probe(tracks));
      sub.ELS();   // the framework's Repeat Last Mutation row goes below
   }

   /** A menu checkbox row for a saved on/off setting (observable, so the row follows it). */
   private static final class Check implements AQw {
      private final Option option;
      private final List<foz> listeners = new CopyOnWriteArrayList<>();

      Check(Option option) {
         this.option = option;
      }

      @Override
      public boolean getBoolValue() {
         return option.on();
      }

      @Override
      public void setBoolValue(boolean b) {
         boolean old = option.on();
         Mutation.setFlag(option.key(), b);
         VGL event = new VGL(this, old, b);   // what Bitwig's rows listen for
         for (foz l : listeners) {
            try {
               l.eventOccurred(event);
            } catch (Throwable t) {
               Mutation.log("Track mutation: menu", t);
            }
         }
      }

      @Override
      public Object getValue() {
         return getBoolValue();
      }

      @Override
      public boolean isSettable() {
         return true;
      }

      @Override
      public void setValue(Object v) {
         if (v instanceof Boolean b) {
            setBoolValue(b);
         }
      }

      @Override
      public boolean isObservable() {
         return true;
      }

      @Override
      public void addListener(foz l) {
         if (l != null) {
            listeners.add(l);
         }
      }

      @Override
      public void removeListener(foz l) {
         listeners.remove(l);
      }
   }
}
