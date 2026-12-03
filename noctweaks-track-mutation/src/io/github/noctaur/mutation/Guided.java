package io.github.noctaur.mutation;

import bitwig.obf.bDH;   // a parameter (any kind)
import bitwig.obf.xJo;   // a channel

import com.bitwig.flt.document.core.master.device.AxS;   // one of Bitwig's devices
import com.bitwig.flt.document.core.master.device.ISf;   // a device chain
import com.bitwig.flt.document.core.master.device.cEc;   // a plug-in device
import com.bitwig.flt.document.core.master.device.xlG;   // a device
import com.bitwig.flt.document.core.master.g2L;          // a project
import com.bitwig.flt.document.core.master.ruS;          // a track list

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Consumer;

/**
 * A mutation that listens as it goes. The copy is bounced first (the reference), then each change is made and the
 * copy bounced again: a change that takes the sound too far for the amount (silent, clipping, much louder or
 * quieter, a different pitch when the tone is kept, much brighter or duller, noise, a very different decay) is
 * taken back, and smaller settings moves or another effect are tried instead. Only the copy is ever changed.
 */
final class Guided {
   private Guided() {
   }

   // ------------------------------------------------------------------ how far each amount may go

   /** How far a change may take the sound from the reference, for one amount. */
   record Limits(double louderDb, double quieterDb, double brightOct, double noise, double decayOct, double cents,
         boolean pitchMayGo) {
   }

   static Limits limits(Mutate.Amount a) {
      Limits base = baseLimits(a);
      double[] liked = Learn.exploring() ? null : Learn.liked(a);
      if (liked == null) {
         return base;
      }
      // what you liked at this amount sets how far brightness, noise and pitch may go (within half to twice the
      // starting limits)
      double bright = Math.max(base.brightOct() * 0.5, Math.min(base.brightOct() * 2, liked[0] * 1.25 + 0.1));
      double noise = Math.max(base.noise() * 0.5, Math.min(base.noise() * 2, liked[1] * 1.25 + 0.02));
      double cents = Math.max(base.cents() * 0.5, Math.min(base.cents() * 2, liked[2] * 1.25 + 10));
      return new Limits(base.louderDb(), base.quieterDb(), bright, noise, base.decayOct(), cents, base.pitchMayGo());
   }

   static Limits baseLimits(Mutate.Amount a) {
      return switch (a) {
         // the level is matched at the end, so louder and quieter only catch the extremes along the way
         case LIGHT -> new Limits(6, 15, 0.6, 0.08, 1.0, 35, false);
         case MEDIUM -> new Limits(7, 18, 1.0, 0.15, 1.6, 50, false);
         case STRONG -> new Limits(9, 22, 1.7, 0.25, 2.5, 80, true);
         case WILD -> new Limits(10, 26, 2.6, 0.40, 4.0, 1200, true);
      };
   }

   /** Why a sound is too far from the reference for this amount, or null when it fits. */
   static String judge(Hear.Sound ref, Hear.Sound c, Mutate.Amount amount, boolean keepTone) {
      if (c == null) {
         return null;   // couldn't listen: can't judge (logged already)
      }
      Limits l = limits(amount);
      if (ref == null || ref.silent()) {
         return c.peakDb() > -0.1 ? "clipping" : null;   // nothing to compare with: only keep it from clipping
      }
      if (c.silent() || c.punchDb() < ref.punchDb() - 30) {
         return "silent";
      }
      if (c.peakDb() > -0.1 && ref.peakDb() <= -0.1) {
         return String.format(Locale.ROOT, "clipping (peak %.1f dB)", c.peakDb());
      }
      double loud = c.punchDb() - ref.punchDb();
      if (loud > l.louderDb()) {
         return String.format(Locale.ROOT, "%.1f dB louder", loud);
      }
      if (-loud > l.quieterDb()) {
         return String.format(Locale.ROOT, "%.1f dB quieter", -loud);
      }
      if (ref.pitchHz() > 0 && (keepTone || !l.pitchMayGo())) {
         if (c.pitchHz() <= 0) {
            if (keepTone || amount.ordinal() <= Mutate.Amount.MEDIUM.ordinal()) {
               return "lost its pitch";
            }
         } else {
            double cents = 1200 * Math.log(c.pitchHz() / ref.pitchHz()) / Math.log(2);
            double limit = keepTone ? Math.min(l.cents(), 50) : l.cents();
            if (Math.abs(cents) > limit) {
               return String.format(Locale.ROOT, "pitch moved %.0f cents", cents);
            }
         }
      }
      if (ref.brightHz() > 0 && c.brightHz() > 0) {
         double oct = Math.log(c.brightHz() / ref.brightHz()) / Math.log(2);
         if (Math.abs(oct) > l.brightOct()) {
            return String.format(Locale.ROOT, "%.1f octaves %s", Math.abs(oct), oct > 0 ? "brighter" : "duller");
         }
      }
      if (c.flatness() - ref.flatness() > l.noise()) {
         return String.format(Locale.ROOT, "noisier (%.2f to %.2f)", ref.flatness(), c.flatness());
      }
      // a longer tail is what reverbs and delays are for: only a much shorter one (the sound choked) counts, and a
      // longer one only for Light
      if (ref.decayMs() > 20 && c.decayMs() > 0) {
         double oct = Math.log(Math.max(1, c.decayMs()) / ref.decayMs()) / Math.log(2);
         if (-oct > l.decayOct() || (amount == Mutate.Amount.LIGHT && oct > 2 * l.decayOct())) {
            return String.format(Locale.ROOT, "decay %.0f ms to %.0f ms", ref.decayMs(), c.decayMs());
         }
      }
      return null;
   }

