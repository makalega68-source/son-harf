import android.view.InputEvent;
import java.lang.reflect.Method;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;

/** Shell-only two-finger test gesture, invoked exclusively on the disposable emulator. */
public final class SiegePinch {
    private static Object manager;
    private static Method inject;
    private static final MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[2];
    private static final MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[2];
    private static long down;
    private static void send(int action, int count) throws Exception {
        MotionEvent event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, count,
            props, coords, 0, 0, 1, 1, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0);
        try {
            if (!Boolean.TRUE.equals(inject.invoke(manager, event, 2))) throw new IllegalStateException("Input injection failed");
        } finally { event.recycle(); }
    }
    public static void main(String[] args) throws Exception {
        // Same shell input API as Android's input command; do not target the shell UID
        // through Instrumentation.sendPointerSync, which is limited to its own app.
        Class<?> type = Class.forName("android.hardware.input.InputManagerGlobal");
        manager = type.getMethod("getInstance").invoke(null);
        inject = type.getMethod("injectInputEvent", InputEvent.class, int.class);
        for (int i = 0; i < 2; i++) {
            props[i] = new MotionEvent.PointerProperties(); props[i].id = i;
            props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
            coords[i] = new MotionEvent.PointerCoords(); coords[i].pressure = 1; coords[i].size = 1;
            coords[i].x = 490 + i * 100; coords[i].y = 1050;
        }
        down = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, 1);
        SystemClock.sleep(90);
        send(MotionEvent.ACTION_POINTER_DOWN | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2);
        SystemClock.sleep(90);
        for (int i = 1; i <= 24; i++) {
            coords[0].x = 490 - i * 10; coords[1].x = 590 + i * 10;
            send(MotionEvent.ACTION_MOVE, 2); SystemClock.sleep(45);
        }
        send(MotionEvent.ACTION_POINTER_UP | (1 << MotionEvent.ACTION_POINTER_INDEX_SHIFT), 2);
        send(MotionEvent.ACTION_UP, 1); System.out.println("PINCH_OK");
    }
}
