package io.github.amjadsmarzug.xmousebutton.platform.linux;

import com.sun.jna.Memory;
import com.sun.jna.NativeLong;
import com.sun.jna.Pointer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

import static io.github.amjadsmarzug.xmousebutton.platform.linux.LinuxConstants.*;

/** A virtual input device created through /dev/uinput. Writes are serialised so events never interleave. */
final class UinputDevice implements AutoCloseable {

    private final int fd;
    private final String name;
    private boolean created;

    private UinputDevice(int fd, String name) {
        this.fd = fd;
        this.name = name;
    }

    /**
     * Creates a device that can emit the given event types and codes.
     *
     * @param keys  KEY_* / BTN_* codes to enable
     * @param rels  REL_* codes to enable (may be empty)
     */
    static UinputDevice create(String name, int[] keys, int[] rels) throws IOException {
        int fd = LibC.INSTANCE.open("/dev/uinput", O_WRONLY | O_NONBLOCK);
        if (fd < 0) {
            throw accessError("/dev/uinput", errno());
        }
        UinputDevice device = new UinputDevice(fd, name);
        try {
            device.ioctlInt(UI_SET_EVBIT, EV_KEY);
            for (int key : keys) {
                device.ioctlInt(UI_SET_KEYBIT, key);
            }
            if (rels.length > 0) {
                device.ioctlInt(UI_SET_EVBIT, EV_REL);
                for (int rel : rels) {
                    device.ioctlInt(UI_SET_RELBIT, rel);
                }
            }
            device.writeUserDev();
            if (LibC.INSTANCE.ioctl(fd, new NativeLong(UI_DEV_CREATE)) < 0) {
                throw new IOException("UI_DEV_CREATE failed, errno " + errno());
            }
            device.created = true;
            return device;
        } catch (IOException e) {
            device.close();
            throw e;
        }
    }

    private void ioctlInt(long request, int value) throws IOException {
        if (LibC.INSTANCE.ioctl(fd, new NativeLong(request), value) < 0) {
            throw new IOException("uinput ioctl " + Long.toHexString(request) + " failed, errno "
                    + errno());
        }
    }

    /** struct uinput_user_dev: name, bus id, force-feedback slots and absolute axis tables (unused here). */
    private void writeUserDev() throws IOException {
        ByteBuffer buf = ByteBuffer.allocate(UINPUT_USER_DEV_SIZE).order(ByteOrder.LITTLE_ENDIAN);
        byte[] nameBytes = name.getBytes(StandardCharsets.US_ASCII);
        buf.put(nameBytes, 0, Math.min(nameBytes.length, 79));
        buf.position(80);
        buf.putShort((short) BUS_USB).putShort((short) 0x1d50).putShort((short) 0x6080).putShort((short) 1);
        Memory mem = new Memory(UINPUT_USER_DEV_SIZE);
        mem.write(0, buf.array(), 0, UINPUT_USER_DEV_SIZE);
        long wrote = LibC.INSTANCE.write(fd, mem, new NativeLong(UINPUT_USER_DEV_SIZE)).longValue();
        if (wrote != UINPUT_USER_DEV_SIZE) {
            throw new IOException("could not configure uinput device, errno " + errno());
        }
    }

    /** Emits one event followed by a sync report. */
    synchronized void emit(int type, int code, int value) throws IOException {
        writeRaw(new InputEvent(type, code, value));
        writeRaw(new InputEvent(EV_SYN, SYN_REPORT, 0));
    }

    /** Writes one event without a sync report. The caller must send SYN_REPORT afterwards. */
    synchronized void writeRaw(InputEvent event) throws IOException {
        ByteBuffer buf = event.encode();
        Memory mem = new Memory(INPUT_EVENT_SIZE);
        mem.write(0, buf.array(), 0, INPUT_EVENT_SIZE);
        long wrote = LibC.INSTANCE.write(fd, mem, new NativeLong(INPUT_EVENT_SIZE)).longValue();
        if (wrote != INPUT_EVENT_SIZE) {
            throw new IOException("write to uinput failed, errno " + errno());
        }
    }

    @Override
    public synchronized void close() {
        if (fd >= 0) {
            if (created) {
                LibC.INSTANCE.ioctl(fd, new NativeLong(UI_DEV_DESTROY));
            }
            LibC.INSTANCE.close(fd);
        }
    }

    static IOException accessError(String path, int errno) {
        if (errno == EACCES) {
            return new IOException("permission denied for " + path
                    + ". Add your user to the input group (sudo usermod -aG input $USER), then log out and back in.");
        }
        return new IOException("cannot open " + path + ", errno " + errno);
    }

    static int errno() {
        return com.sun.jna.Native.getLastError();
    }
}
