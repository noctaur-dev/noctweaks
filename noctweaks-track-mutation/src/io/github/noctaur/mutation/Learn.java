package io.github.noctaur.mutation;

import bitwig.obf.bDH;   // a parameter (any kind)
import bitwig.obf.xJo;   // a channel

import com.bitwig.flt.document.core.iface.WSA;           // a track
import com.bitwig.flt.document.core.master.device.ISf;   // a device chain
import com.bitwig.flt.document.core.master.device.xlG;   // a device
import com.bitwig.flt.document.core.master.g2L;          // a project

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Learning what makes a good mutation, from you:
 * <ul>
 * <li>every mutation is written down as a recipe (each knob moved and how far, each device added, how the sound
 * changed);</li>
 * <li>you rate it (Good / Not This One); deleting a mutation within a few minutes counts as a mild "not this";</li>
 * <li>what you change on a mutation afterwards is noted (a knob turned back counts against that move, a knob you
 * turned yourself counts for that knob);</li>
 * <li>you can teach by example: copy a track, edit the copy by hand, and mark it as a good Light, Medium, Strong or
 * Wild version; what you changed counts double.</li>
 * </ul>
 * From that it learns which knobs are worth turning on each device and how far, which effects you keep at each
 * amount, and how far the sound may move at each amount. One time in five a mutation ignores what it learned, so it
 * can still find new things. Everything is kept in one file on this computer.
 */
final class Learn {
   private Learn() {
   }

   // ------------------------------------------------------------------ the file

   static File file() {
      return new File(Listen.folder().getParentFile(), "learning.tsv");
   }

