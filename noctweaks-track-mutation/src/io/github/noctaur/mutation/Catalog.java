package io.github.noctaur.mutation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Bitwig's own note effects. Their IDs come from the presets on this computer (each preset's header names its
 * device and ID), with a couple known here for when none of their presets is installed. So a later Bitwig's new
 * note effects are picked up once a preset of theirs is.
 */
final class Catalog {
   private Catalog() {
   }

   record Dev(UUID uuid, String name, int tier) {
      @Override
      public String toString() {
         return name + " [note effect]";
      }
   }

   /**
    * How far a note effect goes: 1 gentle (timing, velocity, length), 2 more (strums, repeats, bouncing notes), 3 a
    * new part (arpeggios, chords from single notes). Others (routing, filters, MIDI, latches) aren't added.
    */
   private static final Pattern TIER1 = Pattern.compile("(?i)^$");   // none: the gentle ones (velocity, timing) are barely heard
   private static final Pattern TIER2 = Pattern.compile("(?i)^(strum|note repeats|note echo|echo|ricochet|dribble)$");
   private static final Pattern TIER3 = Pattern.compile("(?i)^(arpeggiator|multi-?note|harmonize)$");
   /** Note effects that change which notes play (left out when the mutation keeps the tone). */
   private static final Pattern TONAL = Pattern.compile("(?i)harmonize|transpose|micro-?pitch|multi-?note");

   /** Known here, for when no preset of them is installed. */
   private static final Map<String, String> KNOWN = Map.of(
      "Ricochet", "0645879b-efea-4bbe-8e41-9a176247b808");

   static int tier(String name) {
      return TIER1.matcher(name).find() ? 1 : TIER2.matcher(name).find() ? 2 : TIER3.matcher(name).find() ? 3 : 0;
   }

   static List<Dev> noteEffects() {
      Map<String, Dev> out = new LinkedHashMap<>();
      for (Map.Entry<String, String> e : KNOWN.entrySet()) {
         if (tier(e.getKey()) > 0) {
            out.put(e.getKey().toLowerCase(Locale.ROOT), new Dev(UUID.fromString(e.getValue()), e.getKey(), tier(e.getKey())));
         }
      }
      for (Library.Device d : Library.devices("note_to_note")) {
         int t = tier(d.name());
         if (t > 0) {
            out.put(d.name().toLowerCase(Locale.ROOT), new Dev(d.id(), d.name(), t));
         }
      }
      return new ArrayList<>(out.values());
   }

   static boolean tonal(Dev d) {
      return TONAL.matcher(d.name()).find();
   }

   /** A note effect for this amount (tier 1 at Light, up to 3 at Strong and Wild), or null. */
   static Dev pick(Random rnd, int maxTier, boolean keepTone) {
      List<Dev> ok = new ArrayList<>();
      for (Dev d : noteEffects()) {
         if (d.tier() <= maxTier && !(keepTone && tonal(d))) {
            ok.add(d);
         }
      }
      return ok.isEmpty() ? null : ok.get(rnd.nextInt(ok.size()));
   }

   static Dev named(String name) {
      for (Dev d : noteEffects()) {
         if (d.name().equalsIgnoreCase(name)) {
            return d;
         }
      }
      return null;
   }
}
