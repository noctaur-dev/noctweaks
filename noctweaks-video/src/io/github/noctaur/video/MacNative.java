package io.github.noctaur.video;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SegmentAllocator;
import java.lang.foreign.StructLayout;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

/**
 * MacWindow's calls, through the Objective-C runtime with Java's foreign function API (no native code shipped).
 * Built for Java 25 (build.json release_overrides) and loaded by MacWindow by name; the constructor throws if
 * the runtime can't be reached.
 *
 * AppKit runs on the process's first thread, which isn't Bitwig's UI thread ("main" in Java), so each call is
 * queued to it with dispatch_async_f (an upcall into Java) and done there a moment later. The NSWindow is found
 * among [NSApp windows] by its size: Bitwig gives its NSWindows no title.
 */
final class MacNative implements MacWindow.Calls {
   private static final long NS_NORMAL_WINDOW_LEVEL = 0, NS_FLOATING_WINDOW_LEVEL = 3;
   private static final ValueLayout P = ValueLayout.ADDRESS, J = ValueLayout.JAVA_LONG;
   private static final StructLayout SIZE = MemoryLayout.structLayout(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE);
   private static final StructLayout RECT = MemoryLayout.structLayout(ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE,
      ValueLayout.JAVA_DOUBLE, ValueLayout.JAVA_DOUBLE);

   private static final ConcurrentLinkedQueue<Runnable> TASKS = new ConcurrentLinkedQueue<>();

   private final MethodHandle sel, msgP, msgL, msgPL, msgVL, msgVB, msgVSize, msgZ, msgD, msgRect, msgVP, dispatchAsync;
   private final MemorySegment nsApplication, mainQueue, runStub;
   // selectors are process-wide constants: looked up once
   private final MemorySegment sharedApplication, windows, orderedWindows, count, objectAtIndex, frame, backingScale, isVisible,
      setLevel, setHidesOnDeactivate, setContentAspectRatio, orderFront;

   MacNative() throws Throwable {
      Linker l = Linker.nativeLinker();
      SymbolLookup objc = SymbolLookup.libraryLookup("/usr/lib/libobjc.A.dylib", Arena.global());
      SymbolLookup sys = l.defaultLookup();
      MemorySegment send = objc.find("objc_msgSend").orElseThrow();
      MethodHandle getClass = l.downcallHandle(objc.find("objc_getClass").orElseThrow(), FunctionDescriptor.of(P, P));
      sel = l.downcallHandle(objc.find("sel_registerName").orElseThrow(), FunctionDescriptor.of(P, P));
      msgP = l.downcallHandle(send, FunctionDescriptor.of(P, P, P));
      msgL = l.downcallHandle(send, FunctionDescriptor.of(J, P, P));
      msgPL = l.downcallHandle(send, FunctionDescriptor.of(P, P, P, J));
      msgVL = l.downcallHandle(send, FunctionDescriptor.ofVoid(P, P, J));
      msgVB = l.downcallHandle(send, FunctionDescriptor.ofVoid(P, P, ValueLayout.JAVA_BOOLEAN));
      msgVSize = l.downcallHandle(send, FunctionDescriptor.ofVoid(P, P, SIZE));
      msgZ = l.downcallHandle(send, FunctionDescriptor.of(ValueLayout.JAVA_BOOLEAN, P, P));
      msgVP = l.downcallHandle(send, FunctionDescriptor.ofVoid(P, P, P));
      msgD = l.downcallHandle(send, FunctionDescriptor.of(ValueLayout.JAVA_DOUBLE, P, P));
      boolean arm = System.getProperty("os.arch", "").contains("aarch64");   // Intel returns a struct this big through objc_msgSend_stret
      msgRect = l.downcallHandle(arm ? send : objc.find("objc_msgSend_stret").orElseThrow(), FunctionDescriptor.of(RECT, P, P));
      mainQueue = sys.find("_dispatch_main_q").orElseThrow();   // dispatch_get_main_queue() is &_dispatch_main_q
      dispatchAsync = l.downcallHandle(sys.find("dispatch_async_f").orElseThrow(), FunctionDescriptor.ofVoid(P, P, P));
      runStub = l.upcallStub(MethodHandles.lookup().findStatic(MacNative.class, "runQueued",
         MethodType.methodType(void.class, MemorySegment.class)), FunctionDescriptor.ofVoid(P), Arena.global());

      try (Arena a = Arena.ofConfined()) {
         nsApplication = (MemorySegment) getClass.invokeExact(a.allocateFrom("NSApplication"));
      }
      sharedApplication = sel("sharedApplication");
      windows = sel("windows");
      orderedWindows = sel("orderedWindows");
      count = sel("count");
      objectAtIndex = sel("objectAtIndex:");
      frame = sel("frame");
      backingScale = sel("backingScaleFactor");
      isVisible = sel("isVisible");
      setLevel = sel("setLevel:");
      setHidesOnDeactivate = sel("setHidesOnDeactivate:");
      setContentAspectRatio = sel("setContentAspectRatio:");
      orderFront = sel("orderFront:");
   }

