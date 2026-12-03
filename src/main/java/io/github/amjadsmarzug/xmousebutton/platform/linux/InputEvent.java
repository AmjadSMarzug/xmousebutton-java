package io.github.amjadsmarzug.xmousebutton.platform.linux;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * One struct input_event (64-bit layout): a timestamp that is ignored on write,
 * then type, code and value.
 */
record InputEvent(int type, int code, int value) {

    static InputEvent decode(ByteBuffer buf, int offset) {
        return new InputEvent(
                buf.getShort(offset + 16) & 0xFFFF,
                buf.getShort(offset + 18) & 0xFFFF,
                buf.getInt(offset + 20));
    }

    /** Bytes for writing to a uinput device. The kernel fills in the time. */
    ByteBuffer encode() {
        ByteBuffer buf = ByteBuffer.allocate(LinuxConstants.INPUT_EVENT_SIZE).order(ByteOrder.LITTLE_ENDIAN);
        buf.putLong(0).putLong(0);
        buf.putShort((short) type).putShort((short) code).putInt(value);
        buf.flip();
        return buf;
    }
}
