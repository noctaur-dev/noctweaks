package io.github.noctaur.mutation;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.util.Locale;

/**
 * What a short bounce sounds like, in a few numbers: how loud, how bright, how noisy, how fast it starts and dies
 * away, and its pitch. Read from a WAV file (16, 24 or 32-bit, or 32-bit float), mixed to mono.
 */
final class Hear {
   private Hear() {
   }

   /** The measurements of one sound. Levels in dB (full scale), times in ms, frequencies in Hz. */
   record Sound(double seconds, double peakDb, double rmsDb, double punchDb, double brightHz, double flatness,
         double attackMs, double decayMs, double pitchHz, boolean silent) {
      @Override
      public String toString() {
         if (silent) {
            return String.format(Locale.ROOT, "silent (%.1fs, peak %.1f dB)", seconds, peakDb);
         }
         return String.format(Locale.ROOT,
            "peak %.1f dB, loudness %.1f dB (average %.1f dB), brightness %.0f Hz, noise %.2f, attack %.0f ms, decay %.0f ms, pitch %s",
            peakDb, punchDb, rmsDb, brightHz, flatness, attackMs, decayMs, pitchHz > 0 ? String.format(Locale.ROOT, "%.1f Hz", pitchHz) : "none");
      }
   }

   static Sound listen(File wav) throws IOException {
      byte[] all = Files.readAllBytes(wav.toPath());
      ByteBuffer b = ByteBuffer.wrap(all).order(ByteOrder.LITTLE_ENDIAN);
      if (all.length < 44 || b.getInt(0) != 0x46464952 || b.getInt(8) != 0x45564157) {   // "RIFF", "WAVE"
         throw new IOException("not a WAV file: " + wav);
      }
      int format = 1, channels = 1, rate = 44100, bits = 16;
      int dataAt = -1, dataLen = 0;
      int p = 12;
      while (p + 8 <= all.length) {
         int id = b.getInt(p), len = b.getInt(p + 4);
         if (id == 0x20746d66) {   // "fmt "
            format = b.getShort(p + 8) & 0xffff;
            channels = b.getShort(p + 10) & 0xffff;
            rate = b.getInt(p + 12);
            bits = b.getShort(p + 22) & 0xffff;
            if (format == 0xfffe && len >= 26) {   // extensible: the real format is in the sub-format
               format = b.getShort(p + 32) & 0xffff;
            }
         } else if (id == 0x61746164) {   // "data"
            dataAt = p + 8;
            dataLen = Math.min(len < 0 ? Integer.MAX_VALUE : len, all.length - dataAt);
            break;
         }
         p += 8 + len + (len & 1);
      }
      if (dataAt < 0 || channels < 1) {
         throw new IOException("no audio in " + wav);
      }
      int bytes = bits / 8, frame = bytes * channels, n = dataLen / frame;
      float[] mono = new float[n];
      for (int i = 0; i < n; i++) {
         double sum = 0;
         for (int c = 0; c < channels; c++) {
            int at = dataAt + i * frame + c * bytes;
            double v;
            if (format == 3 && bits == 32) {
               v = b.getFloat(at);
            } else if (bits == 16) {
               v = b.getShort(at) / 32768.0;
            } else if (bits == 24) {
               int x = (all[at] & 0xff) | ((all[at + 1] & 0xff) << 8) | (all[at + 2] << 16);
               v = x / 8388608.0;
            } else if (bits == 32) {
               v = b.getInt(at) / 2147483648.0;
            } else {
               throw new IOException(bits + "-bit audio isn't read");
            }
            sum += v;
         }
         mono[i] = (float) (sum / channels);
      }
      return measure(mono, rate);
   }

