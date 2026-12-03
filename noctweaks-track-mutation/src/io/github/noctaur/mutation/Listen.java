package io.github.noctaur.mutation;

import bitwig.obf.Bz;    // a timebase (beats) for clip edits
import bitwig.obf.Fq;    // Bitwig's UI thread
import bitwig.obf.Ob;    // something on a timeline (a clip)
import bitwig.obf.RN1;   // a bounce's sample format
import bitwig.obf.VDz;   // a track's arranger note clips
import bitwig.obf.Yhp;   // a bounce request (where in the channel, the format, offline or real time)
import bitwig.obf.g1d;   // a note clip
import bitwig.obf.gx3;   // where in a channel a bounce is taken (pre FX, pre fader, post fader)
import bitwig.obf.B1W;   // a project's beat timebase
import bitwig.obf.DLy;   // a bounce job (Bitwig's base for bounce and Export Audio)
import bitwig.obf.SNO;   // what a bounce job does with the project afterwards
import bitwig.obf.WuK;   // one channel to one file, as Export Audio does it
import bitwig.obf.aLA;   // one part of a bounce job
import bitwig.obf.n1;    // a note (position, length, velocity)
import bitwig.obf.xJo;   // a channel

import com.bitwig.flt.document.core.iface.WSA;   // a track
import com.bitwig.flt.document.core.master.g2L;  // a project

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Listens to a track: puts a short middle-C note on it, far past the end of the arrangement, has Bitwig bounce the
 * track there (its own Export Audio job, offline, before the track's fader), reads the file and takes the note
 * away again. The bounce is Bitwig's own; nothing in its audio engine is changed.
 */
final class Listen {
   private Listen() {
   }

   /** Where the test note goes, in beats: far past anything in a normal arrangement. */
   static final double AT = 16384;
   /** The note: one beat of middle C at velocity 0.8; the bounce runs on for three beats more, for the tail. */
   static final double NOTE = 1.0, LENGTH = 4.0;
   static final int KEY = 60;
   static final double VELOCITY = 0.8;

   private static volatile boolean busy;

   /** The test from the Mutate Track menu: listens to the first selected track and reports what it heard. */
   static void probe(List<WSA> tracks) {
      if (tracks == null || tracks.isEmpty()) {
         return;
      }
      WSA track = tracks.get(0);
      String name = Mutate.name(track);
      Mutate.lastSummary = "Listening to " + name + "…";
      hear(track, sound -> {
         String said = sound == null ? "couldn't listen to " + name : "heard " + name + ": " + sound;
         Mutation.log("Track mutation: " + said, null);
         Mutate.lastSummary = sound == null ? "Couldn't listen (see the log)" : "Heard: " + sound;
      });
   }

   /**
    * Bounces a track's middle C and hands what it sounds like to {@code then} (on Bitwig's UI thread), or null when
    * it couldn't (the reason is in the log).
    */
   static void hear(Object track, Consumer<Hear.Sound> then) {
      if (busy) {
         Mutation.log("Track mutation: already listening", null);
         then.accept(null);
         return;
      }
      g2L project = Mutate.project(track);
      xJo channel = Mutate.channel(track);
      if (project == null || channel == null) {
         Mutation.log("Track mutation: listening: can't find the track's project or channel", null);
         then.accept(null);
         return;
      }
      String why = project.FXc();   // Bitwig's own reason it can't bounce now (recording, no project folder...)
      if (why != null) {
         Mutation.log("Track mutation: listening: Bitwig can't bounce now: " + why, null);
         then.accept(null);
         return;
      }
      VDz clips;
      try {
         clips = channel.HVx().iAj();
      } catch (Throwable t) {
         Mutation.log("Track mutation: listening: the track has no note clips", t);
         then.accept(null);
         return;
      }
      Bz beats = (Bz) project.EV().iAj();
      g1d clip = null;
      NocUndo edit = new NocUndo();
      boolean began = false;
      try {
         began = edit.cfM(project, "Listen to Track");
         clip = clips.FzB(AT, AT + LENGTH);
         clip.MRY(n1.cfM(0.0, NOTE, VELOCITY), 0, KEY, beats);   // channel 0, middle C
      } catch (Throwable t) {
         Mutation.log("Track mutation: listening: couldn't put the test note on the track", t);
      } finally {
         if (began) {
            try {
               edit.MRY();
            } catch (Throwable t) {
               Mutation.log("Track mutation: listening: couldn't finish the undo step", t);
            }
         }
      }
      if (clip == null) {
         then.accept(null);
         return;
      }
      final g1d placed = clip;
      File dir = folder();
      dir.mkdirs();
      File out = new File(dir, "listen-" + System.currentTimeMillis() + ".wav");
      long started = System.currentTimeMillis();
      busy = true;
      Consumer<String> done = error -> {
         busy = false;
         remove(project, clips, placed);
         Hear.Sound sound = null;
         File file = found(dir, out);
         if (error != null) {
            Mutation.log("Track mutation: listening: the bounce failed: " + error, null);
         } else if (file == null) {
            Mutation.log("Track mutation: listening: the bounce finished but left no file (" + out.getName() + ")", null);
         } else {
            try {
               sound = Hear.listen(file);
               Mutation.log(String.format(Locale.ROOT, "Track mutation: listening: bounced %s in %d ms (%d KB)", file.getName(),
                  System.currentTimeMillis() - started, file.length() / 1024), null);
            } catch (Throwable t) {
               Mutation.log("Track mutation: listening: couldn't read " + file, t);
            }
            if (!Mutation.flag("listen-keep-files", false)) {
               file.delete();
            }
         }
         then.accept(sound);
      };
      try {
         Job job = new Job(project, channel, out, done);
         Yhp request = Yhp.lYc();
         request.MRY(gx3.MRY);                // before the fader: the track's sound, not its volume
         request.ERO().cfM(RN1.Hnt);          // 32-bit float
         request.ERO().cfM(false);            // offline, not in real time
         job.MRY(request);
         Mutation.log("Track mutation: listening to " + Mutate.name(track) + " (bounce of middle C at beat " + (long) AT + ")", null);
      } catch (Throwable t) {
         Mutation.log("Track mutation: listening: couldn't start the bounce", t);
         done.accept(String.valueOf(t));
      }
   }

   /** Takes the test clip off the track again. */
   private static void remove(g2L project, VDz clips, g1d clip) {
      NocUndo edit = new NocUndo();
      boolean began = false;
      try {
         began = edit.cfM(project, "Listen to Track (done)");
         clips.MRY((Ob) clip);
      } catch (Throwable t) {
         Mutation.log("Track mutation: listening: couldn't take the test note away again (it's at beat " + (long) AT + ")", t);
      } finally {
         if (began) {
            try {
               edit.MRY();
            } catch (Throwable t) {
               Mutation.log("Track mutation: listening: couldn't finish the undo step", t);
            }
         }
      }
   }

   /** The bounced file: as asked for, or with what Bitwig added to the name. */
   private static File found(File dir, File asked) {
      if (asked.isFile()) {
         return asked;
      }
      String stem = asked.getName().replaceFirst("\\.wav$", "");
      File[] all = dir.listFiles((d, n) -> n.startsWith(stem));
      if (all == null || all.length == 0) {
         return null;
      }
      File newest = all[0];
      for (File f : all) {
         if (f.lastModified() > newest.lastModified()) {
            newest = f;
         }
      }
      return newest;
   }

   static File folder() {
      String base = System.getenv("LOCALAPPDATA");
      File root = base == null ? new File(System.getProperty("user.home"), ".noctweaks") : new File(base, "NocTweaks");
      return new File(new File(root, "Track Mutation"), "Listening");
   }

   /**
    * A bounce of one channel to a file, as Bitwig's Export Audio job (kd) makes it, without its "show the folder"
    * step, and telling us when it's done.
    */
   private static final class Job extends DLy {
      private final Consumer<String> done;
      private volatile boolean told;

      Job(g2L project, xJo channel, File out, Consumer<String> done) {
         super(project);
         this.done = done;
         B1W beats = project.EV().iAj();
         cfM(new WuK(channel, AT, AT + LENGTH, beats, out.getAbsolutePath(), true));
      }

      @Override
      public String cfM() {
         return "Listening to the track";
      }

      @Override
      public void cfM(Yhp request) {
         List<Object> channels = new ArrayList<>();
         for (Object a : TMF()) {
            channels.add(((aLA) a).TMF());
         }
         request.MRY(channels);
      }

      @Override
      public SNO MRY() {
         return SNO.cfM;
      }

      @Override
      public void Hnt() {
         // nothing to put in the project: the file is all we want
      }

      @Override
      public boolean TtY() {
         return true;
      }

      @Override
      public void cfM(boolean ok, String error) {
         try {
            super.cfM(ok, error);
         } catch (Throwable t) {
            Mutation.log("Track mutation: listening: after the bounce", t);
         }
         if (told) {
            return;
         }
         told = true;
         String why = ok ? null : (error == null || error.isEmpty() ? "no reason given" : error);
         Fq.cfM(() -> {
            try {
               done.accept(why);
            } catch (Throwable t) {
               Mutation.log("Track mutation: listening: reading the bounce", t);
            }
         });
      }
   }
}
