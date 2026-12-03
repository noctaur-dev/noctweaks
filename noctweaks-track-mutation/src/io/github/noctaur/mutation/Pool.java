package io.github.noctaur.mutation;

import bitwig.obf.HhZ;   // a device's kind: audio to audio (an effect), note to audio (an instrument)...

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * What a mutation can add: Bitwig's own audio effects (by their device UUIDs), the audio-effect plug-ins Bitwig
 * has scanned (CLAP, VST3, VST2, best format first) and the user's own mutation presets (.bwpreset files, such as
 * FX Grid patches). Each gets a category from its name and details, with a table of well-known plug-ins (glitch
 * and stutter plug-ins among them) so the mod knows what an installed plug-in does.
 */
final class Pool {
   private Pool() {
   }

   enum Source {
      BITWIG, PLUGIN, PRESET
   }

   /** One effect: Bitwig's (uuid), a plug-in (item: its metadata, file: what holds it) or a preset file. */
   static final class Fx {
      final String name;
      final String category;
      final UUID uuid;
      final Object item;   // the plug-in's metadata (LQR)
      final Object file;   // the plug-in file's metadata (iyP)
      final File preset;   // a .bwpreset
      final String format;
      final Source source;
      /** Settings to start from: name pattern, then the share of its range to land in (from, to). */
      final List<Recipe> recipe;

      Fx(String name, String category, UUID uuid, Object item, Object file, File preset, String format, Source source,
         List<Recipe> recipe) {
         this.name = name;
         this.category = category;
         this.uuid = uuid;
         this.item = item;
         this.file = file;
         this.preset = preset;
         this.format = format;
         this.source = source;
         this.recipe = recipe == null ? List.of() : recipe;
      }

      boolean plugin() {
         return source == Source.PLUGIN;
      }

      boolean glitch() {
         return GLITCHY.contains(category);
      }

      /** Changes pitch or tuning: left out when the mutation keeps the tone (unless glitches are asked for). */
      boolean tonal() {
         return category.equals("pitch");
      }

      Fx withRecipe(List<Recipe> r) {
         return new Fx(name, category, uuid, item, file, preset, format, source, r);
      }

      @Override
      public String toString() {
         return name + (source == Source.BITWIG ? "" : " (" + format + ")") + " [" + category + "]";
      }
   }

   /** A setting to start a new device from: parameters whose name matches land between from and to (shares). */
   record Recipe(Pattern name, double from, double to) {
      static Recipe of(String regex, double from, double to) {
         return new Recipe(Pattern.compile("(?i)" + regex), from, to);
      }
   }

   /** The categories that count as glitch and stutter. */
   static final Set<String> GLITCHY = Set.of("glitch", "stutter", "gate", "granular", "lofi");

   private static Fx fx(String name, String uuid, String category) {
      return new Fx(name, category, UUID.fromString(uuid), null, null, null, "Bitwig", Source.BITWIG, null);
   }

