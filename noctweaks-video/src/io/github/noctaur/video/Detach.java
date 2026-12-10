package io.github.noctaur.video;

import bitwig.obf.dAd;   // a button
import bitwig.obf.dWb;   // a row or column of widgets
import bitwig.obf.dns;   // a widget, as Bitwig types it
import bitwig.obf.dve;   // a widget
import bitwig.obf.dwh;   // a window
import bitwig.obf.egd;   // a window header's padding: left, right, top, bottom
import bitwig.obf.Sxr;   // a fixed width rule
import com.bitwig.base.geom.IBe;   // an orientation (cfM: horizontal, MRY: vertical)
import com.bitwig.base.geom.tfK;   // a widget size

import java.util.ArrayList;
import java.util.List;

/**
 * The detached video: a Bitwig window of its own (as Bitwig's controller display windows are: dwh.XBs(),
 * FzB(content), UNj(title), t_(shown)) showing the same picture as the panel, to put anywhere on screen. Pinned,
 * it belongs to Bitwig's main window (MRY(owner)), so it stays in front of it while you work elsewhere in
 * Bitwig; unpinned it's an ordinary window. The panel and the window share their decoder.
 *
 * The window's header is built as Bitwig's own pinnable windows build theirs (aRg, a dialog in its own window):
 * the header padding of Bitwig's dialog windows (aDo.kv_), and the pin as a toggle at the right of the header
 * (pin.svg, "Borderless", 37 wide). The picture fills the rest, and after a resize the window's height follows
 * the video's shape, so there are no black bars; on macOS the system keeps the shape live while resizing and
 * pins the window in place (MacWindow). Its title is the name of the clip whose video it shows.
 */
final class Detach {
   private Detach() {
   }

   private static VideoWindow window;
   private static dwh owner;
   private static boolean pinned = true;
   private static final List<dAd> detachButtons = new ArrayList<>();
   private static dAd pinButton;

   /** The panel's content: a thin bar with the Detach button, then the picture. */
   static dve panelContent() {
      dAd detach = button(label(), () -> toggle(null));
      detachButtons.add(detach);
      VideoPanel picture = VideoPanel.create();
      picture.onTick(() -> {
         syncLabels();
         if (picture.aspect() > 0) {
            lastAspect = picture.aspect();
         }
         lastZoom = picture.zoom();
      });
      return column(bar(detach), picture);
   }

   static boolean isOpen() {
      try {
         return window != null && window.uev();
      } catch (Throwable t) {
         return false;
      }
   }

   private static String label() {
      return isOpen() ? "Attach" : "Detach";
   }

   static void toggle(dve from) {
      try {
         if (isOpen()) {
            window.t_(false);
         } else {
            open(from);
         }
      } catch (Throwable t) {
         Video.log("Video: detaching", t);
      }
      syncLabels();
   }

   private static void open(dve from) {
      if (owner == null && from != null) {   // opened from a menu: the window that menu belongs to
         try {
            if (from.ZTl() && from.jg_() instanceof dwh w) {
               owner = w;
            }
         } catch (Throwable t) {
            Video.log("Video: finding Bitwig's window", t);
         }
      }
      if (owner == null) {
         for (dAd b : detachButtons) {   // Bitwig's main window: the one the panel is in
            Object win = b.ZTl() ? b.jg_() : null;
            if (win instanceof dwh w) {
               owner = w;
               break;
            }
            if (win != null) {
               Video.log("Video: the panel's window is a " + win.getClass().getName() + ", not a dwh", null);
            }
         }
      }
      if (window != null) {
         try {   // shown again, as it was left
            window.t_(true);
            window.afterShown();
            return;
         } catch (Throwable t) {
            window = null;   // gone (closed by the window's own button): a new one
         }
      }
      VideoWindow w = VideoWindow.make();
      VideoPanel picture = VideoPanel.create();
      picture.onTick(() -> w.keepAspect(picture));
      w.FzB(picture);
      w.UNj(w.title());
      w.startSize(lastAspect);
      w.qm(e -> {   // its close button (or Windows' Close window): put away, as Attach does
         try {
            w.t_(false);
         } catch (Throwable t) {
            Video.log("Video: closing the detached window", t);
         }
         syncLabels();
      });
      if (pinned && owner != null && !macLevels()) {
         w.MRY(owner);
      }
      w.t_(true);
      window = w;
      w.afterShown();
   }

   /**
    * The Toggle Video Window action: closed, it opens the detached window; open but behind another of Bitwig's
    * windows, it brings it to the front; in front, it closes it (back in the panel, as Attach does).
    */
   static void toggleWindow() {
      try {
         if (!isOpen()) {
            open(null);
         } else if (!(MacWindow.MAC && MacWindow.frontOrHide(Detach::hideWindow, r -> bitwig.obf.dpN.TVZ().asyncExec(r), Detach::raiseWindow))) {
            hideWindow();   // elsewhere: a shortcut reaches it only from Bitwig's own window, so the window is closed
         }
      } catch (Throwable t) {
         Video.log("Video: toggling the window", t);
      }
      syncLabels();
   }

