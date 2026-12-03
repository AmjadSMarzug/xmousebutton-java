package io.github.amjadsmarzug.xmousebutton.platform.linux;

import com.sun.jna.Memory;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;
import io.github.amjadsmarzug.xmousebutton.model.ButtonEvent;
import io.github.amjadsmarzug.xmousebutton.model.KeyCombo;
import io.github.amjadsmarzug.xmousebutton.model.MouseButton;
import io.github.amjadsmarzug.xmousebutton.model.WindowInfo;
import io.github.amjadsmarzug.xmousebutton.platform.Platform;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static io.github.amjadsmarzug.xmousebutton.platform.linux.LinuxConstants.*;

/**
 * Linux backend using evdev and uinput.
 *
 * <p>Every physical mouse is grabbed, so the desktop only sees the events this program lets
 * through, plus its own output on a virtual mouse. Events are handled in packets, up to each
 * SYN_REPORT, so a remapped wheel notch also drops its hi-res twin.
 *
 * <p>Limits: there is no window information, so per-application profiles never match here and
 * only [default] applies. Per-profile pointer speed is ignored. Text is typed as US-layout keys,
 * so characters outside ASCII are skipped.
 */
public final class LinuxPlatform implements Platform {

    private static final int[] BUTTON_CODES = {BTN_LEFT, BTN_RIGHT, BTN_MIDDLE, BTN_SIDE, BTN_EXTRA};
    private static final int[] MOUSE_KEYS = {BTN_LEFT, BTN_RIGHT, BTN_MIDDLE, BTN_SIDE, BTN_EXTRA};
    private static final int[] MOUSE_RELS = {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12};

    private final List<Grab> grabs = new ArrayList<>();
    private volatile Predicate<ButtonEvent> handler;
    private volatile boolean running;
    private UinputDevice mouse;
    private UinputDevice keyboard;
    private boolean warnedUnmapped;

    private static final class Grab {
        final String node;
        final int fd;

        Grab(String node, int fd) {
            this.node = node;
            this.fd = fd;
        }
    }

    @Override
    public String name() {
        return "linux (evdev + uinput)";
    }

    @Override
    public boolean supportsMouseHook() {
        return true;
    }

    @Override
    public synchronized void startMouseHook(Predicate<ButtonEvent> handler) throws IOException {
        this.handler = handler;
        List<String> nodes = DeviceScanner.findMice();
        if (nodes.isEmpty()) {
            throw new IOException("no mouse found in /proc/bus/input/devices");
        }
        mouse = UinputDevice.create("XMouseButton virtual mouse", MOUSE_KEYS, MOUSE_RELS);
        keyboard = UinputDevice.create("XMouseButton virtual keyboard", allKeyCodes(), new int[0]);

        try {
            for (String node : nodes) {
                int fd = LibC.INSTANCE.open(node, O_RDONLY);
                if (fd < 0) {
                    throw UinputDevice.accessError(node, errno());
                }
                Grab grab = new Grab(node, fd);
                grabs.add(grab);
                if (LibC.INSTANCE.ioctl(fd, new NativeLong(EVIOCGRAB), 1) < 0) {
                    throw new IOException("could not grab " + node + ", errno " + errno()
                            + ". Another program may be using it.");
                }
            }
        } catch (IOException e) {
            stopMouseHook();
            throw e;
        }

        running = true;
        for (Grab grab : grabs) {
            Thread thread = new Thread(() -> readLoop(grab), "xmousebutton-" + grab.node);
            thread.setDaemon(true);
            thread.start();
        }
    }

    private static int[] allKeyCodes() {
        int[] codes = new int[255];
        for (int i = 0; i < codes.length; i++) {
            codes[i] = i + 1;
        }
        return codes;
    }

    private static int errno() {
        return com.sun.jna.Native.getLastError();
    }