   /** Bitwig's own audio effects worth adding (no routing, analysis or sidechain-only devices). */
   static final List<Fx> BITWIG = List.of(
      fx("Delay+", "f2baa2a8-36c5-4a79-b1d9-a4e461c45ee9", "delay"),
      fx("Delay-1", "2a7a7328-3f7a-4afb-95eb-5230c298bb90", "delay"),
      fx("Delay-2", "71539d5d-1c7a-4dac-8f74-29e23b89b599", "delay"),
      fx("Delay-4", "f95a0e18-5a8b-4f53-93ad-8be73fd668bd", "delay"),
      fx("Echo", "43c102c9-ce32-4dd8-b207-f0831733b17b", "delay"),
      fx("Reverb", "5a1cb339-1c4a-4cc7-9cae-bd7a2058153d", "reverb"),
      fx("Convolution", "528f7939-87c0-4997-8e71-6331d2eee388", "reverb"),
      fx("Chorus", "d275f9a6-0e4a-409c-9dc4-d74af90bc7ae", "modulation"),
      fx("Chorus+", "1b8f2226-c432-4a0a-9830-69bc76d1a276", "modulation"),
      fx("Flanger", "8393c436-b11b-4fee-85dd-b2ef0a2ed380", "modulation"),
      fx("Flanger+", "a99f8c3c-7813-4e6b-a18a-302c74286efc", "modulation"),
      fx("Phaser", "fc87ae07-1624-449f-8dae-2db5d93e1aa9", "modulation"),
      fx("Phaser+", "fd7a9e6c-6992-40c2-be3b-ac8ed48553e9", "modulation"),
      fx("Phase-4", "252723bf-68a6-4ee6-81f8-95ba4d0fb467", "modulation"),
      fx("Tremolo", "f3b90fff-402b-4187-9aab-620f441577b9", "modulation"),
      fx("Rotary", "8fc25e70-b92b-4096-8270-42e492df501a", "modulation"),
      fx("Ring-Mod", "374feaeb-c785-4243-9d08-3f9099b4c0cb", "pitch"),
      fx("Freq Shifter", "7ec87fdf-0bf8-42e7-b54b-5d8b68e330b1", "pitch"),
      fx("Freq Shifter+", "eb28831d-2478-4918-bd51-bcc1ff4c7eed", "pitch"),
      fx("Distortion", "b5b2b08e-730e-4192-be71-f572ceb5069b", "distortion"),
      fx("Saturator", "93d11348-86ae-4ead-9fe7-84ac03b9369c", "distortion"),
      fx("Bit-8", "43875255-6f1f-4d54-a5ad-c45bff793477", "distortion"),
      fx("Amp", "41be8f3a-6d24-4442-9508-8548dbe62d47", "distortion"),
      fx("Treemonster", "e45e00d2-85a0-4c05-8321-819694befa09", "distortion"),
      fx("Over", "41b34699-8e5d-4534-a429-a67d488ba6ac", "distortion"),
      fx("Bend", "6aec6e78-9c1e-4c0b-8a88-0c2c37890a1d", "distortion"),
      fx("Filter", "4ccfc70e-59bd-4e97-a8a7-d8cdce88bf42", "filter"),
      fx("Filter+", "6d621c1c-ab64-43b4-aea3-dad37e6f649c", "filter"),
      fx("Ladder", "abfbbd63-8801-4bdb-a1ad-4b197f4d41e0", "filter"),
      fx("Sweep", "ab52804f-1169-4657-b8c8-8db5532cf717", "filter"),
      fx("Comb", "20e18780-8438-48d3-b234-40dcbaa947b8", "filter"),
      fx("Resonator Bank", "b64070ae-5a59-4640-bb6a-194619bc12d8", "filter"),
      fx("Sculpt", "8d9d63db-9991-4e46-8b4c-77755d1fcaab", "filter"),
      fx("Tilt", "061dcec6-543f-46f6-b679-f092eeefdbe4", "filter"),
      fx("EQ-2", "01af068e-1e49-4777-a6e6-7f1dc679227a", "eq"),
      fx("EQ-5", "227e2e3c-75d5-46f3-960d-8fb5529fe29f", "eq"),
      fx("EQ+", "e4815188-ba6f-4d14-bcfc-2dcb8f778ccb", "eq"),
      fx("Compressor", "2b1b4787-8d74-4138-877b-9197209eef0f", "dynamics"),
      fx("Compressor+", "42b32cd2-6275-4ff1-970f-4fac71d15ad9", "dynamics"),
      fx("Dynamics", "22e785a2-a187-41e9-a0f2-66343694014c", "dynamics"),
      fx("Transient Control", "71e6dbd8-a117-4ff0-85e8-5650f5a76d98", "dynamics"),
      fx("Focus", "42208fc5-02fd-42b4-9681-a8fadb46575f", "dynamics"),
      fx("Blur", "72a3018d-788b-472c-b1d7-16419d00f4c6", "space"),
      fx("Dual Pan", "c94820f8-3779-438b-a85b-868e57b746cc", "space"),
      fx("Pitch Shifter", "384fe469-6023-4f69-9560-e0c2eec2da49", "pitch")
   );

   static Fx bitwig(String name) {
      for (Fx f : BITWIG) {
         if (f.name.equals(name)) {
            return f;
         }
      }
      return null;
   }