   /**
    * How likely a new effect of each impact is (shapes it, colours it, changes its character) for an amount: Medium
    * keeps to gentle ones, Strong mostly colour with some character, Wild mostly character.
    */
   static double[] impact(Mutate.Amount a) {
      return switch (a) {
         case LIGHT -> new double[] { 3, 1, 0 };
         case MEDIUM -> new double[] { 3, 2, 0 };
         case STRONG -> new double[] { 1, 3, 2 };
         case WILD -> new double[] { 0.3, 2, 3 };
      };
   }

   // ------------------------------------------------------------------ one mutation at a time

   private static final ArrayDeque<Runnable> QUEUE = new ArrayDeque<>();
   private static boolean running;

   /** Mutates the copy, listening as it goes; mutations asked for while one runs wait their turn. */
   static void run(Object copy, g2L project, ruS list, String name, Mutate.Amount amount, long seed) {
      Runnable job = () -> new Run(copy, project, list, name, amount, seed).start();
      synchronized (QUEUE) {
         if (running) {
            QUEUE.add(job);
            return;
         }
         running = true;
      }
      job.run();
   }

   private static void next() {
      Runnable job;
      synchronized (QUEUE) {
         job = QUEUE.poll();
         if (job == null) {
            running = false;
            return;
         }
      }
      job.run();
   }

   /** Of a few effects drawn, the one what was learned favours (each drawn one counts by its learned weight). */
   static Pool.Fx choose(Random rnd, Mutate.Amount amount, java.util.function.Supplier<Pool.Fx> draw) {
      List<Pool.Fx> some = new ArrayList<>();
      for (int i = 0; i < 4; i++) {
         Pool.Fx f = draw.get();
         if (f != null && some.stream().noneMatch(x -> x.name.equals(f.name))) {
            some.add(f);
         }
      }
      if (some.isEmpty()) {
         return null;
      }
      double total = 0;
      double[] w = new double[some.size()];
      for (int i = 0; i < w.length; i++) {
         w[i] = Learn.effectWeight(amount, some.get(i).name);
         total += w[i];
      }
      double r = rnd.nextDouble() * total;
      for (int i = 0; i < w.length; i++) {
         r -= w[i];
         if (r <= 0) {
            return some.get(i);
         }
      }
      return some.get(some.size() - 1);
   }

   // ------------------------------------------------------------------ the steps

   /** One change to the copy, which can be taken back. */
   private abstract static class Step {
      final String kind;
      int tries;
      String kept;   // what it did, for the summary, once kept

      Step(String kind) {
         this.kind = kind;
      }

      /** Makes the change; false when there was nothing to do (then it isn't listened to). */
      abstract boolean apply(Run r);

      /** A plug-in just added: wait for it to load before its settings are set and it's listened to. */
      boolean loading() {
         return false;
      }

      /** Once a new plug-in has loaded: its settings. */
      void loaded(Run r) {
      }