   private static void raiseWindow() {   // Bitwig's own "to the front" (dwh.ju_: activate, then bring to front)
      try {
         if (isOpen()) {
            window.ju_();
         }
      } catch (Throwable t) {
         Video.log("Video: bringing the window to the front", t);
      }
   }

   private static void hideWindow() {
      try {
         if (isOpen()) {
            window.t_(false);
         }
      } catch (Throwable t) {
         Video.log("Video: hiding the window", t);
      }
      syncLabels();
   }

   private static boolean macFailed;
   private static volatile double lastAspect;      // the panel's video shape, for the window's first size
   private static volatile double lastZoom = 1;    // the panel's zoom: a window not yet on screen has none of its own

   /** On macOS pinning is the window's level (MacWindow), changed in place; elsewhere Bitwig's owner window. */
   private static boolean macLevels() {
      return MacWindow.MAC && !macFailed && !MacWindow.failed();
   }

   private static void togglePin() {
      pinned = !pinned;
      try {
         if (window != null && !(macLevels() && isOpen() && MacWindow.setPinned(pinned))) {
            // Bitwig's way: a window owned by Bitwig's stays in front of it, but the window must be made again
            if (macLevels()) {
               macFailed = true;
            }
            boolean shown = isOpen();
            window.t_(false);
            window.MRY(pinned ? owner : null);
            if (shown) {
               window.t_(true);
            }
         }
         if (pinButton != null) {
            pinButton.uWE(pinned);   // lit while pinned
         }
      } catch (Throwable t) {
         Video.log("Video: pinning", t);
      }
   }

   /** The panel's button says Attach while the window is open (closing it with its own button counts too). */
   private static String shownLabel;

   static void syncLabels() {
      String l = label();
      if (l.equals(shownLabel)) {
         return;
      }
      shownLabel = l;
      for (dAd b : detachButtons) {
         try {
            b.IwV(l);
         } catch (Throwable t) {
            Video.log("Video: detach button", t);
         }
      }
   }

   // ---------- the window ----------

   /** The detached window: Bitwig's plain window (dwh) with a dialog window's header and a pin in it. */
   static final class VideoWindow extends dwh {
      /** As dwh.XBs() makes a window (its setup is protected: only a subclass may call it). */
      static VideoWindow make() {
         VideoWindow w = new VideoWindow();
         w.uGW();
         w.H_();
         return w;
      }

      /**
       * The picture's box when the window first opens, at 100% zoom: the decoder's 960 x 540 box (VideoPanel)
       * made 1.25 times larger, so a wide video opens about 1200 wide and an upright one 675 high.
       */
      private static final int START_W = 1200, START_H = 675;
      private double startAspect;
      private boolean opened;

      void startSize(double aspect) {
         startAspect = aspect > 0 ? aspect : 16.0 / 9;
      }

      /**
       * The size it opens at (dwh: a size it was given, else its content's; Bitwig then fits it to the screen):
       * the picture in the video's shape within 1200 x 675 (at 100% zoom), and the header (about 34; the snap
       * after opening makes it exact). Without this the picture's own size makes it nearly as large as the screen.
       */
      @Override
      public tfK gIY() {
         if (startAspect > 0 && !opened) {   // until it is first on screen; then the size it has
            double k = 1;
            try {
               k = com.bitwig.base.geom.MVg.cfM(bbz());   // in pixels: 2 per unit on a Retina display
            } catch (Throwable ignored) {
            }
            k = Math.max(k, lastZoom);   // not on a screen yet, the window may not know it
            double pw = Math.min(START_W, START_H * startAspect), ph = pw / startAspect;   // the video's shape, in the box
            return new tfK(Math.round(pw * k), Math.round((ph + 34) * k));
         }
         return super.gIY();
      }

      /** The header padding of Bitwig's dialog windows (aDo.kv_): the header gets their height. */
      @Override
      public egd kv_() {
         return egd.cfM(6, 6, 3, 3);
      }

      /** The header's right end: the pin, as Bitwig's pinnable windows add theirs (aRg). */
      @Override
      public void MRY(dWb right) {
         super.MRY(right);
         try {
            dAd pin = dAd.gG();
            pin.a_(new Sxr(37));
            pin.TMF("pin.svg");
            pin.iHb("Borderless");
            pin.z3I("Pin this window - keep it in front of Bitwig");
            pin.Hnt(() -> {
               try {
                  togglePin();
               } catch (Throwable t) {
                  Video.log("Video: pin", t);
               }
            });
            pin.uWE(pinned);
            right.cfM(pin, 0f);
            pinButton = pin;
         } catch (Throwable t) {
            Video.log("Video: the window's pin", t);
         }
      }

      private long seenW = -1, seenH = -1;
      private double shownAspect;      // the shape the window was last fitted to
      private double boxW, boxH;       // the picture box the user last chose (or it opened with)
      private boolean fitted;          // the last size change was ours (a new video's shape)
      private int still;
      private String shownTitle;
      private double shapeW, shapeH;   // the shape last given to macOS