   /**
    * Glitch and stutter kits made from Bitwig's own devices, for when no glitch plug-in is installed (or plug-ins
    * aren't used): each is a device with settings to start from, nudged by the mutation after.
    */
   static List<Fx> bitwigGlitches() {
      List<Fx> out = new ArrayList<>();
      add(out, "Tremolo", "gate", List.of(Recipe.of("depth|amount", 0.85, 1.0), Recipe.of("shape|wave|form", 0.65, 1.0),
         Recipe.of("rate|speed|freq", 0.45, 0.85)));
      add(out, "Delay-1", "stutter", List.of(Recipe.of("feedback|fb", 0.68, 0.93), Recipe.of("^time|delay time|^delay$", 0.02, 0.22),
         Recipe.of("mix|dry/wet|^wet$", 0.3, 0.6)));
      add(out, "Bit-8", "lofi", List.of(Recipe.of("rate|sampl|downs|decim", 0.45, 0.9), Recipe.of("bit|quant", 0.3, 0.8),
         Recipe.of("mix|dry/wet|^wet$", 0.35, 0.8)));
      add(out, "Ring-Mod", "glitch", List.of(Recipe.of("mix|dry/wet|^wet$", 0.15, 0.45)));
      add(out, "Freq Shifter", "glitch", List.of(Recipe.of("mix|dry/wet|^wet$", 0.2, 0.5)));
      add(out, "Pitch Shifter", "granular", List.of(Recipe.of("grain", 0.0, 0.3), Recipe.of("mix|dry/wet|^wet$", 0.3, 0.6)));
      return out;
   }

   private static void add(List<Fx> out, String name, String category, List<Recipe> recipe) {
      Fx f = bitwig(name);
      if (f != null) {
         out.add(new Fx(f.name, category, f.uuid, null, null, null, "Bitwig kit", Source.BITWIG, recipe));
      }
   }

   // ------------------------------------------------------------------ what plug-ins do

   /**
    * Well-known plug-ins and what they do, by words in their name (and maker). Checked before the general word
    * rules, so "Infiltrator" is a glitch plug-in, not "other".
    */
   private static final Map<Pattern, String> KNOWN = new LinkedHashMap<>();

   static {
      known("infiltrator|glitch ?2?\\b|dblue|effectrix|turnado|looperator|artillery|stutter ?edit|fracture|hysteresis"
         + "|quadrant|subvert|buffer ?override|skidder|replicant|beat ?repeat|glitchbox|sugar ?bytes|data ?mosh|backmask"
         + "|break ?tweaker|beatformer|kick ?ass glitch|cryogen|tantra|stutter|glitch", "glitch");
      known("shaperbox|volumeshaper|timeshaper|filtershaper|gross ?beat|halftime|tremolator|lfo ?tool|kickstart"
         + "|trance ?gate|gater|slicer|chopper", "gate");
      known("portal|crystallizer|granul|grain|emergence|quanta|arbhar|mangle", "granular");
      known("rc-?20|retro ?color|vinyl|lo-?fi|lofi|sketch ?cassette|wow ?&? ?flutter|tape ?stop|decimat|krush|bitcrush"
         + "|redux|camelcrusher", "lofi");
      known("little ?alterboy|alterboy|micropitch|pitch|harmoniz|octaver|whammy|freq ?shift|ring ?mod", "pitch");
      known("valhalla ?(vintage|room|plate|supermassive|shimmer)|raum|pro-?r|seventh ?heaven|blackhole|cloudseed", "reverb");
      known("echoboy|valhalla ?delay|h-?delay|timeless|replika|deelay|ricochet|tal-?dub|supercharger", "delay");
      known("decapitator|saturn|trash|ott\\b|devil-?loc|thermal|fuzz|radiator", "distortion");
      known("movement|panman|microshift|dimension|chorus|flanger|phaser|vibrato|rotary", "modulation");
   }

   private static void known(String regex, String category) {
      KNOWN.put(Pattern.compile("(?i)(" + regex + ")"), category);
   }

