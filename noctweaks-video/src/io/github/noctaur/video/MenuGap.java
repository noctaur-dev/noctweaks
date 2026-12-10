package io.github.noctaur.video;

import bitwig.obf.dns;   // a widget, as Bitwig types it
import bitwig.obf.dve;   // a widget
import com.bitwig.base.geom.MVg;   // a zoom step as a scale (4 = 1.0)
import com.bitwig.base.geom.tfK;   // a widget size

/** Empty room in a menu, under a title row (Bitwig's title row has 6 above its text and only 1 below). */
final class MenuGap extends dve {
   private static final int GAP = 5;   // at 100% zoom

   private MenuGap() {
   }

   static MenuGap create() {
      MenuGap g = new MenuGap();
      g.H_();
      return g;
   }

   private long gap() {
      try {
         return Math.round(GAP * MVg.cfM(bbz()));
      } catch (Throwable t) {
         return GAP;
      }
   }

   @Override
   public tfK mL_() {
      return new tfK(0, gap());
   }

   @Override
   public tfK iH_() {
      return new tfK(0, gap());
   }

   @Override
   public tfK nj_() {
      return new tfK(100000, gap());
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