      /** Takes the change back. */
      abstract void revert(Run r);

      /** After a kept change: anything left to tidy (an effect replaced is taken out only now). */
      void keep(Run r) {
      }

      /** Whether to try again after a change was taken back. */
      boolean again() {
         return false;
      }

      /**
       * Before taking a change back: take back only part of it (the rest is listened to again). False when there's
       * nothing left to narrow down.
       */
      boolean narrow(Run r) {
         return false;
      }
   }

   /**
    * The settings of every device on the copy. Light and Medium lean on the instrument (its sound is what changes);
    * Strong and Wild move effects as much. When the result goes too far, half of the moves are taken back at a time
    * (the other half kept) until what's left fits, so one bad setting doesn't cost all the others.
    */
   private static final class Settings extends Step {
      private final Map<bDH, Object> was = new IdentityHashMap<>();
      private Set<Object> macros;
      int moved, seen, narrowed;

      Settings() {
         super("settings");
      }

      /** How much more (or less) a device's settings move, by what it is and the amount. */
      private static double scale(xlG d, Mutate.Amount a) {
         boolean instrument = Mutate.kind(d) == bitwig.obf.HhZ.Hnt;
         return switch (a) {
            case LIGHT -> instrument ? 1.7 : 0.35;
            case MEDIUM -> instrument ? 1.6 : 0.6;
            case STRONG -> instrument ? 1.25 : 1.0;
            case WILD -> 1.0;
         };
      }

      @Override
      boolean apply(Run r) {
         was.clear();
         narrowed = 0;
         int[] m = { 0 }, s = { 0 };
         Set<Object> walked = Collections.newSetFromMap(new IdentityHashMap<>());
         macros = Mutate.macros(r.chain);
         Mutate.walk(r.chain, 0, walked, d -> Mutate.mutateDevice(d, r.amount, r.rnd, m, s, r.o.keepTone, scale(d, r.amount), was,
            macros));
         if (tries == 1) {
            Mutation.log("Track mutation: " + macros.size() + " settings on remote controls pages (moved more often)", null);
         }
         moved = m[0];
         seen = s[0];
         kept = moved + " settings";
         return moved > 0;
      }

      @Override
      boolean narrow(Run r) {
         if (was.size() < 2 || narrowed >= 5) {
            return false;
         }
         List<bDH> all = new ArrayList<>(was.keySet());
         Collections.shuffle(all, r.rnd);
         for (bDH p : all.subList(0, all.size() / 2)) {
            Mutate.restore(p, was.remove(p));
         }
         narrowed++;
         kept = was.size() + " settings";
         return true;
      }

      @Override
      void revert(Run r) {
         for (Map.Entry<bDH, Object> e : was.entrySet()) {
            Mutate.restore(e.getKey(), e.getValue());
         }
         was.clear();
      }

      @Override
      void keep(Run r) {
         for (Map.Entry<bDH, Object> e : was.entrySet()) {
            bDH p = e.getKey();
            r.recipe.param(p, Mutate.shareOf(p, e.getValue()), Mutate.share(p), macros != null && macros.contains(p));
         }
      }

      @Override
      boolean again() {
         return tries < 2;   // one fresh set of moves after everything was taken back
      }
   }

   /** A new device somewhere in the chain; another one is tried when it goes too far. */
   private abstract static class Add extends Step {
      final int maxTries;
      xlG device;
      Pool.Fx fx;
      final Set<String> rejected = new HashSet<>();

      Add(String kind, int maxTries) {
         super(kind);
         this.maxTries = maxTries;
      }

      @Override
      boolean loading() {
         return device instanceof cEc && fx != null && fx.plugin() && Mutate.parameters(device).size() < 2;
      }

      @Override
      void loaded(Run r) {
         List<xlG> still = new ArrayList<>();
         Mutate.settle(device, fx, r.amount, r.rnd, r.o, still);
         if (!still.isEmpty()) {
            Mutation.log("Track mutation: " + fx + " reported no settings to Bitwig; left as it loads", null);
         }
      }

      @Override
      void revert(Run r) {
         if (device != null) {
            r.recipe.effect(kind, fx != null ? fx.name : Mutate.deviceName(device), fx != null ? fx.category : "note", false);
            try {
               r.chain.cfM(device);   // take it out again
            } catch (Throwable t) {
               Mutation.log("Track mutation: couldn't take " + kept + " out again", t);
            }
            if (fx != null) {
               rejected.add(fx.name);
            }
            device = null;
         }
      }