   private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
      Thread t = new Thread(r, "NocTweaks track mutation learning");
      t.setDaemon(true);
      return t;
   });

   private static String enc(Object o) {
      return URLEncoder.encode(String.valueOf(o), StandardCharsets.UTF_8);
   }

   private static String dec(String s) {
      return URLDecoder.decode(s, StandardCharsets.UTF_8);
   }

   private static String line(Object... fields) {
      StringBuilder b = new StringBuilder();
      for (int i = 0; i < fields.length; i++) {
         if (i > 0) {
            b.append('\t');
         }
         Object f = fields[i];
         b.append(f instanceof Double d ? String.format(Locale.ROOT, "%.4f", d) : enc(f));
      }
      return b.toString();
   }

   /** Writes lines to the file (in the background) and learns from them now. */
   private static void record(List<String> lines) {
      if (lines.isEmpty()) {
         return;
      }
      for (String l : lines) {
         apply(l);
      }
      List<String> copy = new ArrayList<>(lines);
      IO.execute(() -> {
         try {
            File f = file();
            f.getParentFile().mkdirs();
            try (Writer w = new OutputStreamWriter(new FileOutputStream(f, true), StandardCharsets.UTF_8)) {
               for (String l : copy) {
                  w.write(l);
                  w.write('\n');
               }
            }
         } catch (Throwable t) {
            Mutation.log("Track mutation: couldn't write what it learned", t);
         }
      });
   }

   private static volatile boolean loaded;

   /** Reads what was learned before (once, in the background). */
   static void load() {
      if (loaded) {
         return;
      }
      synchronized (Learn.class) {
         if (loaded) {
            return;
         }
         loaded = true;
      }
      IO.execute(() -> {
         int n = 0;
         File f = file();
         if (f.isFile()) {
            try (BufferedReader r = new BufferedReader(new FileReader(f, StandardCharsets.UTF_8))) {
               String l;
               while ((l = r.readLine()) != null) {
                  if (!l.isBlank()) {
                     apply(l);
                     n++;
                  }
               }
            } catch (Throwable t) {
               Mutation.log("Track mutation: couldn't read what it learned", t);
            }
         }
         Mutation.log("Track mutation: learning: " + n + " notes read; " + ratings() + " rated mutations and examples; "
            + PARAMS.size() + " knobs and " + EFFECTS.size() + " effects scored", null);
      });
   }

   // ------------------------------------------------------------------ what it learned

   /** Good and bad votes for one knob or effect, and how far good moves of a knob went. */
   static final class Stat {
      double good, bad, sizeSum, sizeN;

      synchronized void vote(double w) {
         if (w > 0) {
            good += w;
         } else {
            bad -= w;
         }
      }

      /** Takes back a vote (a rating changed). */
      synchronized void unvote(double w) {
         if (w > 0) {
            good = Math.max(0, good - w);
         } else {
            bad = Math.max(0, bad + w);
         }
      }

      synchronized void size(double s) {
         sizeSum += s;
         sizeN++;
      }

      /** 1 when nothing is known; up to 2 for what you keep, down to 0.25 for what you don't. */
      synchronized double weight() {
         double n = good + bad;
         if (n <= 0) {
            return 1;
         }
         double mean = (good + 1) / (n + 2);
         double conf = Math.min(1, n / 4);
         return Math.max(0.25, Math.min(2, 1 + (2 * mean - 1) * conf));
      }
   }

   private static final Map<String, Stat> PARAMS = new ConcurrentHashMap<>();
   private static final Map<String, Stat> EFFECTS = new ConcurrentHashMap<>();
   /** Per amount: how the sound moved in mutations and examples you liked (brightness octaves, noise, cents). */
   private static final Map<String, List<double[]>> SOUNDS = new ConcurrentHashMap<>();
   /** What each recipe did (its lines), to apply a rating that comes later. */
   private static final Map<String, List<String[]>> RECIPES = new ConcurrentHashMap<>();
   private static final Map<String, String> AMOUNTS = new ConcurrentHashMap<>();
   private static final Map<String, Double> RATED = new ConcurrentHashMap<>();

   private static String key(String a, String b) {
      return (a == null ? "" : a.trim().toLowerCase(Locale.ROOT)) + "|" + (b == null ? "" : b.trim().toLowerCase(Locale.ROOT));
   }

   /** This mutation ignores what was learned (one in five), to keep finding new things. */
   private static volatile boolean exploring;

   static void explore(Random rnd) {
      exploring = rnd.nextDouble() < 0.2;
   }

   static boolean exploring() {
      return exploring;
   }

   /** How much more (or less) likely this knob on this device is to be turned. */
   static double paramWeight(String device, String param) {
      if (exploring) {
         return 1;
      }
      Stat s = PARAMS.get(key(device, param));
      if (s == null) {
         s = PARAMS.get(key("*", param));   // the same knob name on any device, at half strength
         return s == null ? 1 : 1 + (s.weight() - 1) * 0.5;
      }
      return s.weight();
   }

   /** How far good moves of this knob went (a share of its range), or NaN when not known yet. */
   static double moveSize(String device, String param) {
      if (exploring) {
         return Double.NaN;
      }
      Stat s = PARAMS.get(key(device, param));
      if (s == null) {
         return Double.NaN;
      }
      synchronized (s) {
         return s.sizeN >= 2 ? s.sizeSum / s.sizeN : Double.NaN;
      }
   }

   /** How much more (or less) likely this effect is at this amount. */
   static double effectWeight(Mutate.Amount amount, String name) {
      if (exploring || name == null) {
         return 1;
      }
      Stat s = EFFECTS.get(key(amount.name(), name));
      if (s != null) {
         return s.weight();
      }
      s = EFFECTS.get(key("*", name));
      return s == null ? 1 : 1 + (s.weight() - 1) * 0.5;
   }

   /**
    * How far the sound moved in what you liked at this amount, or null with fewer than five: { brightness octaves,
    * noise, cents } (each the 90th percentile of the absolute values).
    */
   static double[] liked(Mutate.Amount amount) {
      List<double[]> l = SOUNDS.get(amount.name());
      if (l == null || l.size() < 5) {
         return null;
      }
      double[] out = new double[3];
      synchronized (l) {
         for (int k = 0; k < 3; k++) {
            List<Double> v = new ArrayList<>();
            for (double[] x : l) {
               v.add(Math.abs(x[k]));
            }
            Collections.sort(v);
            out[k] = v.get(Math.min(v.size() - 1, (int) Math.floor(v.size() * 0.9)));
         }
      }
      return out;
   }

   private static int ratings() {
      return RATED.size();
   }

   /** Learns from one line of the file (or one just made). */
   private static void apply(String l) {
      try {
         String[] f = l.split("\t", -1);
         for (int i = 0; i < f.length; i++) {
            f[i] = dec(f[i]);
         }
         String id = f.length > 1 ? f[1] : "";
         switch (f[0]) {
            case "R" -> AMOUNTS.put(id, f[2]);
            case "P", "E", "S" -> RECIPES.computeIfAbsent(id, k -> Collections.synchronizedList(new ArrayList<>())).add(f);
            case "G" -> {   // a rating; a later one for the same mutation replaces it
               double w = Double.parseDouble(f[2]);
               Double prev = RATED.get(id);
               double total = (prev == null ? 0 : prev) + w;
               RATED.put(id, total);
               if (prev != null && prev != 0) {
                  learnFrom(id, prev, true);
               }
               if (total != 0) {
                  learnFrom(id, total, false);
               }
            }
            case "T" -> {   // an example you made: everything in it counts double, as good
               AMOUNTS.put(id, f[2]);
               RATED.put(id, 2.0);
               learnFrom(id, 2, false);
            }
            case "U" -> watched(id, f);
            default -> {
            }
         }
      } catch (Throwable t) {
         // a line it can't read: skipped
      }
   }

   private static void learnFrom(String id, double w, boolean undo) {
      List<String[]> lines = RECIPES.get(id);
      if (lines == null) {
         return;
      }
      String amount = AMOUNTS.getOrDefault(id, "MEDIUM");
      double[] ref = null, fin = null;
      synchronized (lines) {
         for (String[] f : lines) {
            switch (f[0]) {
               case "P" -> {   // P id device param from to macro
                  Stat s = PARAMS.computeIfAbsent(key(f[2], f[3]), k -> new Stat());
                  Stat any = PARAMS.computeIfAbsent(key("*", f[3]), k -> new Stat());
                  if (undo) {
                     s.unvote(w);
                     any.unvote(w * 0.5);
                     continue;
                  }
                  s.vote(w);
                  any.vote(w * 0.5);
                  if (w > 0) {
                     s.size(Math.abs(Double.parseDouble(f[5]) - Double.parseDouble(f[4])));
                  }
               }
               case "E" -> {   // E id kind name category kept
                  if ("1".equals(f[5]) && !"removed".equals(f[2])) {
                     Stat s = EFFECTS.computeIfAbsent(key(amount, f[3]), k -> new Stat());
                     Stat any = EFFECTS.computeIfAbsent(key("*", f[3]), k -> new Stat());
                     if (undo) {
                        s.unvote(w);
                        any.unvote(w * 0.5);
                     } else {
                        s.vote(w);
                        any.vote(w * 0.5);
                     }
                  }
               }
               case "S" -> {   // S id tag punch bright flat decay pitch
                  double[] v = { Double.parseDouble(f[3]), Double.parseDouble(f[4]), Double.parseDouble(f[5]),
                     Double.parseDouble(f[6]), Double.parseDouble(f[7]) };
                  if ("ref".equals(f[2])) {
                     ref = v;
                  } else if ("final".equals(f[2])) {
                     fin = v;
                  }
               }
               default -> {
               }
            }
         }
      }
      if (!undo && w > 0 && ref != null && fin != null && ref[1] > 0 && fin[1] > 0) {
         double bright = Math.log(fin[1] / ref[1]) / Math.log(2);
         double noise = fin[2] - ref[2];
         double cents = ref[4] > 0 && fin[4] > 0 ? 1200 * Math.log(fin[4] / ref[4]) / Math.log(2) : 0;
         List<double[]> l = SOUNDS.computeIfAbsent(amount, k -> Collections.synchronizedList(new ArrayList<>()));
         l.add(new double[] { bright, noise, cents });
      }
   }

   /** U id device param original mutated yours: a knob you changed on a mutation afterwards. */
   private static void watched(String id, String[] f) {
      double orig = Double.parseDouble(f[4]), mut = Double.parseDouble(f[5]), yours = Double.parseDouble(f[6]);
      Stat s = PARAMS.computeIfAbsent(key(f[2], f[3]), k -> new Stat());
      boolean moved = Math.abs(mut - orig) > 0.005;
      if (moved && Math.abs(yours - orig) < Math.abs(mut - orig) * 0.5) {
         s.vote(-1);   // you took the mutation's move back: a move it shouldn't have made
      } else {
         s.vote(moved ? 0.5 : 1);   // you turned it (further): a knob worth turning
         s.size(Math.abs(yours - orig));
      }
   }

   // ------------------------------------------------------------------ recipes

   /** What one mutation did, written down as it goes. */
   static final class Recipe {
      final String id;
      final Mutate.Amount amount;
      final String track;
      final List<String> lines = new ArrayList<>();
      /** The mutation's own moves: device|param to { from, to }. */
      final Map<String, double[]> moves = new HashMap<>();
      Snap after;
      Object copy;
      g2L project;

      Recipe(String track, Mutate.Amount amount, long seed) {
         this.id = Long.toHexString(System.currentTimeMillis()) + "-" + Long.toHexString(seed & 0xffffffL);
         this.amount = amount;
         this.track = track;
         lines.add(line("R", id, amount.name(), System.currentTimeMillis(), track, exploring ? "explore" : "learned"));
      }

      void param(bDH p, double from, double to, boolean macro) {
         String dev = Mutate.deviceName(Mutate.owner(p));
         String name = Mutate.paramName(p);
         if (Double.isNaN(from) || Double.isNaN(to)) {
            return;
         }
         moves.put(key(dev, name), new double[] { from, to });
         lines.add(line("P", id, dev, name, from, to, macro ? "1" : "0"));
      }

      void effect(String kind, String name, String category, boolean kept) {
         lines.add(line("E", id, kind, name, category == null ? "" : category, kept ? "1" : "0"));
      }

      void sound(String tag, Hear.Sound s) {
         if (s != null && !s.silent()) {
            lines.add(line("S", id, tag, s.punchDb(), s.brightHz(), s.flatness(), s.decayMs(), s.pitchHz()));
         }
      }
   }

   private static final Map<Object, Recipe> BY_TRACK = Collections.synchronizedMap(new java.util.WeakHashMap<>());
   private static volatile Recipe last;

   static Recipe begin(String track, Mutate.Amount amount, long seed) {
      load();
      return new Recipe(track, amount, seed);
   }

   /** The mutation is done: its recipe is written, the copy remembered for ratings and for watching your changes. */
   static void finish(Recipe r, Object copy, g2L project) {
      try {
         r.copy = copy;
         r.project = project;
         r.after = snap(copy);
         BY_TRACK.put(copy, r);
         last = r;
         record(r.lines);
         // deleting it within a few minutes counts as a mild "not this"; after ten, what you changed on it is noted
         Mutate.later(3 * 60_000, () -> checkLater(r, false));
         Mutate.later(10 * 60_000, () -> checkLater(r, true));
      } catch (Throwable t) {
         Mutation.log("Track mutation: learning: couldn't note the mutation", t);
      }
   }

   private static void checkLater(Recipe r, boolean watch) {
      try {
         if (RATED.containsKey(r.id) || r.copy == null) {
            return;
         }
         boolean gone = r.project == null || Mutate.find(r.project.spd(), r.copy, 0) == null;
         if (gone) {
            record(List.of(line("G", r.id, -0.5)));
            Mutation.log("Track mutation: learning: " + r.track + " mutation deleted soon after; counted as a mild \"not this\"", null);
            r.copy = null;
         } else if (watch) {
            List<String> u = tweaks(r);
            record(u);
            if (!u.isEmpty()) {
               Mutation.log("Track mutation: learning: noted " + u.size() + " knob(s) you changed on the " + r.track + " mutation", null);
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: learning: checking a mutation later", t);
      }
   }

   /** What you changed on a mutation after it was made, as U lines. */
   private static List<String> tweaks(Recipe r) {
      List<String> out = new ArrayList<>();
      if (r.after == null || r.copy == null) {
         return out;
      }
      Snap now = snap(r.copy);
      for (Map.Entry<bDH, Double> e : r.after.values.entrySet()) {
         Double v = now.values.get(e.getKey());
         if (v == null || Math.abs(v - e.getValue()) < 0.005) {
            continue;
         }
         String[] n = r.after.names.get(e.getKey());
         double[] mv = r.moves.get(key(n[0], n[1]));
         double orig = mv == null ? e.getValue() : mv[0];
         out.add(line("U", r.id, n[0], n[1], orig, e.getValue(), v));
      }
      r.after = now;   // noted once
      return out;
   }

   // ------------------------------------------------------------------ rating

   /** Rates the mutation on the selected track (or the last one): +1 good, -1 not this. */
   static void rate(List<WSA> tracks, double w) {
      Recipe r = null;
      if (tracks != null) {
         for (WSA t : tracks) {
            r = BY_TRACK.get(t);
            if (r != null) {
               break;
            }
         }
      }
      if (r == null) {
         r = last;
      }
      if (r == null) {
         Mutate.lastSummary = "Nothing to rate yet: mutate a track first";
         return;
      }
      Double before = RATED.get(r.id);
      List<String> lines = new ArrayList<>(tweaks(r));
      if (before != null) {
         if (Math.signum(before) == Math.signum(w)) {
            Mutate.lastSummary = "Already rated " + (w > 0 ? "good" : "not this");
            return;
         }
         lines.add(line("G", r.id, -before));   // changing your mind: the old rating is taken back first
      }
      lines.add(line("G", r.id, w));
      record(lines);
      lastRating = w > 0 ? 1 : 2;
      Mutate.lastSummary = (w > 0 ? "Noted as good: " : "Noted as not this: ") + r.track + " (" + r.amount.label + "); "
         + ratings() + " rated so far";
      Mutation.log("Track mutation: learning: " + r.track + " " + r.amount.label + " mutation rated " + (w > 0 ? "good" : "not this"), null);
   }

   /** For the Inspector's Rate row: 0 not rated, 1 good, 2 not this (the last mutation). */
   static volatile int lastRating;

   static void resetRating() {
      lastRating = 0;
   }

   // ------------------------------------------------------------------ teaching by example

   private static final class Teaching {
      final String name;
      final Snap before;
      Hear.Sound reference;

      Teaching(String name, Snap before) {
         this.name = name;
         this.before = before;
      }
   }

   private static final Map<Object, Teaching> TEACHING = Collections.synchronizedMap(new java.util.WeakHashMap<>());

   /** Copies the track to be edited by hand ("Name (Teach)"), noting how it is and how it sounds first. */
   static void teachCopy(List<WSA> tracks) {
      if (tracks == null || tracks.isEmpty()) {
         return;
      }
      load();
      WSA track = tracks.get(0);
      String name = Mutate.name(track);
      Mutate.duplicate(track, "to teach by example", (copy, project, list) -> Mutate.later(1500, () -> {
         try {
            xJo c = Mutate.channel(copy);
            if (c != null) {
               NocUndo edit = new NocUndo();
               boolean began = edit.cfM(project, "Teach by Example (name)");
               try {
                  c.d_(name.replaceAll("\\s+\\(Teach\\)$", "") + " (Teach)");
               } finally {
                  if (began) {
                     edit.MRY();
                  }
               }
            }
            Teaching t = new Teaching(name, snap(copy));
            TEACHING.put(copy, t);
            Mutate.lastSummary = "Edit \"" + name + " (Teach)\" by hand, then right-click it > Mutate Track > Teach by Example > "
               + "This Edited Copy Is a Good…";
            Listen.Session s = Listen.Session.open(copy, "Teach by Example (listening)");
            if (s != null) {
               s.hear("Listening to " + name, sound -> {
                  s.close("Teach by Example (listening done)");
                  t.reference = sound;
               });
            }
         } catch (Throwable e) {
            Mutation.log("Track mutation: teaching: couldn't set up the copy", e);
         }
      }));
   }

   /** The edited copy is a good example of this amount: what changed on it is learned from, counting double. */
   static void teach(List<WSA> tracks, Mutate.Amount amount) {
      Object track = tracks == null || tracks.isEmpty() ? null : tracks.get(0);
      Teaching t = track == null ? null : TEACHING.get(track);
      if (t == null) {
         Mutate.lastSummary = "First: Teach by Example > Copy This Track to Edit by Hand, then edit that copy";
         return;
      }
      String id = "t" + Long.toHexString(System.currentTimeMillis());
      List<String> lines = new ArrayList<>();
      Snap now = snap(track);
      int knobs = 0;
      for (Map.Entry<bDH, Double> e : t.before.values.entrySet()) {
         Double v = now.values.get(e.getKey());
         if (v != null && Math.abs(v - e.getValue()) >= 0.005) {
            String[] n = t.before.names.get(e.getKey());
            lines.add(line("P", id, n[0], n[1], e.getValue(), v, "0"));
            knobs++;
         }
      }
      List<String> added = new ArrayList<>();
      for (Map.Entry<xlG, String> d : now.devices.entrySet()) {
         if (!t.before.devices.containsKey(d.getKey())) {
            lines.add(line("E", id, "added", d.getValue(), Pool.category(d.getValue()), "1"));
            added.add(d.getValue());
         }
      }
      for (Map.Entry<xlG, String> d : t.before.devices.entrySet()) {
         if (!now.devices.containsKey(d.getKey())) {
            lines.add(line("E", id, "removed", d.getValue(), Pool.category(d.getValue()), "1"));
         }
      }
      final int changed = knobs;
      Runnable done = () -> {
         lines.add(line("T", id, amount.name(), System.currentTimeMillis(), t.name));
         record(lines);
         TEACHING.remove(track);
         Mutate.lastSummary = "Learned from your " + amount.label + " example: " + changed + " knobs"
            + (added.isEmpty() ? "" : ", added " + String.join(", ", added));
         Mutation.log("Track mutation: learning: " + amount.label + " example of " + t.name + ": " + changed + " knobs changed"
            + (added.isEmpty() ? "" : ", added " + String.join(", ", added)), null);
      };
      if (t.reference != null && !t.reference.silent()) {
         Hear.Sound r = t.reference;
         lines.add(line("S", id, "ref", r.punchDb(), r.brightHz(), r.flatness(), r.decayMs(), r.pitchHz()));
         Listen.Session s = Listen.Session.open(track, "Teach by Example (listening)");
         if (s != null) {
            s.hear("Listening to your example", sound -> {
               s.close("Teach by Example (listening done)");
               if (sound != null && !sound.silent()) {
                  lines.add(line("S", id, "final", sound.punchDb(), sound.brightHz(), sound.flatness(), sound.decayMs(), sound.pitchHz()));
               }
               done.run();
            });
            return;
         }
      }
      done.run();
   }

   // ------------------------------------------------------------------ snapshots

   /** Every setting's value on a track (a share of its range), with its device's and its own name. */
   static final class Snap {
      final Map<bDH, Double> values = new IdentityHashMap<>();
      final Map<bDH, String[]> names = new IdentityHashMap<>();
      final Map<xlG, String> devices = new IdentityHashMap<>();
   }

   static Snap snap(Object track) {
      Snap s = new Snap();
      try {
         xJo channel = Mutate.channel(track);
         ISf chain = channel == null ? null : channel.KAS();
         if (chain == null) {
            return s;
         }
         Set<Object> walked = Collections.newSetFromMap(new IdentityHashMap<>());
         Mutate.walk(chain, 0, walked, d -> {
            String dev = Mutate.deviceName(d);
            s.devices.put(d, dev);
            for (Object p : Mutate.parameters(d)) {
               if (p instanceof bDH b) {
                  double v = Mutate.share(b);
                  if (!Double.isNaN(v)) {
                     s.values.put(b, v);
                     s.names.put(b, new String[] { dev, Mutate.paramName(b) });
                  }
               }
            }
         });
      } catch (Throwable t) {
         Mutation.log("Track mutation: learning: couldn't read the track's settings", t);
      }
      return s;
   }

   /** For the log: what's been learned so far, briefly. */
   static String summary() {
      Map<String, Double> best = new LinkedHashMap<>();
      PARAMS.entrySet().stream().filter(e -> !e.getKey().startsWith("*|"))
         .sorted((a, b) -> Double.compare(b.getValue().weight(), a.getValue().weight())).limit(5)
         .forEach(e -> best.put(e.getKey(), e.getValue().weight()));
      return ratings() + " rated; top knobs " + best;
   }
}