    private void readLoop(Grab grab) {
        Memory buffer = new Memory(INPUT_EVENT_SIZE * 64);
        List<InputEvent> packet = new ArrayList<>();
        while (running) {
            NativeLong got = LibC.INSTANCE.read(grab.fd, buffer, new NativeLong(INPUT_EVENT_SIZE * 64));
            int n = (int) got.longValue();
            if (n <= 0) {
                if (running) {
                    System.err.println("stopped reading " + grab.node + " (errno " + errno() + ")");
                }
                return;
            }
            ByteBuffer bytes = buffer.getByteBuffer(0, n).order(ByteOrder.LITTLE_ENDIAN);
            for (int offset = 0; offset + INPUT_EVENT_SIZE <= n; offset += INPUT_EVENT_SIZE) {
                InputEvent event = InputEvent.decode(bytes, offset);
                packet.add(event);
                if (event.type() == EV_SYN && event.code() == SYN_REPORT) {
                    processPacket(packet);
                    packet.clear();
                }
            }
        }
    }

    /** Decides, for one packet, which events reach the desktop. */
    private synchronized void processPacket(List<InputEvent> packet) {
        if (!running || mouse == null) {
            return; // stopped while this packet was being read
        }
        boolean dropVerticalHiRes = false;
        boolean dropHorizontalHiRes = false;
        boolean[] drop = new boolean[packet.size()];

        for (int i = 0; i < packet.size(); i++) {
            InputEvent event = packet.get(i);
            if (event.type() == EV_KEY && (event.value() == 0 || event.value() == 1)) {
                int index = indexOf(BUTTON_CODES, event.code());
                if (index >= 0) {
                    ButtonEvent button = new ButtonEvent(buttonFor(index), event.value() == 1);
                    drop[i] = handler.test(button);
                }
            } else if (event.type() == EV_REL && event.value() != 0
                    && (event.code() == REL_WHEEL || event.code() == REL_HWHEEL)) {
                MouseButton direction = wheelDirection(event.code(), event.value());
                if (handler.test(ButtonEvent.press(direction))) {
                    drop[i] = true;
                    if (event.code() == REL_WHEEL) {
                        dropVerticalHiRes = true;
                    } else {
                        dropHorizontalHiRes = true;
                    }
                }
            }
        }

        for (int i = 0; i < packet.size(); i++) {
            InputEvent event = packet.get(i);
            boolean hiRes = event.type() == EV_REL
                    && ((event.code() == REL_WHEEL_HI_RES && dropVerticalHiRes)
                    || (event.code() == REL_HWHEEL_HI_RES && dropHorizontalHiRes));
            if (drop[i] || hiRes) {
                continue;
            }
            try {
                mouse.writeRaw(event);
            } catch (IOException e) {
                System.err.println("could not forward event: " + e.getMessage());
                return;
            }
        }
        try {
            mouse.writeRaw(new InputEvent(EV_SYN, SYN_REPORT, 0));
        } catch (IOException e) {
            System.err.println("could not forward sync: " + e.getMessage());
        }
    }

