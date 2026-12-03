package io.github.amjadsmarzug.xmousebutton.platform.linux;

import java.util.HashMap;
import java.util.Map;

/**
 * Maps the Windows virtual-key codes used by the config (see model/Keys) to Linux KEY_* codes,
 * and types ASCII text as US-layout key presses.
 */
final class LinuxKeys {

    static final int KEY_LEFTSHIFT = 42;
    static final int KEY_LEFTCTRL = 29;
    static final int KEY_LEFTALT = 56;
    static final int KEY_LEFTMETA = 125;

    private static final Map<Integer, Integer> VK = new HashMap<>();

    /** KEY_A..KEY_Z in alphabetical order. */
    private static final int[] LETTERS = {30, 48, 46, 32, 18, 33, 34, 35, 23, 36, 37, 38, 50,
            49, 24, 25, 16, 19, 31, 20, 22, 47, 17, 45, 21, 44};

    /** US layout symbols: unshifted characters and their shifted twins, same key codes. */
    private static final String BASE_SYMBOLS = "`1234567890-=[]\\;',./";
    private static final String SHIFTED_SYMBOLS = "~!@#$%^&*()_+{}|:\"<>?";
    private static final int[] SYMBOL_CODES = {41, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 26, 27, 43, 39, 40, 51, 52, 53};

    static {
        for (int i = 0; i < 26; i++) {
            VK.put(0x41 + i, LETTERS[i]);
        }
        int[] digits = {11, 2, 3, 4, 5, 6, 7, 8, 9, 10};
        for (int d = 0; d <= 9; d++) {
            VK.put(0x30 + d, digits[d]);
        }
        for (int f = 1; f <= 12; f++) {
            VK.put(0x70 + f - 1, f <= 10 ? 58 + f : (f == 11 ? 87 : 88));
        }
        for (int f = 13; f <= 24; f++) {
            VK.put(0x70 + f - 1, 183 + (f - 13));
        }
        VK.put(0x11, KEY_LEFTCTRL);
        VK.put(0x10, KEY_LEFTSHIFT);
        VK.put(0x12, KEY_LEFTALT);
        VK.put(0x5B, KEY_LEFTMETA);
        VK.put(0x0D, 28);     // enter
        VK.put(0x09, 15);     // tab
        VK.put(0x1B, 1);      // esc
        VK.put(0x20, 57);     // space
        VK.put(0x08, 14);     // backspace
        VK.put(0x2E, 111);    // delete
        VK.put(0x2D, 110);    // insert
        VK.put(0x24, 102);    // home
        VK.put(0x23, 107);    // end
        VK.put(0x21, 104);    // page up
        VK.put(0x22, 109);    // page down
        VK.put(0x25, 105);    // left
        VK.put(0x26, 103);    // up
        VK.put(0x27, 106);    // right
        VK.put(0x28, 108);    // down
        VK.put(0x2C, 99);     // print screen
        VK.put(0x14, 58);     // caps lock
        VK.put(0xBB, 13);     // =
        VK.put(0xBD, 12);     // -
        VK.put(0xBC, 51);     // ,
        VK.put(0xBE, 52);     // .
        VK.put(0xAD, 113);    // volume mute
        VK.put(0xAE, 114);    // volume down
        VK.put(0xAF, 115);    // volume up
        VK.put(0xB0, 163);    // next track
        VK.put(0xB1, 165);    // previous track
        VK.put(0xB2, 166);    // stop
        VK.put(0xB3, 164);    // play/pause
        VK.put(0xA6, 158);    // browser back
        VK.put(0xA7, 159);    // browser forward
        VK.put(0xA8, 173);    // browser refresh
        VK.put(0xAC, 172);    // browser home
    }

    private LinuxKeys() {
    }

    /** Linux key code for a virtual-key code, or -1 if there is no equivalent. */
    static int keyCode(int virtualKey) {
        Integer code = VK.get(virtualKey);
        return code == null ? -1 : code;
    }

    /** Key codes that a single character needs: the key, and whether shift is held. */
    record Stroke(int key, boolean shift) {
    }

    /** The stroke that types {@code c} on a US layout, or {@code null} if it cannot be typed. */
    static Stroke strokeFor(char c) {
        if (c >= 'a' && c <= 'z') {
            return new Stroke(LETTERS[c - 'a'], false);
        }
        if (c >= 'A' && c <= 'Z') {
            return new Stroke(LETTERS[c - 'A'], true);
        }
        if (c == ' ') {
            return new Stroke(57, false);
        }
        if (c == '\n') {
            return new Stroke(28, false);
        }
        if (c == '\t') {
            return new Stroke(15, false);
        }
        int base = BASE_SYMBOLS.indexOf(c);
        if (base >= 0) {
            return new Stroke(SYMBOL_CODES[base], false);
        }
        int shifted = SHIFTED_SYMBOLS.indexOf(c);
        if (shifted >= 0) {
            return new Stroke(SYMBOL_CODES[shifted], true);
        }
        return null;
    }
}