      @Override
      boolean again() {
         return tries < maxTries;
      }
   }

   /** An effect at the end of the chain, of a kind the amount allows. */
   private static final class Effect extends Add {
      Effect() {
         super("effect", 3);
      }

      @Override
      boolean apply(Run r) {
         for (int i = 0; i < 6; i++) {
            Pool.Fx f = choose(r.rnd, r.amount, () -> Pool.pickByImpact(r.rnd, r.o.from, r.categories, impact(r.amount), r.used));
            if (f == null) {
               return false;
            }
            if (rejected.contains(f.name) || r.used.contains(f.name)) {
               continue;
            }
            List<String> added = new ArrayList<>();
            xlG d = Mutate.insert(r.chain, f, r.project, r.chain.HL().size(), added);
            if (d == null) {
               rejected.add(f.name);
               continue;
            }
            device = d;
            fx = f;
            kept = f.toString();
            if (!loading()) {
               Mutate.settle(d, f, r.amount, r.rnd, r.o, new ArrayList<>());
            }
            return true;
         }
         return false;
      }

      @Override
      void keep(Run r) {
         r.categories.add(fx.category);
         r.used.add(fx.name);
      }
   }

   /** A glitch or stutter effect at the end of the chain. */
   private static final class Glitch extends Add {
      Glitch() {
         super("glitch", 3);
      }

      @Override
      boolean apply(Run r) {
         for (int i = 0; i < 6; i++) {
            Pool.Fx f = choose(r.rnd, r.amount, () -> Pool.pick(r.rnd, r.o.from, r.categories, true));
            if (f == null) {
               return false;
            }
            if (rejected.contains(f.name) || r.used.contains(f.name)) {
               continue;
            }
            xlG d = Mutate.insert(r.chain, f, r.project, r.chain.HL().size(), new ArrayList<>());
            if (d == null) {
               rejected.add(f.name);
               continue;
            }
            device = d;
            fx = f;
            kept = f.toString();
            if (!loading()) {
               Mutate.settle(d, f, r.amount, r.rnd, r.o, new ArrayList<>());
            }
            return true;
         }
         return false;
      }

      @Override
      void keep(Run r) {
         r.categories.add(fx.category);
         r.used.add(fx.name);
      }
   }

   /** A note effect just before the instrument. */
   private static final class NoteEffect extends Add {
      NoteEffect() {
         super("note effect", 2);
      }

      @Override
      boolean apply(Run r) {
         xlG instrument = Mutate.instrument(r.chain);
         if (instrument == null) {
            return false;
         }
         for (int i = 0; i < 6; i++) {
            Catalog.Dev dev = Catalog.pick(r.rnd, r.amount.noteTier, r.o.keepTone);
            if (dev != null && r.rnd.nextDouble() * 2 > Learn.effectWeight(r.amount, dev.name())) {
               Catalog.Dev other = Catalog.pick(r.rnd, r.amount.noteTier, r.o.keepTone);   // one less liked: maybe another
               if (other != null && Learn.effectWeight(r.amount, other.name()) > Learn.effectWeight(r.amount, dev.name())) {
                  dev = other;
               }
            }
            if (dev == null) {
               return false;
            }
            if (rejected.contains(dev.name()) || r.used.contains(dev.name())) {
               continue;
            }
            try {
               AxS d = Mutate.notePreset(dev, r.rnd);
               if (d == null) {
                  d = AxS.lYc(dev.uuid());
               }
               r.chain.cfM(d, Math.max(0, r.chain.HL().indexOf(instrument)));
               device = d;
               fx = null;
               kept = dev.toString();
               rejected.add(dev.name());   // not tried twice, kept or not
               r.used.add(dev.name());
               Mutate.settle(d, null, r.amount, r.rnd, r.o, new ArrayList<>());
               return true;
            } catch (Throwable t) {
               Mutation.log("Track mutation: could not add " + dev, t);
               rejected.add(dev.name());
            }
         }
         return false;
      }
   }

