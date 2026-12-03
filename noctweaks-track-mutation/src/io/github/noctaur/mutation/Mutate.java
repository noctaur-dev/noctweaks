package io.github.noctaur.mutation;

import bitwig.obf.Fq;    // Bitwig's UI thread
import bitwig.obf.HhZ;   // a device's kind (note to note, note to audio, audio to audio)
import bitwig.obf.lUL;   // a document file's content
import bitwig.obf.uMW;   // a preset of one of Bitwig's devices
import bitwig.obf.Opy;   // a numeric parameter of one of Bitwig's devices
import bitwig.obf.Qe;    // an on/off parameter
import bitwig.obf.aL;    // a parameter's range
import bitwig.obf.bDH;   // a parameter (any kind)
import bitwig.obf.big;   // a project's track view (header.UNj() is the track selection)
import bitwig.obf.iJW;   // Bitwig's application (folders)
import bitwig.obf.xJo;   // a channel: a track's mixer and devices
import bitwig.obf.zlI;   // makes a device from a browser item (as the browser does)

import com.bitwig.base.async.oRV;                          // "done" callback
import com.bitwig.flt.document.core.iface.WSA;              // a track
import com.bitwig.flt.document.core.iface.iYN;              // something with a name
import com.bitwig.flt.document.core.master.IbI;             // a browser item: a file and what it holds
import com.bitwig.flt.document.core.master.TL;              // a track or group (knows its group)
import com.bitwig.flt.document.core.master.g2L;             // a project
import com.bitwig.flt.document.core.master.ruS;             // a project's (or group's) track list
import com.bitwig.flt.document.core.master.zwV;             // a track
import com.bitwig.flt.document.core.master.device.AxS;      // one of Bitwig's devices
import com.bitwig.flt.document.core.master.device.EBm;      // a plug-in parameter
import com.bitwig.flt.document.core.master.device.IPO;      // a list of devices or chains
import com.bitwig.flt.document.core.master.device.ISf;      // a device chain
import com.bitwig.flt.document.core.master.device.Oug;      // a Bitwig device (its parameters and parts)
import com.bitwig.flt.document.core.master.device.cEc;      // a plug-in device (its parameters)
import com.bitwig.flt.document.core.master.device.xJ;       // a nested chain (in a layer, a chain device...)
import com.bitwig.flt.document.core.master.device.xlG;      // a device

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Track Mutation: right-click a track header > Mutate Track > Light / Medium / Strong / Wild.
 *
 * <p>The track is copied (Bitwig's own track copy, plug-in states and all) just below the original, and the
 * copy is mutated; the original is never touched. A mutation:
 * <ul>
 * <li>nudges the settings of every device on the copy, Bitwig's devices and plug-ins alike (through Bitwig's
 *     own parameters, the ones it shows for each device), nested chains and layers too. How many settings move,
 *     and how far, depends on the amount; output levels, bypass, tuning, MIDI CC and unnamed plug-in slots are
 *     left alone;</li>
 * <li>can add new effects at the end of the copy's chain (Medium sometimes, Strong one, Wild one or two), from
 *     Bitwig's own effects and, if allowed, the audio-effect plug-ins Bitwig has scanned; a new effect's mix is
 *     set part way where it has one.</li>
 * </ul>
 * Every mutation has a seed, written to the log, and is one undo step after the copy.
 */
final class Mutate {
   private Mutate() {
   }

   /** How much a mutation changes. */
   enum Amount {
      LIGHT("Light", "close to the original", 0.35, 0.05, 0.00, 0.00, 0, 1, 0.15, 0.10, 0.25),
      MEDIUM("Medium", "", 0.55, 0.11, 0.04, 0.03, 1, 2, 0.25, 0.15, 0.35),
      STRONG("Strong", "", 0.70, 0.19, 0.10, 0.06, 1, 2, 0.40, 0.25, 0.50),
      WILD("Wild", "traces of the original", 0.95, 0.38, 0.22, 0.20, 2, 3, 0.60, 0.35, 0.70);

      final String label;
      final String hint;
      final double share;   // how many of the settings move
      final double spread;  // how far (a share of each setting's range)
      final double flip;    // chance an on/off setting switches
      final double jump;    // chance a setting jumps anywhere in its range
      final int effects;    // new effects at most
      final int noteTier;   // how far a new note effect may go (1 timing and feel ... 3 arpeggios and chords)
      final double replace; // chance an effect is replaced (with Replace Effects)
      final double mixLo;   // a new effect's mix, from
      final double mixHi;   // ... to

      Amount(String label, String hint, double share, double spread, double flip, double jump, int effects, int noteTier,
         double replace, double mixLo, double mixHi) {
         this.label = label;
         this.hint = hint;
         this.share = share;
         this.spread = spread;
         this.flip = flip;
         this.jump = jump;
         this.effects = effects;
         this.noteTier = noteTier;
         this.replace = replace;
         this.mixLo = mixLo;
         this.mixHi = mixHi;
      }
   }

   /**
    * The kinds of effect each amount adds: Light and Medium keep to effects that colour a sound without changing what
    * it is; Strong adds distortion; Wild anything. Glitch and Stutter adds its own whatever the amount.
    */
   static final Set<String> GENTLE = Set.of("eq", "filter", "modulation", "delay", "reverb", "space", "dynamics");
   static final Set<String> STRONGER = Set.of("eq", "filter", "modulation", "delay", "reverb", "space", "dynamics",
      "distortion", "other");

   static Set<String> allowed(Amount a) {
      return a == Amount.WILD ? null : a == Amount.STRONG ? STRONGER : GENTLE;
   }

   /** What the last mutation did, for the Inspector. */
   static volatile String lastSummary = "";

   /** The amount of the last mutation (for Repeat Last Mutation), Medium at first. */
   static Amount last() {
      try {
         return Amount.valueOf(Mutation.text("last-amount", "MEDIUM"));
      } catch (Throwable t) {
         return Amount.MEDIUM;
      }
   }


   // ------------------------------------------------------------------ menu