      /** The title: the name of the clip whose video it shows (as the panel follows the playhead). */
      String title() {
         String n = Follow.shownClipName();
         return n == null || n.isBlank() ? "Video" : n;
      }

      /** Each time the window is shown (macOS makes it anew): pinned in place, and its shape kept live. */
      void afterShown() {
         opened = true;
         try {
            MacWindow.expectW = Sxo();
            MacWindow.expectH = yiX();
         } catch (Throwable ignored) {
         }
         if (macLevels() && !MacWindow.setPinned(pinned) && pinned && owner != null) {
            macFailed = true;   // Bitwig's way from now on
            try {
               t_(false);
               MRY(owner);
               t_(true);
            } catch (Throwable t) {
               Video.log("Video: pinning", t);
            }
         }
         shapeW = shapeH = 0;
      }

      /**
       * Called with each repaint of the picture (about 30 a second). Once the window's size has stayed the same
       * for a moment (a resize has ended), its height is set so the picture has the video's shape.
       */
      void keepAspect(VideoPanel picture) {
         try {
            String t = title();
            if (!t.equals(shownTitle)) {
               shownTitle = t;
               UNj(t);
            }
            double a = picture.aspect();
            long w = Sxo(), h = yiX(), pw = picture.Sxo(), ph = picture.yiX();
            MacWindow.expectW = w;
            MacWindow.expectH = h;
            if (!(a > 0) || pw < 16 || ph < 16) {
               return;
            }
            if (MacWindow.MAC && MacWindow.takeAspectLost()) {
               shapeW = shapeH = 0;
            }
            if (MacWindow.MAC) {   // live, while resizing: the whole window in the shape it has with this picture
               double sw = pw, sh = pw / a + (h - ph);
               if (Math.abs(sw / sh - (shapeW > 0 ? shapeW / shapeH : 0)) > 1e-4 && MacWindow.setAspect(sw, sh)) {
                  shapeW = sw;
                  shapeH = sh;
               }
            }
            if (shownAspect > 0 && Math.abs(a - shownAspect) > 0.005) {
               // another video's shape: the picture in it, as large as fits the box the user last chose
               double bw = boxW > 0 ? boxW : pw, bh = boxH > 0 ? boxH : ph;
               double nw = Math.min(bw, bh * a), nhp = nw / a;
               long w2 = Math.round(w - pw + nw), h2 = Math.round(h - ph + nhp);
               shownAspect = a;
               FzB(w2, h2);
               cfM(false, true);
               fitted = true;
               seenW = w2;
               seenH = h2;
               still = 0;
               return;
            }
            shownAspect = a;
            if (w != seenW || h != seenH) {
               seenW = w;
               seenH = h;
               still = 0;
               return;
            }
            if (++still != 8) {   // about a quarter of a second after the last change, once
               return;
            }
            long want = Math.round(pw / a);
            if (fitted) {
               fitted = false;   // settled after our own fitting: not the user's box
            } else {
               boxW = pw;        // opened, or resized by the user: the box later videos are fitted into
               boxH = want;
            }
            if (Math.abs(want - ph) <= 1) {
               return;
            }
            FzB(w, h - ph + want);         // the window widget's size
            cfM(false, true);   // and the window's, as Bitwig sends a resize to the system (dwh: bounds -> handle)
         } catch (Throwable t) {
            Video.log("Video: keeping the window's shape", t);
         }
      }
   }

   // ---------- widgets ----------

   private static dAd button(String text, Runnable click) {
      dAd b = dAd.gG();
      b.IwV(text);
      b.Hnt(() -> {
         try {
            click.run();
         } catch (Throwable t) {
            Video.log("Video: button", t);
         }
      });
      return b;
   }

   /** A bar with the buttons at its right end. */
   private static dve bar(dve... buttons) {
      dWb row = dWb.Hnt(IBe.cfM);
      row.cfM(Space.create(), 1f);   // the box shares spare room by these weights: the space takes it all
      for (dve b : buttons) {
         row.cfM(b, 0f);            // each button stays its own size
      }
      return row;
   }

   /** The bar above the picture, which takes the rest of the space. */
   private static dve column(dve bar, dve picture) {
      dWb col = dWb.Hnt(IBe.MRY);
      col.cfM(bar, 0f);              // the bar stays one button high
      col.cfM(picture, 1f);          // the picture takes the rest
      return col;
   }

   /** Empty space that stretches. */
   static final class Space extends dve {
      static Space create() {
         Space s = new Space();
         s.H_();
         return s;
      }

      @Override
      public tfK mL_() {
         return tfK.cfM();
      }

      @Override
      public tfK iH_() {
         return tfK.cfM();
      }

      @Override
      public tfK nj_() {
         return new tfK(100000, 0);   // stretches across, never down
      }

      @Override
      public dve MJ() {
         return this;
      }

      @Override
      public dns UZr() {
         return this;
      }
   }
}