   /**
    * One of the chain's effects replaced by another of its kind. The old one comes out and the new one goes in its
    * place; if the new one goes too far, the old one goes back exactly where it was.
    */
   private static final class Replace extends Add {
      private final xlG old;
      private final String oldName;
      private int at = -1;

      Replace(xlG old) {
         super("replace", 2);
         this.old = old;
         this.oldName = Mutate.deviceName(old);
      }

      @Override
      boolean apply(Run r) {
         at = r.chain.HL().indexOf(old);
         if (at < 0) {
            return false;
         }
         String category = Pool.category(oldName);
         for (int i = 0; i < 4; i++) {
            Pool.Fx f = Pool.like(r.rnd, r.o.from, category, oldName);
            if (f == null && r.amount.ordinal() >= Mutate.Amount.STRONG.ordinal()) {
               f = Pool.pick(r.rnd, r.o.from, r.categories, false);
            }
            if (f == null) {
               return false;
            }
            if (rejected.contains(f.name)) {
               continue;
            }
            xlG made = Mutate.make(f, r.project);
            if (made == null) {
               rejected.add(f.name);
               continue;
            }
            try {
               r.chain.cfM(old);          // the old effect out (kept, to go back if need be)
               r.chain.cfM(made, at);     // the new one in its place
            } catch (Throwable t) {
               Mutation.log("Track mutation: could not replace " + oldName, t);
               return false;
            }
            device = made;
            fx = f;
            kept = f + " in place of " + oldName;
            if (!loading()) {
               Mutate.settle(made, f, r.amount, r.rnd, r.o, new ArrayList<>());
            }
            return true;
         }
         return false;
      }

      @Override
      void revert(Run r) {
         super.revert(r);
         try {
            if (r.chain.HL().indexOf(old) < 0) {
               r.chain.cfM(old, Math.max(0, Math.min(at, r.chain.HL().size())));   // back where it was
            }
         } catch (Throwable t) {
            Mutation.log("Track mutation: couldn't put " + oldName + " back", t);
         }
      }

      @Override
      void keep(Run r) {
         r.categories.add(fx.category);
      }
   }

   // ------------------------------------------------------------------ a run

   private static final class Run {
      final Object copy;
      final g2L project;
      final ruS list;
      final String name;
      final Mutate.Amount amount;
      final long seed;
      final Random rnd;
      final Mutate.Options o;
      final Set<String> categories = new HashSet<>();
      final Set<String> used = new HashSet<>();
      final List<String> kept = new ArrayList<>();
      final Map<String, Integer> undone = new LinkedHashMap<>();
      ISf chain;
      Listen.Session session;
      Hear.Sound reference;
      Learn.Recipe recipe;
      List<Step> steps;
      int index, bounces;
      long started;

      Run(Object copy, g2L project, ruS list, String name, Mutate.Amount amount, long seed) {
         this.copy = copy;
         this.project = project;
         this.list = list;
         this.name = name;
         this.amount = amount;
         this.seed = seed;
         this.rnd = new Random(seed);
         this.o = new Mutate.Options(project);
      }

      void start() {
         started = System.currentTimeMillis();
         Learn.explore(rnd);
         recipe = Learn.begin(name, amount, seed);
         try {
            xJo channel = Mutate.channel(copy);
            chain = channel == null ? null : channel.KAS();
         } catch (Throwable t) {
            chain = null;
         }
         if (chain == null) {
            Mutation.log("Track mutation: the copy has no device chain", null);
            finish();
            return;
         }
         session = Listen.Session.open(copy, "Mutate Track (listening)");
         if (session == null) {
            Mutation.log("Track mutation: can't listen to " + name + "; mutating without listening", null);
            unguided();
            return;
         }
         status("listening to the copy");
         hear(sound -> {
            if (sound == null) {
               Mutation.log("Track mutation: couldn't hear the copy of " + name + "; mutating without listening", null);
               session.close("Mutate Track (listening done)");
               session = null;
               unguided();
               return;
            }
            reference = sound;
            recipe.sound("ref", sound);
            Mutation.log("Track mutation: reference for " + name + ": " + sound
               + (sound.silent() ? " (silent at middle C: only clipping is checked)" : ""), null);
            plan();
            index = 0;
            step();
         });
      }

      /** Listening isn't possible: the mutation as before. */
      private void unguided() {
         try {
            Mutate.mutate(copy, project, list, name, amount, seed);
         } finally {
            Guided.next();
         }
      }