   static Sound measure(float[] x, int rate) {
      double seconds = x.length / (double) rate;
      double peak = 0;
      for (float v : x) {
         peak = Math.max(peak, Math.abs(v));
      }
      double peakDb = db(peak);
      if (peak < 1e-4) {   // -80 dB
         return new Sound(seconds, peakDb, -120, -120, 0, 0, 0, 0, 0, true);
      }
      // the level every 5 ms
      int hop = Math.max(1, rate / 200);
      int frames = x.length / hop;
      double[] env = new double[frames];
      double loudest = 0;
      int loudestAt = 0;
      for (int f = 0; f < frames; f++) {
         double s = 0;
         for (int i = f * hop; i < (f + 1) * hop; i++) {
            s += x[i] * (double) x[i];
         }
         env[f] = Math.sqrt(s / hop);
         if (env[f] > loudest) {
            loudest = env[f];
            loudestAt = f;
         }
      }
      // the sound: from where it first passes -40 dB of its loudest to where it last does
      int first = 0, last = frames - 1;
      while (first < frames && env[first] < loudest * 0.01) {
         first++;
      }
      while (last > first && env[last] < loudest * 0.01) {
         last--;
      }
      int rise = first;
      while (rise < frames && env[rise] < loudest * 0.9) {
         rise++;
      }
      double attackMs = (rise - first) * 1000.0 * hop / rate;
      int fall = loudestAt;
      while (fall < frames && env[fall] > loudest * 0.0316) {   // -30 dB
         fall++;
      }
      double decayMs = (fall - loudestAt) * 1000.0 * hop / rate;
      double sum = 0;
      int count = 0;
      for (int f = first; f <= last; f++) {
         sum += env[f] * env[f];
         count++;
      }
      double rmsDb = db(Math.sqrt(sum / Math.max(1, count)));
      // how loud it sounds: the loudest 300 ms (a tail doesn't pull it down the way it pulls the average)
      int win = Math.max(1, 60);
      double best = 0, run = 0;
      for (int f = 0; f < frames; f++) {
         run += env[f] * env[f];
         if (f >= win) {
            run -= env[f - win] * env[f - win];
         }
         best = Math.max(best, run / Math.min(f + 1, win));
      }
      double punchDb = db(Math.sqrt(best));
      // brightness and noise from the spectrum, averaged over the sound
      int size = 2048;
      double[] re = new double[size], im = new double[size];
      double centroidSum = 0, weightSum = 0, flatSum = 0;
      int windows = 0;
      int from = first * hop, to = Math.min(x.length - size, last * hop);
      for (int s = from; s <= to && windows < 64; s += size / 2) {
         for (int i = 0; i < size; i++) {
            double w = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / (size - 1));
            re[i] = x[s + i] * w;
            im[i] = 0;
         }
         fft(re, im);
         double num = 0, den = 0, logSum = 0, linSum = 0;
         int bins = size / 2;
         for (int k = 1; k < bins; k++) {
            double mag = Math.hypot(re[k], im[k]);
            double hz = k * (double) rate / size;
            num += hz * mag;
            den += mag;
            logSum += Math.log(mag + 1e-12);
            linSum += mag;
         }
         if (den > 1e-9) {
            double c = num / den;
            centroidSum += c * den;   // louder windows count for more
            weightSum += den;
            flatSum += Math.exp(logSum / (bins - 1)) / (linSum / (bins - 1));
            windows++;
         }
      }
      double brightHz = weightSum > 0 ? centroidSum / weightSum : 0;
      double flatness = windows > 0 ? flatSum / windows : 0;
      double pitchHz = pitch(x, rate, Math.min(x.length - 1, (loudestAt + 4) * hop));
      return new Sound(seconds, peakDb, rmsDb, punchDb, brightHz, flatness, attackMs, decayMs, pitchHz, false);
   }

   /** The pitch around a point (autocorrelation, 30 Hz to 2 kHz), or 0 when there's none clear. */
   private static double pitch(float[] x, int rate, int at) {
      int n = Math.min(4096, x.length - at);
      if (n < 1024) {
         at = Math.max(0, x.length - 4096);
         n = Math.min(4096, x.length - at);
      }
      int minLag = rate / 2000, maxLag = Math.min(n / 2, rate / 30);
      double energy = 0;
      for (int i = 0; i < n; i++) {
         energy += x[at + i] * (double) x[at + i];
      }
      if (energy < 1e-9 || maxLag <= minLag) {
         return 0;
      }
      double[] r = new double[maxLag + 2];
      for (int lag = minLag; lag <= maxLag + 1; lag++) {
         double s = 0;
         for (int i = 0; i + lag < n; i++) {
            s += x[at + i] * (double) x[at + i + lag];
         }
         r[lag] = s / energy;
      }
      double best = 0;
      int bestLag = -1;
      for (int lag = minLag + 1; lag <= maxLag; lag++) {
         if (r[lag] > r[lag - 1] && r[lag] >= r[lag + 1] && r[lag] > best) {
            best = r[lag];
            bestLag = lag;
         }
      }
      if (bestLag < 0 || best < 0.3) {
         return 0;
      }
      // the first peak nearly as high as the best (so an octave below isn't picked)
      for (int lag = minLag + 1; lag < bestLag; lag++) {
         if (r[lag] > r[lag - 1] && r[lag] >= r[lag + 1] && r[lag] > best * 0.9) {
            bestLag = lag;
            break;
         }
      }
      double a = r[bestLag - 1], c = r[bestLag], d = r[bestLag + 1];
      double shift = (a - d) / (2 * (a - 2 * c + d));
      if (Double.isNaN(shift) || Math.abs(shift) > 1) {
         shift = 0;
      }
      return rate / (bestLag + shift);
   }

   private static double db(double v) {
      return v <= 1e-6 ? -120 : 20 * Math.log10(v);
   }

   /** In-place radix-2 FFT (size a power of two). */
   private static void fft(double[] re, double[] im) {
      int n = re.length;
      for (int i = 1, j = 0; i < n; i++) {
         int bit = n >> 1;
         for (; (j & bit) != 0; bit >>= 1) {
            j ^= bit;
         }
         j ^= bit;
         if (i < j) {
            double t = re[i];
            re[i] = re[j];
            re[j] = t;
            t = im[i];
            im[i] = im[j];
            im[j] = t;
         }
      }
      for (int len = 2; len <= n; len <<= 1) {
         double ang = -2 * Math.PI / len;
         double wr = Math.cos(ang), wi = Math.sin(ang);
         for (int i = 0; i < n; i += len) {
            double cr = 1, ci = 0;
            for (int k = 0; k < len / 2; k++) {
               int a = i + k, c = i + k + len / 2;
               double tr = re[c] * cr - im[c] * ci, ti = re[c] * ci + im[c] * cr;
               re[c] = re[a] - tr;
               im[c] = im[a] - ti;
               re[a] += tr;
               im[a] += ti;
               double nr = cr * wr - ci * wi;
               ci = cr * wi + ci * wr;
               cr = nr;
            }
         }
      }
   }
}
