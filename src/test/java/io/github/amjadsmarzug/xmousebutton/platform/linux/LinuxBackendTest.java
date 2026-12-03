package io.github.amjadsmarzug.xmousebutton.platform.linux;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinuxBackendTest {

    private static final String DEVICES = """
            I: Bus=0011 Vendor=0001 Product=0001 Version=ab41
            N: Name="AT Translated Set 2 keyboard"
            H: Handlers=sysrq kbd event0
            B: EV=120013
            B: KEY=402000000 3803078f800d001 feffffdfffefffff fffffffffffffffe

            I: Bus=0003 Vendor=046d Product=c52b Version=0111
            N: Name="Logitech USB Receiver Mouse"
            H: Handlers=mouse1 event5
            B: EV=17
            B: KEY=ffff0000 0 0 0 0
            B: REL=1943

            I: Bus=0003 Vendor=046d Product=c52b Version=0111
            N: Name="XMouseButton virtual mouse"
            H: Handlers=mouse2 event9
            B: EV=17
            B: KEY=ffff0000 0 0 0 0
            B: REL=1943
            """;

    @Test
    void findsRealMiceAndSkipsKeyboardsAndOwnDevices() {
        assertEquals(List.of("/dev/input/event5"), DeviceScanner.parse(DEVICES));
    }

    @Test
    void bitmapWordsAreReadMostSignificantFirst() {
        long[] bits = DeviceScanner.bitmap("1 0");
        assertEquals(0L, bits[0]);
        assertEquals(1L, bits[1]);
        assertTrue(DeviceScanner.hasBit(bits, 64));
        assertFalse(DeviceScanner.hasBit(bits, 0));
    }

    @Test
    void inputEventRoundTripsThroughLittleEndianLayout() {
        InputEvent original = new InputEvent(LinuxConstants.EV_REL, LinuxConstants.REL_WHEEL, -1);
        ByteBuffer buf = ByteBuffer.allocate(LinuxConstants.INPUT_EVENT_SIZE).order(ByteOrder.LITTLE_ENDIAN);
        buf.put(original.encode());
        InputEvent decoded = InputEvent.decode(buf, 0);
        assertEquals(original, decoded);
    }

    @Test
    void windowsVirtualKeysMapToLinuxKeys() {
        assertEquals(30, LinuxKeys.keyCode(0x41));    // A
        assertEquals(44, LinuxKeys.keyCode(0x5A));    // Z
        assertEquals(2, LinuxKeys.keyCode(0x31));     // 1
        assertEquals(29, LinuxKeys.keyCode(0x11));    // ctrl
        assertEquals(59, LinuxKeys.keyCode(0x70));    // F1
        assertEquals(88, LinuxKeys.keyCode(0x7B));    // F12
        assertEquals(194, LinuxKeys.keyCode(0x87));   // F24
        assertEquals(115, LinuxKeys.keyCode(0xAF));   // volume up
        assertEquals(-1, LinuxKeys.keyCode(0x99));    // unknown
    }

    @Test
    void asciiTextUsesShiftForCapitalsAndShiftedSymbols() {
        assertEquals(new LinuxKeys.Stroke(30, false), LinuxKeys.strokeFor('a'));
        assertEquals(new LinuxKeys.Stroke(30, true), LinuxKeys.strokeFor('A'));
        assertEquals(new LinuxKeys.Stroke(2, true), LinuxKeys.strokeFor('!'));
        assertEquals(new LinuxKeys.Stroke(2, false), LinuxKeys.strokeFor('1'));
        assertEquals(new LinuxKeys.Stroke(57, false), LinuxKeys.strokeFor(' '));
        assertNull(LinuxKeys.strokeFor('é'));
    }
}