   /** A category from words in a name and its details. */
   static String category(String text) {
      String t = text == null ? "" : text.toLowerCase(Locale.ROOT);
      for (Map.Entry<Pattern, String> e : KNOWN.entrySet()) {
         if (e.getKey().matcher(t).find()) {
            return e.getValue();
         }
      }
      if (t.matches(".*(reverb|verb|room|hall|plate|shimmer|convol).*")) {
         return "reverb";
      }
      if (t.matches(".*(delay|echo|tape|dub|ping|pong).*")) {
         return "delay";
      }
      if (t.matches(".*(chorus|flang|phas|trem|vibrato|rotary|leslie|ensemble|modul|wobble|lfo).*")) {
         return "modulation";
      }
      if (t.matches(".*(dist|drive|satur|fuzz|crush|bit|amp|clip|tube|heat|grit|destroy).*")) {
         return "distortion";
      }
      if (t.matches(".*(filter|ladder|formant|wah|resonat|comb).*")) {
         return "filter";
      }
      if (t.matches(".*(\\beq\\b|equal|tone|tilt|eq[0-9]).*")) {
         return "eq";
      }
      if (t.matches(".*(comp|limit|dynamic|transient|expand|glue|squash).*")) {
         return "dynamics";
      }
      if (t.matches(".*(freeze|stereo|width|imager|pan|space).*")) {
         return "space";
      }
      return "other";
   }

   // ------------------------------------------------------------------ plug-ins

   private static volatile List<Fx> plugins;

   /** The audio-effect plug-ins Bitwig has scanned (read once, then kept). */
   static List<Fx> plugins() {
      List<Fx> p = plugins;
      if (p == null) {
         p = scan();
         plugins = p;
      }
      return p;
   }

   static void rescan() {
      plugins = null;
   }

   private static List<Fx> scan() {
      Map<String, Fx> byName = new LinkedHashMap<>();
      int seen = 0;
      // best format first: a plug-in in several formats is kept once
      seen += add(byName, "CLAP", () -> com.bitwig.flt.library.metadata.reader.BZG.Hnt().MRY());
      seen += add(byName, "VST3", () -> com.bitwig.flt.library.metadata.reader.BZG.MRY().MRY());
      seen += add(byName, "VST2", () -> com.bitwig.flt.library.metadata.reader.BZG.cfM().MRY());
      List<Fx> out = new ArrayList<>(byName.values());
      Mutation.log("Track mutation: " + out.size() + " audio-effect plug-ins to choose from (" + seen + " plug-ins scanned)", null);
      return out;
   }

   private interface Files {
      List<?> get() throws Throwable;
   }

   private static int add(Map<String, Fx> byName, String format, Files files) {
      int n = 0;
      try {
         List<?> list = files.get();
         if (list == null) {
            return 0;
         }
         for (Object f : new ArrayList<Object>(list)) {
            if (!(f instanceof com.bitwig.flt.library.metadata.master.b holder)
               || !(f instanceof com.bitwig.flt.library.metadata.master.iyP)) {
               continue;
            }
            int count = 0;
            try {
               count = holder.NC();
            } catch (Throwable ignored) {
            }
            for (int i = 0; i < count; i++) {
               try {
                  com.bitwig.flt.library.metadata.master.LQR item = holder.MRY(i);
                  if (item == null) {
                     continue;
                  }
                  n++;
                  if (item.Nnn() != HhZ.cfM) {   // only audio to audio: effects
                     continue;
                  }
                  String name = item.fFM();
                  if (name == null || name.isBlank()) {
                     continue;
                  }
                  String key = name.trim().toLowerCase(Locale.ROOT);
                  if (byName.containsKey(key) || skip(key)) {
                     continue;
                  }
                  byName.put(key, new Fx(name.trim(), category(key + " " + extra(item)), null, item, f, null, format, Source.PLUGIN, null));
               } catch (Throwable t) {
                  // one odd entry: skip it
               }
            }
         }
      } catch (Throwable t) {
         Mutation.log("Track mutation: could not read the " + format + " plug-ins", t);
      }
      return n;
   }

   /** More text about a plug-in (creator, category) for guessing its category. */
   private static String extra(com.bitwig.flt.library.metadata.master.LQR item) {
      StringBuilder s = new StringBuilder();
      try {
         s.append(item.PD3()).append(' ');
      } catch (Throwable ignored) {
      }
      try {
         s.append(item.Esj()).append(' ');
      } catch (Throwable ignored) {
      }
      try {
         s.append(item.jFL());
      } catch (Throwable ignored) {
      }
      return s.toString().toLowerCase(Locale.ROOT);
   }