      private void plan() {
         steps = new ArrayList<>();
         for (xlG d : Mutate.top(chain)) {
            categories.add(Pool.category(Mutate.deviceName(d)));
         }
         if (o.change) {
            steps.add(new Settings());
         }
         if (o.replace && amount != Mutate.Amount.LIGHT) {
            int max = amount == Mutate.Amount.LIGHT ? 1 : amount.effects + 1;
            for (xlG d : Mutate.top(chain)) {
               if (steps.stream().filter(s -> s instanceof Replace).count() >= max) {
                  break;
               }
               String n = Mutate.deviceName(d);
               boolean effect = Mutate.kind(d) == bitwig.obf.HhZ.cfM && !Mutate.KEEP.matcher(n).find()
                  && (d instanceof AxS || (d instanceof cEc && Pool.isPluginEffect(n)));
               if (effect && rnd.nextDouble() < amount.replace) {
                  steps.add(new Replace(d));
               }
            }
         }
         if (o.noteEffects) {
            // note effects are for Strong and Wild: Light and Medium change the sound, not the notes
            int n = switch (amount) {
               case LIGHT, MEDIUM -> 0;
               case STRONG -> rnd.nextDouble() < 0.5 ? 1 : 0;
               case WILD -> rnd.nextDouble() < 0.5 ? 2 : 1;
            };
            for (int i = 0; i < n; i++) {
               steps.add(new NoteEffect());
            }
         }
         if (o.glitch) {
            int n = amount == Mutate.Amount.WILD ? 1 + rnd.nextInt(2) : 1;
            for (int i = 0; i < n; i++) {
               steps.add(new Glitch());
            }
         }
         if (o.addEffects) {
            int n = switch (amount) {
               case LIGHT -> 0;
               case MEDIUM -> rnd.nextDouble() < 0.4 ? 1 : 0;
               case STRONG -> rnd.nextDouble() < 0.5 ? 2 : 1;
               case WILD -> rnd.nextDouble() < 0.5 ? 3 : 2;
            };
            for (int i = 0; i < n; i++) {
               steps.add(new Effect());
            }
         }
         // a track with few settings to move (a plug-in that shows Bitwig only a few) gets an effect more, so
         // that Light and Medium are still heard: decided after the settings step (see step())
      }

      private boolean extraChecked;

      private void step() {
         if (index >= steps.size()) {
            if (!extraChecked && o.addEffects) {
               extraChecked = true;
               Settings s = (Settings) steps.stream().filter(x -> x instanceof Settings).findFirst().orElse(null);
               if (s == null || s.seen < 8) {
                  steps.add(new Effect());
                  step();
                  return;
               }
            }
            matchLevel();
            return;
         }
         Step s = steps.get(index);
         s.tries++;
         status(s.kind + (steps.size() > 1 ? " (" + (index + 1) + " of " + steps.size() + ")" : ""));
         boolean changed = edit("Mutate Track", () -> s.apply(this));
         if (!changed) {
            index++;
            step();
            return;
         }
         if (s.loading()) {
            waitLoaded(s, 0);
         } else {
            check(s);
         }
      }

      /** A plug-in just added: up to five seconds for it to load and report its settings. */
      private void waitLoaded(Step s, int waited) {
         if (!s.loading() || waited >= 5000) {
            edit("Mutate Track (new plug-in)", () -> {
               s.loaded(this);
               return true;
            });
            check(s);
            return;
         }
         Mutate.later(250, () -> waitLoaded(s, waited + 250));
      }

      private void check(Step s) {
         // a moment for the change to reach the audio engine (and a plug-in's own process) before the bounce
         Mutate.later(200, () -> hear(sound -> {
            String why = judge(reference, sound, amount, o.keepTone);
            if (why == null) {
               edit("Mutate Track", () -> {
                  s.keep(this);
                  return true;
               });
               if (s instanceof Add a && a.device != null) {
                  recipe.effect(a.kind, a.fx != null ? a.fx.name : Mutate.deviceName(a.device),
                     a.fx != null ? a.fx.category : "note", true);
               }
               kept.add(s.kept);
               index++;
               step();
               return;
            }
            String before = s.kept;
            boolean[] narrowed = { false };
            edit("Mutate Track (part taken back)", () -> narrowed[0] = s.narrow(this));
            if (narrowed[0]) {
               Mutation.log("Track mutation: " + before + " took it too far (" + why + "); trying " + s.kept, null);
               check(s);
               return;
            }
            Mutation.log("Track mutation: " + s.kept + " took it too far (" + why + "); taken back", null);
            undone.merge(s.kind, 1, Integer::sum);
            edit("Mutate Track (taken back)", () -> {
               s.revert(this);
               return true;
            });
            if (!s.again()) {
               index++;
            }
            step();
         }));
      }