    private static int indexOf(int[] values, int value) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == value) {
                return i;
            }
        }
        return -1;
    }

    private static MouseButton buttonFor(int index) {
        return switch (index) {
            case 0 -> MouseButton.LEFT;
            case 1 -> MouseButton.RIGHT;
            case 2 -> MouseButton.MIDDLE;
            case 3 -> MouseButton.X1;
            default -> MouseButton.X2;
        };
    }

    private static MouseButton wheelDirection(int code, int value) {
        if (code == REL_WHEEL) {
            return value > 0 ? MouseButton.WHEEL_UP : MouseButton.WHEEL_DOWN;
        }
        return value > 0 ? MouseButton.WHEEL_RIGHT : MouseButton.WHEEL_LEFT;
    }

    @Override
    public synchronized void stopMouseHook() {
        running = false;
        for (Grab grab : grabs) {
            LibC.INSTANCE.ioctl(grab.fd, new NativeLong(EVIOCGRAB), 0);
            LibC.INSTANCE.close(grab.fd);
        }
        grabs.clear();
        if (mouse != null) {
            mouse.close();
            mouse = null;
        }
        if (keyboard != null) {
            keyboard.close();
            keyboard = null;
        }
    }

    @Override
    public WindowInfo foregroundWindow() {
        return WindowInfo.UNKNOWN;
    }

    @Override
    public void tapKeys(KeyCombo combo) {
        try {
            for (int mod : combo.modifiers()) {
                int code = keyCode(mod);
                if (code >= 0) {
                    keyboard.emit(EV_KEY, code, 1);
                }
            }
            int key = keyCode(combo.key());
            if (key >= 0) {
                keyboard.emit(EV_KEY, key, 1);
                keyboard.emit(EV_KEY, key, 0);
            }
            for (int i = combo.modifiers().size() - 1; i >= 0; i--) {
                int code = keyCode(combo.modifiers().get(i));
                if (code >= 0) {
                    keyboard.emit(EV_KEY, code, 0);
                }
            }
        } catch (IOException e) {
            System.err.println("key press failed: " + e.getMessage());
        }
    }

    private int keyCode(int virtualKey) {
        int code = LinuxKeys.keyCode(virtualKey);
        if (code < 0 && !warnedUnmapped) {
            warnedUnmapped = true;
            System.err.println("key 0x" + Integer.toHexString(virtualKey) + " has no Linux equivalent; skipped");
        }
        return code;
    }

    @Override
    public void sendButton(MouseButton button, boolean down) {
        int code = switch (button) {
            case LEFT -> BTN_LEFT;
            case RIGHT -> BTN_RIGHT;
            case MIDDLE -> BTN_MIDDLE;
            case X1 -> BTN_SIDE;
            case X2 -> BTN_EXTRA;
            default -> throw new IllegalArgumentException("not a physical button: " + button);
        };
        try {
            mouse.emit(EV_KEY, code, down ? 1 : 0);
        } catch (IOException e) {
            System.err.println("button failed: " + e.getMessage());
        }
    }

    @Override
    public void sendWheel(MouseButton direction, int notches) {
        int code;
        int value;
        switch (direction) {
            case WHEEL_UP -> { code = REL_WHEEL; value = 1; }
            case WHEEL_DOWN -> { code = REL_WHEEL; value = -1; }
            case WHEEL_RIGHT -> { code = REL_HWHEEL; value = 1; }
            case WHEEL_LEFT -> { code = REL_HWHEEL; value = -1; }
            default -> throw new IllegalArgumentException("not a wheel direction: " + direction);
        }
        try {
            for (int i = 0; i < notches; i++) {
                mouse.emit(EV_REL, code, value);
            }
        } catch (IOException e) {
            System.err.println("wheel failed: " + e.getMessage());
        }
    }

    @Override
    public void typeText(String text) {
        try {
            for (char c : text.toCharArray()) {
                LinuxKeys.Stroke stroke = LinuxKeys.strokeFor(c);
                if (stroke == null) {
                    System.err.println("cannot type '" + c + "' on Linux (only ASCII is supported); skipped");
                    continue;
                }
                if (stroke.shift()) {
                    keyboard.emit(EV_KEY, LinuxKeys.KEY_LEFTSHIFT, 1);
                }
                keyboard.emit(EV_KEY, stroke.key(), 1);
                keyboard.emit(EV_KEY, stroke.key(), 0);
                if (stroke.shift()) {
                    keyboard.emit(EV_KEY, LinuxKeys.KEY_LEFTSHIFT, 0);
                }
            }
        } catch (IOException e) {
            System.err.println("typing failed: " + e.getMessage());
        }
    }

    @Override
    public void setPointerSpeed(Integer speed) {
        // Not supported on Linux; the system setting is left alone.
    }

    @Override
    public void launch(List<String> command) throws IOException {
        new ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD)
                .start();
    }
}