   /** Plug-ins that don't change the sound in an interesting way (meters, tuners, bridges...). */
   private static boolean skip(String name) {
      return name.matches(".*(analy[sz]|meter|tuner|scope|spectrum|loudness|lufs|correlation|utility|bridge|\\bara\\b|melodyne"
         + "|wrapper|shell|test|noise gen|signal gen|sidechain|midi|kontakt|komplete kontrol|vocoder|reaktor|scaler|router|link).*");
   }

   // ------------------------------------------------------------------ presets

   private static volatile List<Fx> presets;

   /** Bitwig's devices that only route, measure or test: their presets aren't added. */
   private static final Pattern NOT_ADDED = Pattern.compile("(?i)^(tool|tuner|oscilloscope|spectrum|test tone|dc offset|"
      + "hw .*|audio receiver|note receiver|audio mod|.*split|mid-side split|stereo split|fx selector|peak limiter|replacer)$");

   private static final Pattern GLITCH_WORDS = Pattern.compile("(?i)(glitch|stutter|repeat|retrigger|buffer|chop|slice|"
      + "gate|granul|grain|lo-?fi|crush|bitcrush|decimat|tape stop|scatter|broken|mangl)");

   /**
    * Presets of Bitwig's audio effects on this computer (the installed sound packages and the library), and the
    * user's mutation presets: each a device with its sound designed, the kind a mutation can add. The kind comes
    * from words in the preset's name first (a "Stutter Gate" Chain is a glitch), then from its device.
    */
   /** The preset list was read again: build the effects from it next time they're asked for. */
   static void presetsChanged() {
      presets = null;
   }

   static List<Fx> presets() {
      List<Fx> p = presets;
      if (p != null) {
         return p;
      }
      if (!Library.ready()) {
         Library.start();
         if (!Library.ready()) {
            return List.of();   // still being read (and none from last time): next time
         }
      }
      List<Fx> out = new ArrayList<>();
      for (Library.Preset x : Library.presets()) {
         if (!"audio_to_audio".equals(x.type()) || !(x.bitwig() || x.own()) || NOT_ADDED.matcher(x.device()).matches()) {
            continue;
         }
         String category;
         if (GLITCH_WORDS.matcher(x.name()).find()) {
            category = category(x.name());
            if (!GLITCHY.contains(category)) {
               category = "glitch";
            }
         } else {
            Fx native_ = bitwig(x.device());
            category = native_ != null ? native_.category : category(x.name() + " " + x.device() + " " + x.category());
         }
         out.add(new Fx(x.name(), category, null, null, null, x.file(), x.device(), Source.PRESET, null));
      }
      presets = out;
      return out;
   }

   // ------------------------------------------------------------------ picking

   /** Where new devices may come from, and what to leave out. */
   record From(boolean bitwig, boolean plugins, boolean presets, boolean keepTone) {
   }

   /**
    * Picks an effect, preferring a category not used yet: from Bitwig's devices, plug-ins and presets as allowed,
    * each source weighted about evenly whatever its size. {@code glitch} asks for a glitch or stutter effect.
    */
   static Fx pick(Random rnd, From from, Set<String> used, boolean glitch) {
      return pick(rnd, from, used, glitch, null);
   }

   /** As above, only from these categories (null: any). */
   static Fx pick(Random rnd, From from, Set<String> used, boolean glitch, Set<String> allowed) {
      List<List<Fx>> sources = new ArrayList<>();
      if (from.bitwig()) {
         sources.add(glitch ? bitwigGlitches() : BITWIG);
      }
      if (from.plugins()) {
         sources.add(plugins());
      }
      if (from.presets()) {
         sources.add(presets());
      }
      List<List<Fx>> usable = new ArrayList<>();
      for (List<Fx> s : sources) {
         List<Fx> ok = new ArrayList<>();
         for (Fx f : s) {
            if (glitch != f.glitch() && !(glitch && f.source == Source.BITWIG)) {
               continue;
            }
            if (!glitch && from.keepTone() && f.tonal()) {
               continue;
            }
            if (!glitch && allowed != null && !allowed.contains(f.category)) {
               continue;
            }
            ok.add(f);
         }
         if (!ok.isEmpty()) {
            usable.add(ok);
         }
      }
      if (usable.isEmpty()) {
         return null;
      }
      Fx any = null;
      for (int attempt = 0; attempt < 12; attempt++) {
         List<Fx> s = usable.get(rnd.nextInt(usable.size()));
         Fx f = s.get(rnd.nextInt(s.size()));
         any = f;
         if (!used.contains(f.category)) {
            return f;
         }
      }
      return any;
   }

