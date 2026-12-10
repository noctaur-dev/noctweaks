package io.github.noctaur.video;

import java.util.function.Consumer;

/**
 * macOS only: what Bitwig's window has no call for, asked of the detached window's NSWindow (MacNative):
 * - its shape kept live while it is resized (setContentAspectRatio:);
 * - pinned in front of Bitwig without making the window again (setLevel: + setHidesOnDeactivate:);
 * - brought to the front without taking the keyboard from Bitwig's window (orderFront:).
 * MacNative uses Java's foreign function API, final in Java 22, so it is built for Java 25 (build.json) and loaded
 * by name here: the rest of the mod stays Java 21 and never refers to it. Each call returns false when it couldn't
 * be made (not macOS, or MacNative unavailable): the caller then does it Bitwig's way. If a call fails later, on
 * AppKit's thread, failed() turns true and the next ones go Bitwig's way too.
 */
final class MacWindow {
   private MacWindow() {
   }

   static final boolean MAC = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).contains("mac");

   /** What MacNative does. */
   interface Calls {
      boolean setPinned(boolean pinned);

      boolean setAspect(double width, double height);

      boolean frontOrHide(Runnable hide, Consumer<Runnable> ui, Runnable otherwise);
   }

   /** The detached window's size in Bitwig's pixels (its caller sets it each tick), to know its NSWindow by. */
   static volatile long expectW, expectH;
   static volatile boolean failed, aspectLost;

   private static Calls calls;
   private static boolean loaded;

   private static synchronized Calls calls() {
      if (!loaded) {
         loaded = true;
         if (MAC) {
            try {
               calls = (Calls) Class.forName("io.github.noctaur.video.MacNative").getDeclaredConstructor().newInstance();
            } catch (Throwable t) {
               Video.log("Video: macOS window calls unavailable", t);
            }
         }
      }
      return calls;
   }

   /** Whether a queued call has failed: Bitwig's way from now on. */
   static boolean failed() {
      return failed;
   }

   /** Whether the last shape didn't reach the window (then it should be given again); clears it. */
   static boolean takeAspectLost() {
      boolean l = aspectLost;
      aspectLost = false;
      return l;
   }

   /** Pinned: floats in front of Bitwig's windows and hides while another app is in front. False if not queued. */
   static boolean setPinned(boolean pinned) {
      Calls c = calls();
      return c != null && c.setPinned(pinned);
   }

   /** Keeps the window's content in this shape while it is resized. False if not queued. */
   static boolean setAspect(double width, double height) {
      Calls c = calls();
      return width > 0 && height > 0 && c != null && c.setAspect(width, height);
   }

   /**
    * The Toggle Video Window action: if the window is the frontmost of Bitwig's windows, hide it (runs `hide` on
    * Bitwig's thread through `ui`); else bring it to the front without taking the keyboard from Bitwig's window,
    * so the same shortcut works for the next press. If the window can't be found, runs `otherwise` through `ui`.
    * False if not queued.
    */
   static boolean frontOrHide(Runnable hide, Consumer<Runnable> ui, Runnable otherwise) {
      Calls c = calls();
      return c != null && c.frontOrHide(hide, ui, otherwise);
   }
}
