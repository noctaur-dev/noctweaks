package io.github.noctaur.video;

import bitwig.obf.dqT;   // Bitwig's icon widget (the track icon above this one is one)
import bitwig.obf.ejt;   // a colour, as a widget takes it
import bitwig.obf.iok;   // a colour
import bitwig.obf.xJo;   // a track
import com.bitwig.base.geom.MVg;   // MVg.cfM(zoom): a widget's zoom step as a scale (4 = 1.0), as Bitwig scales its icons
import com.bitwig.base.geom.tfK;   // a widget size
import com.bitwig.graphics.SYo;

import java.lang.ref.WeakReference;

/**
 * A small film icon under an audio track's icon in its header, shown while one of the track's clips plays a
 * video's sound: the track is an AV track. Empty otherwise. Checked twice a second, repainted when it changes.
 * It is Bitwig's own icon widget showing the mod's av_track.svg, drawn like the track icons (15 x 15, a 1 px
 * line) in the track icon's colour, so it has their size, place and look at any zoom. Without the panel
 * framework's icon loading it falls back to a film frame drawn here, scaled as Bitwig scales its icons.
 */
final class AVIcon extends dqT {
   static final int W = 14, H = 11;   // the drawn fallback, at 100% zoom
   // as wide as the track icon above it (Bitwig's track icons are 15 x 15 at 100%): the column puts both at its
   // left edge, so the film, centred in this width, sits under the middle of the track icon
   private static final int ICON_W = 15;

   private static final iok FILM = iok.cfM(168, 168, 168);

   private final WeakReference<xJo> track;
   private boolean video;   // set by checkAll

   private AVIcon(xJo track) {
      this.track = new WeakReference<>(track);
   }

   private String icon;        // the av_track.svg's icon name; null: the drawn fallback
   private boolean coloured;   // the track icon's colour is set at the first paint (the theme is known by then)

   static AVIcon create(xJo track) {
      AVIcon i = new AVIcon(track);
      i.gfw();   // as Bitwig makes an icon widget (dqT.LzO): its setup, then a widget's
      i.H_();
      i.icon = VideoIcons.name(VideoIcons.AV_TRACK);
      if (i.icon != null) {
         i.UNj(i.icon);
      }
      i.video = Follow.trackHasVideo(track);   // known from the start: no popping in when a header is rebuilt
      synchronized (ALL) {
         ALL.put(i, Boolean.TRUE);
      }
      startWatching();
      if (!logged) {
         logged = true;
         Video.log("Video: AV icons added to audio track headers", null);
      }
      return i;
   }

   private static boolean logged;

   // every AV icon made (weakly: they go when Bitwig drops their header); checked twice a second on Bitwig's UI
   // thread, and repainted when their track gains or loses a video clip, so the header needn't be redrawn by hand
   private static final java.util.Map<AVIcon, Boolean> ALL = new java.util.WeakHashMap<>();
   private static Thread watcher;

   private static synchronized void startWatching() {
      if (watcher != null) {
         return;
      }
      watcher = new Thread(() -> {
         try {
            while (true) {
               Thread.sleep(500);
               bitwig.obf.dpN.TVZ().asyncExec(AVIcon::checkAll);
            }
         } catch (Throwable t) {   // never let an exception leave the thread
            Video.log("Video: AV icons", t);
         }
      }, "noctweaks-video-av-icons");
      watcher.setDaemon(true);
      watcher.start();
   }

   private static void checkAll() {
      java.util.List<AVIcon> icons;
      synchronized (ALL) {
         icons = new java.util.ArrayList<>(ALL.keySet());
      }
      for (AVIcon i : icons) {
         try {
            boolean v = Follow.trackHasVideo(i.track.get());
            if (v != i.video) {
               i.video = v;
               if (i.ZTl()) {
                  i.jbi();   // repaint
               }
            }
         } catch (Throwable t) {
            Video.log("Video: AV icon", t);
         }
      }
   }

   @Override
   public tfK mL_() {
      return tfK.cfM();   // no minimum: a short track hides it rather than growing
   }

   /** The zoom Bitwig draws icons at: 1 at 100%, 2 on a Retina display (dsq: MVg.cfM(bbz()) times its own 1). */
   private double scale() {
      try {
         double s = MVg.cfM(bbz());
         return s > 0 ? s : 1;
      } catch (Throwable t) {
         return 1;
      }
   }

   private tfK size() {
      double s = scale();
      return new tfK(Math.round(Math.max(W, ICON_W) * s), Math.round(H * s));
   }

   @Override
   public tfK iH_() {
      return icon != null ? super.iH_() : size();
   }

   @Override
   public tfK nj_() {
      return icon != null ? super.iH_() : size();
   }

   @Override
   public void cfM(SYo g) {
      try {
         if (!video) {
            return;
         }
         if (icon != null) {
            if (!coloured) {
               coloured = true;
               cfM((ejt) SQN("Medium Light Text"));   // the track icon's colour (bEo.E3)
            }
            super.cfM(g);
            return;
         }
         double s = scale();
         if (Sxo() >= Math.round(W * s) && yiX() >= Math.round(H * s)) {
            paintIcon(g, s);
         }
      } catch (Throwable t) {
         Video.log("Video: track icon", t);
      }
   }

   /** The fallback: a film frame (side strips, top and bottom), with nothing drawn where the picture is. */
   private void paintIcon(SYo g, double s) {
      double x = Math.floor((Sxo() - W * s) / 2.0), y = 0;
      g.qoU();
      g.nVd();
      g.MRY(x, y, 3 * s, H * s);                  // left strip
      g.MRY(x + (W - 3) * s, y, 3 * s, H * s);    // right strip
      g.MRY(x + 3 * s, y, (W - 6) * s, 1 * s);    // top
      g.MRY(x + 3 * s, y + (H - 1) * s, (W - 6) * s, 1 * s);   // bottom
      g.Hnt(FILM);
      g.wGc();
      g.ucQ();
   }
}