   /** The tracks a track menu was opened on. */
   static List<WSA> selected(big header) {
      List<WSA> out = new ArrayList<>();
      try {
         for (Object o : header.UNj().FzB()) {
            if (o instanceof WSA w) {
               out.add(w);
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: no track selection", t);
      }
      return out;
   }

   // ------------------------------------------------------------------ copy

   static void start(List<WSA> tracks, Amount amount) {
      Mutation.setText("last-amount", amount.name());
      Library.start();
      for (WSA track : tracks) {
         try {
            copy(track, amount, new Random().nextLong());
         } catch (Throwable t) {
            Mutation.log("Track mutation: could not start", t);
         }
      }
   }

   /** Copies the track just below itself, then mutates the copy. */
   static void copy(WSA track, Amount amount, long seed) {
      String name = name(track);
      duplicate(track, "for a " + amount.label + " mutation (seed " + seed + ")", (made, project, list) ->
         // let plug-ins in the copy load and report their parameters first
         later(1500, () -> {
            if (MutationMenu.LISTEN.on()) {
               Guided.run(made, project, list, name, amount, seed);   // each change listened to, kept only if it fits
            } else {
               mutate(made, project, list, name, amount, seed);
            }
         }));
   }

   interface Copied {
      void made(Object copy, g2L project, ruS list);
   }

   /** Copies the track just below itself and hands the copy over (on Bitwig's UI thread). */
   static void duplicate(WSA track, String why, Copied then) {
      g2L project = project(track);
      if (project == null) {
         Mutation.log("Track mutation: can't find the track's project", null);
         return;
      }
      Object[] place = place(track);
      if (place == null) {
         place = find(project.spd(), track, 0);
      }
      if (place == null) {
         Mutation.log("Track mutation: can't find where the track is (" + track.getClass().getName() + ", "
            + describe(track) + ")", null);
         return;
      }
      ruS list = (ruS) place[0];
      int at = (Integer) place[1];
      Set<Object> before = snapshot(list);
      String name = name(track);
      Runnable found = () -> {
         Object copy = null;
         try {
            for (int i = 0; i < list.ugU(); i++) {
               Object t = list.FzB(i);
               if (!before.contains(t)) {
                  copy = t;
                  break;
               }
            }
         } catch (Throwable t) {
            Mutation.log("Track mutation: can't find the copy", t);
         }
         if (copy == null) {
            Mutation.log("Track mutation: the copy of " + name + " didn't arrive", null);
            return;
         }
         then.made(copy, project, list);
      };
      final boolean[] done = { false };
      Runnable once = () -> {
         synchronized (done) {
            if (done[0]) {
               return;
            }
            done[0] = true;
         }
         found.run();
      };
      list.cfM(new ArrayList<Object>(List.of(track)), at + 1, true, new oRV() {
         @Override
         public void cfM(Object result) {
            Fq.MRY(once);
         }

         @Override
         public void cfM(Exception e) {
            Mutation.log("Track mutation: copying " + name + " failed", e);
         }
      }, null);
      later(10000, once);   // in case the copy never reports back
      Mutation.log("Track mutation: copying " + name + " " + why, null);
   }

   /** A setting's value as a share of its range (0 to 1; a switch 0 or 1), or NaN. */
   static double share(bDH p) {
      try {
         if (p instanceof EBm plugin) {
            aL r = plugin.brP();
            double lo = r == null ? 0 : r.wGc(), hi = r == null ? 1 : r.qoU();
            return hi > lo ? (plugin.hUR() - lo) / (hi - lo) : Double.NaN;
         }
         if (p instanceof Opy num) {
            aL r = num.jHi();
            if (r == null || !(r.qoU() > r.wGc())) {
               return Double.NaN;
            }
            return (num.iCS() - r.wGc()) / (r.qoU() - r.wGc());
         }
         if (p instanceof Qe onOff) {
            return onOff.Grk() ? 1 : 0;
         }
      } catch (Throwable ignored) {
      }
      return Double.NaN;
   }

   /** A raw value {@link #value} gave, as a share of the setting's range, or NaN. */
   static double shareOf(bDH p, Object raw) {
      try {
         if (raw instanceof Boolean b) {
            return b ? 1 : 0;
         }
         if (!(raw instanceof Double v)) {
            return Double.NaN;
         }
         aL r = p instanceof EBm plugin ? plugin.brP() : p instanceof Opy num ? num.jHi() : null;
         double lo = r == null ? 0 : r.wGc(), hi = r == null ? 1 : r.qoU();
         return hi > lo ? (v - lo) / (hi - lo) : Double.NaN;
      } catch (Throwable t) {
         return Double.NaN;
      }
   }

   /** The device a setting belongs to (the nearest one above it), or null. */
   static xlG owner(Object p) {
      try {
         return (xlG) ((com.bitwig.ramona.core.AVL) p).IwV(xlG.class);
      } catch (Throwable t) {
         return null;
      }
   }

   static void later(long ms, Runnable r) {
      new java.util.Timer(true).schedule(new java.util.TimerTask() {
         @Override
         public void run() {
            Fq.cfM(r);
         }
      }, ms);
   }

   // ------------------------------------------------------------------ mutate

   static void mutate(Object copy, g2L project, ruS list, String name, Amount amount, long seed) {
      Random rnd = new Random(seed);
      int[] moved = { 0 }, seen = { 0 }, devices = { 0 };
      List<String> added = new ArrayList<>();
      NocUndo edit = new NocUndo();
      boolean began = false;
      try {
         began = edit.cfM(project, "Mutate Track");
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not start an undo step", t);
      }
      try {
         xJo channel = channel(copy);
         ISf chain = channel == null ? null : channel.KAS();
         if (chain == null) {
            Mutation.log("Track mutation: the copy has no device chain (" + copy.getClass().getName() + ")", null);
            return;
         }
         Options o = new Options(project);
         // the devices already there
         Set<Object> walked = Collections.newSetFromMap(new IdentityHashMap<>());
         Set<String> categories = new HashSet<>();
         walk(chain, 0, walked, d -> {
            devices[0]++;
            categories.add(Pool.category(deviceName(d)));
            if (o.change) {
               mutateDevice(d, amount, rnd, moved, seen, o.keepTone);
            }
         });
         List<xlG> later = new ArrayList<>();   // plug-ins added: their settings once they have loaded
         if (o.replace) {
            replaceEffects(chain, amount, rnd, o, categories, added, later);
         }
         if (o.noteEffects) {
            addNoteEffects(chain, amount, rnd, o, added);
         }
         if (o.glitch) {
            int n = amount == Amount.WILD ? 1 + rnd.nextInt(2) : 1;
            for (int i = 0; i < n; i++) {
               addGlitch(chain, amount, rnd, o, categories, added, later);
            }
         }
         // a track with few settings to move (a plug-in that shows Bitwig only a few) gets an effect more,
         // so that Light and Medium are still heard
         boolean few = seen[0] < 8;
         if (o.addEffects && (amount.effects > 0 || few)) {
            int n = switch (amount) {
               case LIGHT -> few ? 1 : 0;
               case MEDIUM -> few || rnd.nextDouble() < 0.6 ? 1 : 0;
               case STRONG -> few ? 2 : 1;
               case WILD -> 1 + rnd.nextInt(2);
            };
            for (int i = 0; i < n; i++) {
               Pool.Fx fx = Pool.pick(rnd, o.from, categories, false, allowed(amount));
               if (fx == null) {
                  break;
               }
               xlG d = insert(chain, fx, project, chain.HL().size(), added);
               if (d != null) {
                  categories.add(fx.category);
                  settle(d, fx, amount, rnd, o, later);
               }
            }
         }
         // named last: Bitwig names a track after its instrument while its name hasn't been set, and
         // adding devices can do that again
         String mutant = rename(copy, list, name);
         if (!later.isEmpty()) {
            later(2500, () -> settleLoaded(later, project, amount, seed, o));
         }
         if (mutant != null) {
            later(800, () -> keepName(copy, project, mutant));
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: mutating " + name + " failed", t);
      } finally {
         if (began) {
            try {
               edit.MRY();
            } catch (Throwable t) {
               Mutation.log("Track mutation: could not finish the undo step", t);
            }
         }
      }
      Mutation.log("Track mutation: " + amount.label + " mutation of " + name + " (seed " + seed + "): " + moved[0] + " of "
         + seen[0] + " settings changed on " + devices[0] + " device(s)"
         + (added.isEmpty() ? "" : "; added " + String.join(", ", added)), null);
      lastSummary = amount.label + ": " + moved[0] + " settings" + (added.isEmpty() ? "" : ", added " + String.join(", ", added));
   }

   interface DeviceVisitor {
      void visit(xlG device);
   }

   /** Every device in a chain, and in the chains and layers inside its devices. */
   static void walk(Object o, int depth, Set<Object> walked, DeviceVisitor visit) {
      if (o == null || depth > 12 || !walked.add(o)) {
         return;
      }
      try {
         if (o instanceof xlG d) {
            visit.visit(d);
            if (d instanceof Oug n) {
               try {
                  for (Object part : new ArrayList<Object>(n.puu().E3())) {
                     walk(part, depth + 1, walked, visit);
                  }
               } catch (Throwable ignored) {
               }
            }
            for (Object inner : inside(d)) {   // a layer device's layers, a chain device's chain...
               walk(inner, depth + 1, walked, visit);
            }
         } else if (o instanceof xJ nested) {
            walk(nested.KAS(), depth + 1, walked, visit);
         } else if (o instanceof IPO items) {   // a chain's devices, a layer device's chains
            for (Object x : new ArrayList<Object>(items.HL())) {
               walk(x, depth + 1, walked, visit);
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: walking " + o.getClass().getName(), t);
      }
   }

   /**
    * The chains a device holds (an Instrument Layer's layers, a Chain's devices, an FX Selector's choices): found
    * among the device's own fields, keeping only what sits inside this device (its nearest device above is this
    * one), so a reference to another track's device is never followed.
    */
   static List<Object> inside(xlG d) {
      List<Object> out = new ArrayList<>();
      Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
      seen.add(d);
      fields(d, d, 0, seen, out);
      return out;
   }

   /**
    * Looks through an object's fields for chains and devices inside {@code d}; objects between (a layer list, a
    * slot) are looked through too, a few levels down.
    */
   static void fields(Object o, xlG d, int depth, Set<Object> seen, List<Object> out) {
      for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
         for (java.lang.reflect.Field f : c.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()
               || f.getType() == String.class) {
               continue;
            }
            Object v;
            try {
               f.setAccessible(true);
               v = f.get(o);
            } catch (Throwable t) {
               continue;
            }
            if (v instanceof java.util.Collection<?> col) {
               for (Object x : new ArrayList<Object>(col)) {
                  consider(x, d, depth, seen, out);
               }
            } else if (v instanceof Object[] arr) {
               for (Object x : arr) {
                  consider(x, d, depth, seen, out);
               }
            } else {
               consider(v, d, depth, seen, out);
            }
         }
      }
   }

   static void consider(Object v, xlG d, int depth, Set<Object> seen, List<Object> out) {
      if (!(v instanceof com.bitwig.ramona.core.AVL) || v instanceof bDH || !seen.add(v) || !below(v, d)) {
         return;
      }
      if (v instanceof IPO || v instanceof xJ || v instanceof xlG) {
         out.add(v);
      } else if (depth < 3) {
         fields(v, d, depth + 1, seen, out);   // something in between: look inside it
      }
   }

   /** The settings inside a device's part, looked for among its fields a few levels down (not nested devices'). */
   static void partSettings(Object o, xlG d, int depth, Set<Object> seen, List<Object> out) {
      if (!(o instanceof com.bitwig.ramona.core.AVL) || o instanceof xlG || o instanceof IPO || o instanceof xJ
         || depth > 4 || !seen.add(o) || !below(o, d)) {
         return;
      }
      if (o instanceof bDH) {
         out.add(o);
         return;
      }
      for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
         for (java.lang.reflect.Field f : c.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()
               || f.getType() == String.class) {
               continue;
            }
            Object v;
            try {
               f.setAccessible(true);
               v = f.get(o);
            } catch (Throwable t) {
               continue;
            }
            if (v instanceof java.util.Collection<?> col) {
               for (Object x : new ArrayList<Object>(col)) {
                  partSettings(x, d, depth + 1, seen, out);
               }
            } else if (v instanceof Object[] arr) {
               for (Object x : arr) {
                  partSettings(x, d, depth + 1, seen, out);
               }
            } else {
               partSettings(v, d, depth + 1, seen, out);
            }
         }
      }
   }

   /** Whether v sits inside device d (its nearest device above is d). */
   static boolean below(Object v, xlG d) {
      try {
         return ((com.bitwig.ramona.core.AVL) v).IwV(xlG.class) == d;
      } catch (Throwable t) {
         return false;
      }
   }

   /**
    * The settings on a device's remote controls pages (its "macros": the eight knobs per page a preset's maker set
    * up), for every device in the chain. Found through the device's pages object, a few levels down its fields.
    */
   static Set<Object> macros(Object chain) {
      Set<Object> out = Collections.newSetFromMap(new IdentityHashMap<>());
      Set<Object> walked = Collections.newSetFromMap(new IdentityHashMap<>());
      walk(chain, 0, walked, d -> {
         try {
            Object pages = d.kIh();
            List<Object> found = new ArrayList<>();
            pages(pages, 0, Collections.newSetFromMap(new IdentityHashMap<>()), found);
            for (Object page : found) {
               com.bitwig.flt.document.core.master.device.vNq p = (com.bitwig.flt.document.core.master.device.vNq) page;
               for (int i = 0; i < 16; i++) {
                  Object slot;
                  try {
                     slot = p.Hnt(i);
                  } catch (Throwable t) {
                     break;
                  }
                  if (slot instanceof com.bitwig.flt.document.core.master.device.iKw k) {
                     try {
                        bDH target = k.LaE();
                        if (target != null) {
                           out.add(target);
                        }
                     } catch (Throwable ignored) {
                     }
                  }
               }
            }
         } catch (Throwable ignored) {
         }
      });
      return out;
   }

   private static void pages(Object o, int depth, Set<Object> seen, List<Object> out) {
      if (o == null || depth > 3 || !seen.add(o)) {
         return;
      }
      if (o instanceof com.bitwig.flt.document.core.master.device.vNq) {
         out.add(o);
         return;
      }
      if (o instanceof java.util.Collection<?> c) {
         for (Object x : new ArrayList<Object>(c)) {
            pages(x, depth + 1, seen, out);
         }
         return;
      }
      if (!(o instanceof com.bitwig.ramona.core.AVL) || o instanceof xlG && depth > 0) {
         return;
      }
      for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
         for (java.lang.reflect.Field f : c.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) {
               continue;
            }
            try {
               f.setAccessible(true);
               Object v = f.get(o);
               if (v instanceof Object[] arr) {
                  for (Object x : arr) {
                     pages(x, depth + 1, seen, out);
                  }
               } else {
                  pages(v, depth + 1, seen, out);
               }
            } catch (Throwable ignored) {
            }
         }
      }
   }

   /** A device's parameters: Bitwig's devices from their definition, plug-ins from what they report. */
   static List<Object> parameters(xlG d) {
      try {
         if (d instanceof cEc plugin) {
            // a plug-in's settings are in several of Bitwig's lists (the ones it shows, the ones it has
            // seen change...): all of them, once each
            Set<Object> all = Collections.newSetFromMap(new IdentityHashMap<>());
            List<Object> out = new ArrayList<>();
            var host = plugin.Mph();
            for (java.util.function.Supplier<List<?>> list : List.<java.util.function.Supplier<List<?>>>of(
                  host::vpw, host::Mph, host::MDw, host::OXY, host::VpW)) {
               try {
                  List<?> l = list.get();
                  if (l != null) {
                     for (Object o : l) {
                        if (o instanceof EBm && all.add(o)) {
                           out.add(o);
                        }
                     }
                  }
               } catch (Throwable ignored) {
               }
            }
            return out;
         }
         if (d instanceof Oug bitwig) {
            // a device's own settings, then those of its parts (Polymer's oscillator, filter and envelopes,
            // and the like), which sit in the modules chosen for each part
            List<Object> out = new ArrayList<>();
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            List<Object> parts = new ArrayList<>();
            for (Object o : new ArrayList<Object>(bitwig.puu().SQN())) {
               if (o instanceof bDH) {
                  if (seen.add(o)) {
                     out.add(o);
                  }
               } else if (o != null) {
                  parts.add(o);
               }
            }
            for (Object part : parts) {
               partSettings(part, d, 0, seen, out);
            }
            return out;
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: no parameters for " + deviceName(d), t);
      }
      return List.of();
   }

   static void mutateDevice(xlG d, Amount amount, Random rnd, int[] moved, int[] seen, boolean keepTone) {
      mutateDevice(d, amount, rnd, moved, seen, keepTone, 1.0, null);
   }

   /**
    * Moves a device's settings; {@code scale} shrinks how many and how far (1 is the amount's own), and each
    * setting's old value goes in {@code was} (when given) so the moves can be taken back.
    */
   static void mutateDevice(xlG d, Amount amount, Random rnd, int[] moved, int[] seen, boolean keepTone, double scale,
      java.util.Map<bDH, Object> was) {
      mutateDevice(d, amount, rnd, moved, seen, keepTone, scale, was, null);
   }

   /**
    * As above; settings in {@code macros} (the ones on the device's remote controls pages, which a preset's maker
    * chose as the ones that shape its sound) move far more often, and further.
    */
   static void mutateDevice(xlG d, Amount amount, Random rnd, int[] moved, int[] seen, boolean keepTone, double scale,
      java.util.Map<bDH, Object> was, Set<Object> macros) {
      List<Object> params = new ArrayList<>(parameters(d));
      if (macros != null) {   // a remote control can point at a setting deeper in the device: those count too
         for (Object m : macros) {
            if (m instanceof bDH && below(m, d) && !params.contains(m)) {
               params.add(m);
            }
         }
      }
      for (Object p : params) {
         if (!(p instanceof bDH param)) {
            continue;
         }
         String name = paramName(param);
         if (skip(name, keepTone)) {
            continue;
         }
         seen[0]++;
         boolean macro = macros != null && macros.contains(param);
         double chance = macro ? Math.min(0.9, 0.45 + amount.share) : amount.share * Math.min(1.5, 0.5 + scale / 2);
         String dev = deviceName(d);
         chance *= Learn.paramWeight(dev, name);   // what ratings and examples taught: knobs worth turning on this device
         if (rnd.nextDouble() >= Math.min(0.95, chance)) {
            continue;
         }
         try {
            if (was != null && !was.containsKey(param)) {
               Object v = value(param);
               if (v != null) {
                  was.put(param, v);
               }
            }
            double sc = macro ? Math.max(scale, 1) * 1.5 : scale;
            double learned = Learn.moveSize(dev, name);   // how far good moves of this knob went, as a share of its range
            if (!Double.isNaN(learned) && amount.spread > 0) {
               sc = 0.5 * sc + 0.5 * (learned / amount.spread);
            }
            if (move(param, name, amount, rnd, sc)) {
               moved[0]++;
            }
         } catch (Throwable t) {
            // a parameter that can't be set: leave it
         }
      }
   }

   /** Levels and gains: a mutation may turn these down, never up (so nothing gets louder than it was). */
   private static final Pattern LOUDER = Pattern.compile("(?i)(^pre$|^post$|\\b(pre|post)[ -]?(gain|level|amp)|gain|boost|"
      + "make-?up|trim|\\blevel\\b|volume|^out|output|loud|^amp$|amplitude)");
   /** Drive and the like: only a little up. Feedback and resonance: a little up, and not near the top. */
   private static final Pattern DRIVE = Pattern.compile("(?i)(drive|saturat|distort|overdrive|heat|crunch|fuzz|clip|warmth)");
   private static final Pattern RUNAWAY = Pattern.compile("(?i)(feedback|regen|resonan|^res$|^reso|^q$)");

   /** A new value kept safe for its kind: never louder, a little more drive, feedback that can't run away. */
   static double safe(String name, double v, double n, double lo, double hi) {
      String t = name == null ? "" : name.trim();
      double span = hi - lo;
      if (LOUDER.matcher(t).find() && !t.toLowerCase(Locale.ROOT).contains("reduction")) {
         return Math.min(n, v);
      }
      if (DRIVE.matcher(t).find()) {
         return Math.min(n, v + 0.08 * span);
      }
      if (RUNAWAY.matcher(t).find()) {
         return Math.min(Math.min(n, v + 0.12 * span), Math.max(v, lo + 0.85 * span));
      }
      return n;
   }

   /** Moves one setting; true if it changed. */
   static boolean move(bDH p, String name, Amount amount, Random rnd) {
      return move(p, name, amount, rnd, 1.0);
   }

   /** A setting's value as it is now (a number, or true/false for a switch), or null. */
   static Object value(bDH p) {
      try {
         if (p instanceof EBm plugin) {
            return plugin.hUR();
         }
         if (p instanceof Opy num) {
            return num.iCS();
         }
         if (p instanceof Qe onOff) {
            return onOff.Grk();
         }
      } catch (Throwable ignored) {
      }
      return null;
   }

   /** Puts a setting back to a value {@link #value} gave. */
   static void restore(bDH p, Object v) {
      try {
         if (p instanceof EBm plugin && v instanceof Double d) {
            plugin.Ucl(d);
         } else if (p instanceof Opy num && v instanceof Double d) {
            num.d_(d);
         } else if (p instanceof Qe onOff && v instanceof Boolean b && onOff.Grk() != b) {
            onOff.MRY(b);
         }
      } catch (Throwable ignored) {
      }
   }

   static boolean move(bDH p, String name, Amount amount, Random rnd, double scale) {
      if (p instanceof EBm plugin) {   // plug-in parameter, 0..1
         aL r = plugin.brP();
         double lo = r == null ? 0 : r.wGc(), hi = r == null ? 1 : r.qoU();
         double v = plugin.hUR();
         double n = safe(name, v, next(v, lo, hi, amount, rnd, scale), lo, hi);
         if (n != v) {
            plugin.Ucl(n);
            return true;
         }
         return false;
      }
      if (p instanceof Opy num) {      // Bitwig device parameter
         aL r = num.jHi();
         if (r == null) {
            return false;
         }
         double lo = r.wGc(), hi = r.qoU();
         if (!(hi > lo)) {
            return false;
         }
         double v = num.iCS();
         double n = safe(name, v, next(v, lo, hi, amount, rnd, scale), lo, hi);
         if (n != v) {
            num.d_(n);
            return true;
         }
         return false;
      }
      if (p instanceof Qe onOff) {     // on/off switch
         if (rnd.nextDouble() < scale * amount.flip / Math.max(amount.share, 0.01)) {
            onOff.MRY(!onOff.Grk());
            return true;
         }
      }
      return false;   // stepped choices (filter types, waveforms...): not yet
   }

   static double next(double v, double lo, double hi, Amount amount, Random rnd, double scale) {
      double span = hi - lo;
      double n;
      if (rnd.nextDouble() < amount.jump * scale) {
         n = lo + rnd.nextDouble() * span;
      } else {
         n = v + rnd.nextGaussian() * amount.spread * scale * span;
      }
      return Math.max(lo, Math.min(hi, n));
   }

   /** Settings a mutation leaves alone: levels and routing, tuning, MIDI CC slots, unnamed plug-in slots. */
   private static final Pattern NEVER = Pattern.compile(
      "(?i)(^$|^-+$|^#|^param(eter)?\\s*\\d+$|^p\\d+$|^\\d+$|bypass|^on$|^off$|enable|active|power|output|master|"
         + "main\\s*(vol|level|gain)|^vol(ume)?$|^level$|^gain$|out(put)?\\s*gain|program|preset|midi|^cc\\b|"
         + "\\bcc\\s*\\d|pitch\\s*bend|bend\\s*range|polyphon|voices|"
         + "unison\\s*voices|channel|solo|mute|oversampl|quality|latency|sidechain|input\\s*(select|source)|"
         + "learn|lock|link|sync|tempo|bpm|host|panic|reset|random|^ui\\b|zoom|page|tab|view|show)");

   /** Settings that set the notes' pitch: left alone when the mutation keeps the tone. */
   private static final Pattern TONE = Pattern.compile("(?i)(tun(e|ing)|transpose|octave|semi|coarse|fine|detune|key\\s*track|^pitch$|root|scale|^speed$|playback\\s*speed)");

   static boolean skip(String name, boolean keepTone) {
      String n = name == null ? "" : name.trim();
      return NEVER.matcher(n).find() || (keepTone && TONE.matcher(n).find());
   }

   /**
    * A new device's settings: its recipe first (a glitch kit's starting point), its mix part way where it has one,
    * then a nudge of the rest. A plug-in may not have reported its settings yet: it's done again once it has.
    */
   static void settle(xlG d, Pool.Fx fx, Amount amount, Random rnd, Options o, List<xlG> later) {
      List<Pool.Recipe> recipe = fx == null ? List.of() : fx.recipe;
      List<Object> params = parameters(d);
      if (fx != null && fx.plugin() && params.size() < 2) {
         later.add(d);
         RECIPES.put(d, fx);
         return;
      }
      List<String> names = new ArrayList<>();
      for (Object p : params) {
         if (!(p instanceof bDH param)) {
            continue;
         }
         String name = paramName(param);
         String low = name.toLowerCase(Locale.ROOT);
         names.add(name);
         try {
            Pool.Recipe r = null;
            for (Pool.Recipe x : recipe) {
               if (x.name().matcher(name).find()) {
                  r = x;
                  break;
               }
            }
            if (r != null) {
               set(param, r.from() + rnd.nextDouble() * (r.to() - r.from()));
            } else if (low.equals("mix") || low.contains("dry/wet") || low.equals("wet") || low.contains("dry wet")) {
               set(param, amount.mixLo + rnd.nextDouble() * (amount.mixHi - amount.mixLo));
            } else if (!skip(name, o.keepTone) && rnd.nextDouble() < amount.share) {
               move(param, name, amount, rnd);
            }
         } catch (Throwable ignored) {
         }
      }
      if (fx != null && !fx.recipe.isEmpty()) {
         Mutation.log("Track mutation: " + fx.name + " settings: " + String.join(", ", names), null);
      }
   }

   private static final java.util.Map<xlG, Pool.Fx> RECIPES = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

   /** The plug-ins a mutation added, once they have loaded: their settings, as one more undo step. */
   static void settleLoaded(List<xlG> devices, g2L project, Amount amount, long seed, Options o) {
      NocUndo edit = new NocUndo();
      boolean began = false;
      try {
         began = edit.cfM(project, "Mutate Track (new plug-ins)");
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not start an undo step", t);
      }
      try {
         Random rnd = new Random(seed ^ 0x5DEECE66DL);
         for (xlG d : devices) {
            Pool.Fx fx = RECIPES.remove(d);
            List<xlG> again = new ArrayList<>();
            settle(d, fx == null ? null : fx.withRecipe(fx.recipe), amount, rnd, o, again);
            if (!again.isEmpty()) {
               Mutation.log("Track mutation: " + deviceName(d) + " reported no settings to Bitwig; left as it loads", null);
            }
         }
      } finally {
         if (began) {
            try {
               edit.MRY();
            } catch (Throwable t) {
               Mutation.log("Track mutation: could not finish the undo step", t);
            }
         }
      }
   }

   // ------------------------------------------------------------------ adding, replacing

   /** What the menu's checkboxes say, read once per mutation. */
   static final class Options {
      final boolean change = MutationMenu.CHANGE_SETTINGS.on();
      final boolean keepTone = MutationMenu.KEEP_TONE.on();
      final boolean addEffects = MutationMenu.ADD_EFFECTS.on();
      final boolean replace = MutationMenu.REPLACE_EFFECTS.on();
      final boolean noteEffects = MutationMenu.NOTE_EFFECTS.on();
      final boolean glitch = MutationMenu.GLITCH.on();
      final Pool.From from = new Pool.From(MutationMenu.USE_BITWIG.on(), MutationMenu.USE_PLUGINS.on(),
         MutationMenu.USE_PRESETS.on(), keepTone);
      final g2L project;

      Options(g2L project) {
         this.project = project;
      }
   }

   /** Makes the device and puts it in the chain at {@code at}; null if it couldn't be made. */
   static xlG insert(ISf chain, Pool.Fx fx, g2L project, int at, List<String> added) {
      xlG d = make(fx, project);
      if (d == null) {
         return null;
      }
      try {
         chain.cfM(d, Math.max(0, Math.min(at, chain.HL().size())));
         added.add(fx.toString());
         return d;
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not add " + fx, t);
         return null;
      }
   }

   /** The chain's devices, top level only. */
   static List<xlG> top(ISf chain) {
      List<xlG> out = new ArrayList<>();
      try {
         for (Object o : new ArrayList<Object>(chain.HL())) {
            if (o instanceof xlG d) {
               out.add(d);
            }
         }
      } catch (Throwable ignored) {
      }
      return out;
   }

   static HhZ kind(xlG d) {
      try {
         return d.Coi();
      } catch (Throwable t) {
         return null;
      }
   }

   /** The chain's first instrument (note in, audio out), or null on an audio track. */
   static xlG instrument(ISf chain) {
      for (xlG d : top(chain)) {
         if (kind(d) == HhZ.Hnt) {
            return d;
         }
      }
      return null;
   }

   /** Devices that hold other devices, route signals or only measure: never replaced. */
   static final Pattern KEEP = Pattern.compile("(?i)(chain|layer|selector|split|grid|multiband|xy |receiver|"
      + "\\bmod$|tool|tuner|scope|spectrum|meter|analy|test tone|dc offset|hw |limiter|utility|gain)");

   /** Replaces some of the chain's effects (Bitwig's and scanned plug-ins, top level) with others of their kind. */
   static void replaceEffects(ISf chain, Amount amount, Random rnd, Options o, Set<String> categories,
      List<String> added, List<xlG> later) {
      int max = amount == Amount.LIGHT ? 1 : amount.effects + 1;
      int done = 0;
      for (xlG d : top(chain)) {
         if (done >= max) {
            break;
         }
         String name = deviceName(d);
         boolean effect = kind(d) == HhZ.cfM && !KEEP.matcher(name).find()
            && (d instanceof AxS || (d instanceof cEc && Pool.isPluginEffect(name)));
         if (!effect || rnd.nextDouble() >= amount.replace) {
            continue;
         }
         String category = Pool.category(name);
         Pool.Fx fx = Pool.like(rnd, o.from, category, name);
         if (fx == null && amount.ordinal() >= Amount.STRONG.ordinal()) {
            fx = Pool.pick(rnd, o.from, categories, false);
         }
         if (fx == null) {
            continue;
         }
         try {
            int at = chain.HL().indexOf(d);
            if (at < 0) {
               continue;
            }
            g2L project = o.project;
            xlG made = make(fx, project);
            if (made == null) {
               continue;
            }
            chain.cfM(d);           // take the old effect out
            chain.cfM(made, at);    // and put the new one in its place
            added.add(fx + " in place of " + name);
            categories.add(fx.category);
            settle(made, fx, amount, rnd, o, later);
            done++;
         } catch (Throwable t) {
            Mutation.log("Track mutation: could not replace " + name, t);
         }
      }
   }

   /** Adds note effects before the instrument (instrument tracks only): Bitwig's, as the installed Bitwig has them. */
   static void addNoteEffects(ISf chain, Amount amount, Random rnd, Options o, List<String> added) {
      xlG instrument = instrument(chain);
      if (instrument == null) {
         Mutation.log("Track mutation: no instrument on the track, so no note effects", null);
         return;
      }
      int n = amount == Amount.WILD ? 1 + rnd.nextInt(2) : 1;
      Set<String> used = new HashSet<>();
      for (int i = 0; i < n; i++) {
         Catalog.Dev dev = Catalog.pick(rnd, amount.noteTier, o.keepTone);
         if (dev == null || !used.add(dev.name()) || added.contains(dev.toString())) {
            continue;
         }
         try {
            AxS d = notePreset(dev, rnd);
            if (d == null) {
               d = AxS.lYc(dev.uuid());
            }
            int at = chain.HL().indexOf(instrument);
            chain.cfM(d, Math.max(0, at));
            added.add(dev.toString());
            settle(d, null, amount, rnd, o, new ArrayList<>());
         } catch (Throwable t) {
            Mutation.log("Track mutation: could not add " + dev, t);
         }
      }
   }

   /** Sometimes one of the note effect's presets (an arpeggio pattern, a strum...) rather than its default. */
   static AxS notePreset(Catalog.Dev dev, Random rnd) {
      List<Library.Preset> ps = Library.presetsOf(dev.name());
      if (ps.isEmpty() || rnd.nextDouble() < 0.4) {
         return null;
      }
      Library.Preset p = ps.get(rnd.nextInt(ps.size()));
      try {
         lUL content = lUL.cfM(p.file()).ODA();
         if (content instanceof uMW device) {
            AxS made = AxS.cfM(device, p.file());
            if (made != null && kind(made) == HhZ.MRY) {
               return made;
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not read " + p.file(), t);
      }
      return null;
   }

   /**
    * Adds a glitch or stutter effect at the end of the chain: a glitch plug-in, a mutation preset or a kit made from
    * Bitwig's devices; on an instrument track sometimes Note Repeats before the instrument instead.
    */
   static void addGlitch(ISf chain, Amount amount, Random rnd, Options o, Set<String> categories,
      List<String> added, List<xlG> later) {
      xlG instrument = instrument(chain);
      if (instrument != null && o.from.bitwig() && rnd.nextDouble() < 0.3) {
         for (Catalog.Dev dev : Catalog.noteEffects()) {
            if (dev.name().toLowerCase(Locale.ROOT).matches("note repeats|ricochet") && !added.contains(dev.toString())) {
               try {
                  AxS d = AxS.lYc(dev.uuid());
                  chain.cfM(d, Math.max(0, chain.HL().indexOf(instrument)));
                  added.add(dev.toString());
                  settle(d, null, amount, rnd, o, new ArrayList<>());
                  return;
               } catch (Throwable t) {
                  Mutation.log("Track mutation: could not add " + dev, t);
               }
            }
         }
      }
      Pool.Fx fx = Pool.pick(rnd, o.from, categories, true);
      if (fx == null) {
         Mutation.log("Track mutation: no glitch effect to add (Bitwig's devices, plug-ins and presets all off?)", null);
         return;
      }
      g2L project = o.project;
      xlG d = insert(chain, fx, project, chain.HL().size(), added);
      if (d != null) {
         categories.add(fx.category);
         settle(d, fx, amount, rnd, o, later);
      }
   }

   /** Sets a setting to a share of its range. */
   static void set(bDH p, double share) {
      if (p instanceof EBm plugin) {
         aL r = plugin.brP();
         double lo = r == null ? 0 : r.wGc(), hi = r == null ? 1 : r.qoU();
         plugin.Ucl(lo + share * (hi - lo));
      } else if (p instanceof Opy num && num.jHi() != null) {
         aL r = num.jHi();
         num.d_(r.wGc() + share * (r.qoU() - r.wGc()));
      }
   }

   // ------------------------------------------------------------------ new devices

   static xlG make(Pool.Fx fx, g2L project) {
      try {
         if (fx.source == Pool.Source.BITWIG) {
            return AxS.lYc(fx.uuid);   // Bitwig's device, with its default preset as the browser loads it
         }
         if (fx.source == Pool.Source.PRESET) {
            lUL content = lUL.cfM(fx.preset).ODA();   // the preset file, read as Bitwig reads it
            if (content instanceof uMW device) {
               AxS made = AxS.cfM(device, fx.preset);   // a preset of one of Bitwig's devices (an FX Grid patch...)
               if (made != null && kind(made) != HhZ.cfM) {
                  Mutation.log("Track mutation: " + fx + " isn't an audio effect; not added", null);
                  return null;
               }
               return made;
            }
            Mutation.log("Track mutation: " + fx.preset + " isn't a preset of one of Bitwig's devices ("
               + (content == null ? "empty" : content.getClass().getName()) + "); plug-in presets aren't used yet", null);
            return null;
         }
         com.bitwig.flt.library.metadata.master.iyP file = (com.bitwig.flt.library.metadata.master.iyP) fx.file;
         IbI where = new IbI(file.ii_(), file, null);
         File folder = null;
         try {
            folder = project.iHb().cfM();   // the project's folder (plug-in states go beside it)
         } catch (Throwable ignored) {
         }
         if (folder == null) {
            folder = iJW.fFs();
         }
         return zlI.cfM(fx.item, where, folder, false, false);
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not make " + fx, t);
         return null;
      }
   }

   // ------------------------------------------------------------------ tracks

   static g2L project(Object track) {
      try {
         Object d = ((WSA) track).apV();
         return d instanceof g2L g ? g : null;
      } catch (Throwable t) {
         return null;
      }
   }

   /** The group (or the project's top level) holding the track, as Bitwig sees it, and its place there. */
   static Object[] place(Object track) {
      try {
         if (track instanceof TL t) {
            ruS parent = t.zjb();   // the nearest group above the track; the project's top level at the top
            if (parent != null) {
               int i = indexIn(parent, track);
               if (i >= 0) {
                  return new Object[] { parent, i };
               }
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: looking for the track's group", t);
      }
      return null;
   }

   static int indexIn(ruS list, Object track) {
      try {
         int i = list.FzB((WSA) track);
         if (i >= 0) {
            return i;
         }
      } catch (Throwable ignored) {
      }
      try {
         for (int k = 0; k < list.ugU(); k++) {
            if (list.dvk(k) == track || list.FzB(k) == track) {
               return k;
            }
         }
      } catch (Throwable ignored) {
      }
      return -1;
   }

   /** For the log, when the track can't be placed: where Bitwig says it is and what the project holds. */
   static String describe(Object track) {
      StringBuilder b = new StringBuilder();
      try {
         ruS parent = track instanceof TL t ? t.zjb() : null;
         b.append("group ").append(parent == null ? "none" : parent.getClass().getName() + " with " + parent.ugU());
         g2L project = project(track);
         ruS root = project == null ? null : project.spd();
         b.append(", top level ").append(root == null ? "none" : root.ugU() + " tracks");
         b.append(", same root ").append(root != null && root == parent);
      } catch (Throwable t) {
         b.append(t);
      }
      return b.toString();
   }

   /** The list holding the track and its place in it: the project's top level or a group, at any depth. */
   static Object[] find(ruS list, Object track, int depth) {
      if (list == null || depth > 16) {
         return null;
      }
      try {
         int i = indexIn(list, track);
         if (i >= 0) {
            return new Object[] { list, i };
         }
         for (int k = 0; k < list.ugU(); k++) {
            Object t = list.FzB(k);
            if (t instanceof ruS group) {
               Object[] r = find(group, track, depth + 1);
               if (r != null) {
                  return r;
               }
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: looking for the track", t);
      }
      return null;
   }

   static Set<Object> snapshot(ruS list) {
      Set<Object> s = Collections.newSetFromMap(new IdentityHashMap<>());
      try {
         for (int i = 0; i < list.ugU(); i++) {
            s.add(list.FzB(i));
         }
      } catch (Throwable ignored) {
      }
      return s;
   }

   static xJo channel(Object track) {
      try {
         if (track instanceof xJo x) {
            return x;
         }
         if (track instanceof zwV z) {
            return z.JJY();
         }
      } catch (Throwable ignored) {
      }
      return null;
   }

   /** If Bitwig has named the copy after its instrument again since, names it back (one more undo step). */
   static void keepName(Object copy, g2L project, String mutant) {
      try {
         xJo c = channel(copy);
         if (c == null || mutant.equals(name(copy))) {
            return;
         }
         NocUndo edit = new NocUndo();
         boolean began = edit.cfM(project, "Mutate Track (name)");
         try {
            c.d_(mutant);
         } finally {
            if (began) {
               edit.MRY();
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not keep the copy's name", t);
      }
   }

   /** "Name Mutation 1", "Name Mutation 2"... the first number not already in the list. Returns the name. */
   static String rename(Object copy, ruS list, String name) {
      try {
         Set<String> names = new HashSet<>();
         for (int i = 0; i < list.ugU(); i++) {
            names.add(name(list.FzB(i)));
         }
         String base = name.replaceAll("\\s+Mutation\\s+\\d+$", "");
         int n = 1;
         while (names.contains(base + " Mutation " + n)) {
            n++;
         }
         xJo c = channel(copy);
         if (c != null) {
            c.d_(base + " Mutation " + n);
            return base + " Mutation " + n;
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not name the copy", t);
      }
      return null;
   }

   static String name(Object track) {
      try {
         String n = ((iYN) track).cb_();
         return n == null || n.isBlank() ? "Track" : n;
      } catch (Throwable t) {
         return "Track";
      }
   }

   static String deviceName(xlG d) {
      try {
         String n = d.Ai();
         return n == null ? "" : n;
      } catch (Throwable t) {
         return "";
      }
   }

   static String paramName(bDH p) {
      try {
         String n = p.BDm();
         return n == null ? "" : n;
      } catch (Throwable t) {
         return "";
      }
   }
}