   /**
    * How much an effect changes a sound: 1 shapes it (EQ, dynamics, width), 2 colours it (filters, modulation, space),
    * 3 changes its character (distortion, pitch, resonators, glitch). Bitwig's devices are rated one by one; plug-ins
    * and presets by their category.
    */
   static int impact(Fx f) {
      switch (f.name) {
         case "Tilt", "EQ-2", "EQ-5", "EQ+", "Compressor", "Compressor+", "Dynamics", "Transient Control", "Focus",
            "Dual Pan" -> {
            return 1;
         }
         case "Comb", "Resonator Bank", "Sculpt", "Treemonster", "Bit-8", "Distortion", "Over", "Bend", "Ring-Mod",
            "Freq Shifter", "Freq Shifter+", "Pitch Shifter", "Amp" -> {
            return 3;
         }
         default -> {
         }
      }
      return switch (f.category) {
         case "eq", "dynamics", "space" -> 1;
         case "modulation", "filter", "reverb", "delay" -> 2;
         default -> 3;
      };
   }

   /**
    * An effect picked by how much it changes a sound: {@code weights[i]} is how likely an effect of impact i+1 is
    * (0: never). Each source (Bitwig's devices, plug-ins, presets) gets an even share; a category not used yet counts
    * double. {@code not} are names already tried.
    */
   static Fx pickByImpact(Random rnd, From from, Set<String> used, double[] weights, Set<String> not) {
      List<List<Fx>> sources = new ArrayList<>();
      if (from.bitwig()) {
         sources.add(BITWIG);
      }
      if (from.plugins()) {
         sources.add(plugins());
      }
      if (from.presets()) {
         sources.add(presets());
      }
      List<List<Fx>> usable = new ArrayList<>();
      List<double[]> odds = new ArrayList<>();
      for (List<Fx> src : sources) {
         List<Fx> ok = new ArrayList<>();
         List<Double> w = new ArrayList<>();
         for (Fx f : src) {
            if (f.glitch() || (from.keepTone() && f.tonal()) || not.contains(f.name)) {
               continue;
            }
            double x = weights[Math.max(0, Math.min(weights.length - 1, impact(f) - 1))];
            if (x <= 0) {
               continue;
            }
            ok.add(f);
            w.add(used.contains(f.category) ? x : 2 * x);
         }
         if (!ok.isEmpty()) {
            usable.add(ok);
            odds.add(w.stream().mapToDouble(Double::doubleValue).toArray());
         }
      }
      if (usable.isEmpty()) {
         return null;
      }
      int k = rnd.nextInt(usable.size());
      List<Fx> s = usable.get(k);
      double[] w = odds.get(k);
      double total = 0;
      for (double x : w) {
         total += x;
      }
      double r = rnd.nextDouble() * total;
      for (int i = 0; i < w.length; i++) {
         r -= w[i];
         if (r <= 0) {
            return s.get(i);
         }
      }
      return s.get(s.size() - 1);
   }

   /** An effect of the same category as a device being replaced (any category if none matches). */
   static Fx like(Random rnd, From from, String category, String not) {
      List<Fx> all = new ArrayList<>();
      if (from.bitwig()) {
         all.addAll(BITWIG);
      }
      if (from.plugins()) {
         all.addAll(plugins());
      }
      if (from.presets()) {
         all.addAll(presets());
      }
      List<Fx> same = new ArrayList<>();
      for (Fx f : all) {
         if (f.category.equals(category) && !f.name.equalsIgnoreCase(not) && !(from.keepTone() && f.tonal())) {
            same.add(f);
         }
      }
      if (same.isEmpty()) {
         return null;
      }
      return same.get(rnd.nextInt(same.size()));
   }

   /** Whether a plug-in with this name is one of the audio effects Bitwig has scanned. */
   static boolean isPluginEffect(String name) {
      if (name == null || name.isBlank()) {
         return false;
      }
      String n = name.trim().toLowerCase(Locale.ROOT);
      for (Fx f : plugins()) {
         if (f.name.toLowerCase(Locale.ROOT).equals(n)) {
            return true;
         }
      }
      return false;
   }
}