      private void hear(Consumer<Hear.Sound> then) {
         bounces++;
         session.hear("Mutating " + name + "…", then);
      }

      /**
       * The copy's fader set so it's as loud as the original was (both heard before the fader, so this is the
       * difference the mutation made). Bitwig's fader is a cube-law gain: dB = 60 log10(value), 1 at 0 dB.
       */
      private void matchLevel() {
         if (reference == null || reference.silent()) {
            finish();
            return;
         }
         status("matching the level");
         Mutate.later(200, () -> hear(sound -> {
            try {
               recipe.sound("final", sound);
               if (sound != null && !sound.silent()) {
                  double delta = reference.punchDb() - sound.punchDb();
                  if (Math.abs(delta) >= 0.5) {
                     xJo channel = Mutate.channel(copy);
                     bitwig.obf.Opy fader = channel.TbN().tSS();
                     bitwig.obf.aL range = fader.jHi();
                     double v = fader.iCS();
                     double want = Math.max(range.wGc(), Math.min(range.qoU(), v * Math.pow(10, delta / 60)));
                     edit("Mutate Track (level)", () -> {
                        fader.d_(want);
                        return true;
                     });
                     double got = 60 * Math.log10(want / Math.max(1e-9, v));
                     levelDb = got;
                     Mutation.log(String.format(Locale.ROOT, "Track mutation: level matched: fader %+.1f dB%s", got,
                        Math.abs(got - delta) > 0.5 ? String.format(Locale.ROOT, " (wanted %+.1f dB, the fader's end)", delta) : ""), null);
                  }
               }
            } catch (Throwable t) {
               Mutation.log("Track mutation: couldn't match the level", t);
            }
            finish();
         }));
      }

      private double levelDb;

      private void finish() {
         try {
            if (session != null) {
               session.close("Mutate Track (listening done)");
            }
            if (recipe != null) {
               Learn.finish(recipe, copy, project);
               Learn.resetRating();
            }
            String mutant = Mutate.rename(copy, list, name);
            if (mutant != null) {
               Mutate.later(800, () -> Mutate.keepName(copy, project, mutant));
            }
            long ms = System.currentTimeMillis() - started;
            String did = kept.isEmpty() ? "nothing that fit" : String.join(", ", kept);
            String back = undone.isEmpty() ? "" : "; taken back: " + undone.entrySet().stream()
               .map(e -> e.getValue() + " " + e.getKey()).reduce((a, b) -> a + ", " + b).orElse("");
            Mutation.log(String.format(Locale.ROOT, "Track mutation: %s mutation of %s (seed %d), listened %d times in %.1f s: %s%s",
               amount.label, name, seed, bounces, ms / 1000.0, did, back), null);
            Mutate.lastSummary = amount.label + ": " + did + (undone.isEmpty() ? "" : " (" + undone.values().stream()
               .mapToInt(Integer::intValue).sum() + " taken back)")
               + (Math.abs(levelDb) >= 0.5 ? String.format(Locale.ROOT, ", level %+.1f dB", levelDb) : "");
         } catch (Throwable t) {
            Mutation.log("Track mutation: finishing", t);
         } finally {
            Guided.next();
         }
      }

      private void status(String what) {
         Mutate.lastSummary = "Mutating " + name + "… " + what;
      }

      /** One undo step around a change. */
      private boolean edit(String stepName, java.util.function.BooleanSupplier change) {
         NocUndo edit = new NocUndo();
         boolean began = false;
         try {
            began = edit.cfM(project, stepName);
         } catch (Throwable t) {
            Mutation.log("Track mutation: could not start an undo step", t);
         }
         try {
            return change.getAsBoolean();
         } catch (Throwable t) {
            Mutation.log("Track mutation: " + stepName, t);
            return false;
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
   }
}
