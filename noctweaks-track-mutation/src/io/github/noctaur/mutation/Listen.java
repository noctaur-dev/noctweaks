package io.github.noctaur.mutation;

import bitwig.obf.Bz;    // a timebase (beats) for clip edits
import bitwig.obf.Fq;    // Bitwig's UI thread
import bitwig.obf.YvI;   // something on a timeline (a clip is one)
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
      Session s = Session.open(track, "Listen to Track");
      if (s == null) {
         Mutate.lastSummary = "Couldn't listen (see the log)";
         return;
      }
      s.hear("Listening to " + name, sound -> {
         s.close("Listen to Track (done)");
         String said = sound == null ? "couldn't listen to " + name : "heard " + name + ": " + sound;
         Mutation.log("Track mutation: " + said, null);
         Mutate.lastSummary = sound == null ? "Couldn't listen (see the log)" : "Heard: " + sound;
      });
   }

   /**
    * A track being listened to: the test note sits on it (far past the arrangement) until {@link #close}, so it can
    * be bounced as often as needed in between.
    */
   static final class Session {
      final g2L project;
      final xJo channel;
      private final VDz clips;
      private final g1d clip;
      private int count;

      private Session(g2L project, xJo channel, VDz clips, g1d clip) {
         this.project = project;
         this.channel = channel;
         this.clips = clips;
         this.clip = clip;
      }

      /** Puts the test note on the track (one undo step, named {@code step}); null if it can't be listened to. */
      static Session open(Object track, String step) {
         g2L project = Mutate.project(track);
         xJo channel = Mutate.channel(track);
         if (project == null || channel == null) {
            Mutation.log("Track mutation: listening: can't find the track's project or channel", null);
            return null;
         }
         String why = project.FXc();   // Bitwig's own reason it can't bounce now (recording, no project folder...)
         if (why != null) {
            Mutation.log("Track mutation: listening: Bitwig can't bounce now: " + why, null);
            return null;
         }
         VDz clips;
         try {
            clips = channel.HVx().iAj();
         } catch (Throwable t) {
            Mutation.log("Track mutation: listening: the track has no note clips", t);
            return null;
         }
         g1d clip = null;
         NocUndo edit = new NocUndo();
         boolean began = false;
         try {
            began = edit.cfM(project, step);
            // a clip from AT, LENGTH beats long, put on the track's timeline (FzB(start, length) alone only makes
            // one), then the note in it: channel 0, middle C
            clip = clips.FzB(AT, LENGTH, (Bz) project.EV().iAj());
            clip.MRY(n1.cfM(0.0, NOTE, VELOCITY), 0, KEY, (Bz) project.EV().x3t());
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
         return clip == null ? null : new Session(project, channel, clips, clip);
      }

      /**
       * Bounces the test note and hands what it sounds like to {@code then} (on Bitwig's UI thread), or null when it
       * couldn't (the reason is in the log). {@code label} is what Bitwig's progress note shows.
       */
      void hear(String label, Consumer<Hear.Sound> then) {
         if (busy) {
            Mutation.log("Track mutation: listening: a bounce is already running", null);
            then.accept(null);
            return;
         }
         String why = project.FXc();
         if (why != null) {
            Mutation.log("Track mutation: listening: Bitwig can't bounce now: " + why, null);
            then.accept(null);
            return;
         }
         File dir = folder();
         dir.mkdirs();
         File out = new File(dir, "listen-" + System.currentTimeMillis() + "-" + (++count));
         long started = System.currentTimeMillis();
         busy = true;
         boolean[] told = { false };
         Consumer<String> done = error -> {
            synchronized (told) {
               if (told[0]) {
                  return;
               }
               told[0] = true;
            }
            busy = false;
            Hear.Sound sound = null;
            File file = found(dir, out);
            if (error != null) {
               Mutation.log("Track mutation: listening: the bounce failed: " + error, null);
            } else if (file == null) {
               Mutation.log("Track mutation: listening: the bounce finished but left no file (" + out.getName() + ")", null);
            } else {
               try {
                  sound = Hear.listen(file);
                  Mutation.log(String.format(Locale.ROOT, "Track mutation: listening: bounced in %d ms: %s",
                     System.currentTimeMillis() - started, sound), null);
               } catch (Throwable t) {
                  Mutation.log("Track mutation: listening: couldn't read " + file, t);
               }
               try {   // the last bounce is kept (as last.wav), for looking into what was heard
                  File last = new File(dir, "last.wav");
                  last.delete();
                  if (!file.renameTo(last)) {
                     file.delete();
                  }
               } catch (Throwable ignored) {
               }
            }
            then.accept(sound);
         };
         try {
            Job job = new Job(project, channel, out, label, done);
            Yhp request = Yhp.lYc();
            request.MRY(gx3.MRY);                // before the fader: the track's sound, not its volume
            request.ERO().cfM(RN1.Hnt);          // 32-bit float
            request.ERO().cfM(false);            // offline, not in real time
            job.MRY(request);
            // in case Bitwig never says it's done (a dialog it asked and nobody answered...)
            new java.util.Timer(true).schedule(new java.util.TimerTask() {
               @Override
               public void run() {
                  Fq.cfM(() -> done.accept("no answer from Bitwig after 30 seconds"));
               }
            }, 30000);
         } catch (Throwable t) {
            Mutation.log("Track mutation: listening: couldn't start the bounce", t);
            done.accept(String.valueOf(t));
         }
      }

      /** Takes the test note off the track again (one undo step, named {@code step}), as Bitwig's Delete Clip does. */
      void close(String step) {
         NocUndo edit = new NocUndo();
         boolean began = false;
         try {
            began = edit.cfM(project, step);
            clips.cfM((YvI) clip, true);   // the timeline's own delete (a clip is a YvI; not the zZi callback)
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

      private final String label;

      Job(g2L project, xJo channel, File out, String label, Consumer<String> done) {
         super(project);
         this.done = done;
         this.label = label;
         B1W beats = project.EV().iAj();
         cfM(new WuK(channel, AT, AT + LENGTH, beats, out.getAbsolutePath(), true));
      }

      @Override
      public String cfM() {
         return label;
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