   private MemorySegment sel(String name) throws Throwable {
      try (Arena a = Arena.ofConfined()) {
         return (MemorySegment) sel.invokeExact(a.allocateFrom(name));
      }
   }

   /** Runs on AppKit's main thread (dispatch_async_f's work function): the queued calls, never throwing. */
   private static void runQueued(MemorySegment context) {
      Runnable r;
      while ((r = TASKS.poll()) != null) {
         try {
            r.run();
         } catch (Throwable t) {
            MacWindow.failed = true;
            Video.log("Video: macOS: queued window call", t);
         }
      }
   }

   /** A call that may throw, run on AppKit's thread. */
   private interface Call {
      void run(Arena a) throws Throwable;
   }

   private boolean queue(Call c) {
      Runnable r = () -> {
         try (Arena a = Arena.ofConfined()) {
            c.run(a);
         } catch (Throwable t) {
            throw new RuntimeException(t);
         }
      };
      TASKS.add(r);
      try {
         dispatchAsync.invokeExact(mainQueue, MemorySegment.NULL, runStub);
         return true;
      } catch (Throwable t) {
         TASKS.remove(r);
         Video.log("Video: macOS: queueing a window call", t);
         return false;
      }
   }

   /** [NSApplication sharedApplication], asked on AppKit's thread. */
   private MemorySegment app() throws Throwable {
      return (MemorySegment) msgP.invokeExact(nsApplication, sharedApplication);
   }

   private MemorySegment at(MemorySegment array, long i) throws Throwable {
      return (MemorySegment) msgPL.invokeExact(array, objectAtIndex, i);
   }

   private MemorySegment frameOf(Arena a, MemorySegment w) throws Throwable {
      return (MemorySegment) msgRect.invokeExact((SegmentAllocator) a, w, frame);
   }

   /**
    * The detached window's NSWindow, or NULL: the one whose size (frame x backing scale) is the detached window's,
    * preferring a visible one; a window just made isn't on screen yet, so a hidden one counts if exactly that size.
    */
   private MemorySegment find(Arena a) throws Throwable {
      long ew = MacWindow.expectW, eh = MacWindow.expectH;
      MemorySegment list = (MemorySegment) msgP.invokeExact(app(), windows);
      long n = (long) msgL.invokeExact(list, count);
      MemorySegment found = MemorySegment.NULL;
      for (long i = 0; i < n; i++) {
         MemorySegment w = at(list, i);
         boolean shown = (boolean) msgZ.invokeExact(w, isVisible);
         MemorySegment r = frameOf(a, w);
         double k = (double) msgD.invokeExact(w, backingScale);
         double fw = r.get(ValueLayout.JAVA_DOUBLE, 16) * k, fh = r.get(ValueLayout.JAVA_DOUBLE, 24) * k;
         if (Math.abs(fw - ew) <= 4 && Math.abs(fh - eh) <= (shown ? 80 : 4)) {
            if (shown) {
               return w;
            }
            if (found.address() == 0) {
               found = w;
            }
         }
      }
      return found;
   }

   @Override
   public boolean setPinned(boolean pinned) {
      return queue(a -> {
         MemorySegment w = find(a);
         if (w.address() == 0) {
            MacWindow.failed = true;
            Video.log("Video: macOS: the detached window wasn't found to pin", null);
            return;
         }
         msgVL.invokeExact(w, setLevel, pinned ? NS_FLOATING_WINDOW_LEVEL : NS_NORMAL_WINDOW_LEVEL);
         msgVB.invokeExact(w, setHidesOnDeactivate, pinned);
      });
   }

   @Override
   public boolean setAspect(double width, double height) {
      return queue(a -> {
         MemorySegment w = find(a);
         if (w.address() == 0) {
            MacWindow.aspectLost = true;   // not shown yet: the caller asks again
            return;
         }
         MemorySegment size = a.allocate(SIZE);
         size.set(ValueLayout.JAVA_DOUBLE, 0, width);
         size.set(ValueLayout.JAVA_DOUBLE, 8, height);
         msgVSize.invokeExact(w, setContentAspectRatio, size);
      });
   }

   @Override
   public boolean frontOrHide(Runnable hide, Consumer<Runnable> ui, Runnable otherwise) {
      return queue(a -> {
         MemorySegment w = find(a);
         if (w.address() == 0) {
            ui.accept(otherwise);
            return;
         }
         // the frontmost visible window that isn't a tooltip or a menu
         MemorySegment list = (MemorySegment) msgP.invokeExact(app(), orderedWindows);   // front to back
         long n = (long) msgL.invokeExact(list, count);
         MemorySegment front = MemorySegment.NULL;
         for (long i = 0; i < n && front.address() == 0; i++) {
            MemorySegment o = at(list, i);
            if ((boolean) msgZ.invokeExact(o, isVisible)) {
               MemorySegment r = frameOf(a, o);
               if (r.get(ValueLayout.JAVA_DOUBLE, 16) >= 100 && r.get(ValueLayout.JAVA_DOUBLE, 24) >= 100) {
                  front = o;
               }
            }
         }
         if (front.address() == w.address()) {
            ui.accept(hide);
         } else {
            msgVP.invokeExact(w, orderFront, MemorySegment.NULL);
         }
      });
   }
}
