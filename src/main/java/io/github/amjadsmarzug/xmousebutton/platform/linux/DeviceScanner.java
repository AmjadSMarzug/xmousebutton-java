package io.github.amjadsmarzug.xmousebutton.platform.linux;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Finds mouse devices in /proc/bus/input/devices. A mouse has relative X and Y motion
 * and a left button. Our own virtual devices are skipped so we never grab them.
 */
final class DeviceScanner {

    static final String OWN_NAME_PREFIX = "XMouseButton";

    private DeviceScanner() {
    }

    static List<String> findMice() throws IOException {
        return parse(Files.readString(Path.of("/proc/bus/input/devices"), StandardCharsets.UTF_8));
    }

    /** Returns device node paths such as /dev/input/event7. Exposed for tests. */
    static List<String> parse(String text) {
        List<String> nodes = new ArrayList<>();
        for (String block : text.split("\\n\\s*\\n")) {
            String name = "";
            String eventNode = null;
            long[] ev = null;
            long[] rel = null;
            long[] key = null;
            for (String line : block.split("\\n")) {
                if (line.startsWith("N: Name=")) {
                    name = line.substring("N: Name=".length()).replace("\"", "");
                } else if (line.startsWith("H: Handlers=")) {
                    for (String token : line.substring("H: Handlers=".length()).trim().split("\\s+")) {
                        if (token.startsWith("event")) {
                            eventNode = "/dev/input/" + token;
                        }
                    }
                } else if (line.startsWith("B: EV=")) {
                    ev = bitmap(line.substring("B: EV=".length()));
                } else if (line.startsWith("B: REL=")) {
                    rel = bitmap(line.substring("B: REL=".length()));
                } else if (line.startsWith("B: KEY=")) {
                    key = bitmap(line.substring("B: KEY=".length()));
                }
            }
            if (eventNode == null || name.startsWith(OWN_NAME_PREFIX) || ev == null || rel == null || key == null) {
                continue;
            }
            boolean hasRel = hasBit(ev, LinuxConstants.EV_REL);
            boolean hasXY = hasBit(rel, LinuxConstants.REL_X) && hasBit(rel, LinuxConstants.REL_Y);
            boolean hasLeft = hasBit(key, LinuxConstants.BTN_LEFT);
            if (hasRel && hasXY && hasLeft) {
                nodes.add(eventNode);
            }
        }
        return nodes;
    }

    /**
     * The kernel prints bitmaps as hex words, most significant word first.
     * Word 0 is the last one listed.
     */
    static long[] bitmap(String hexWords) {
        String[] words = hexWords.trim().split("\\s+");
        long[] out = new long[words.length];
        for (int i = 0; i < words.length; i++) {
            out[words.length - 1 - i] = Long.parseUnsignedLong(words[i], 16);
        }
        return out;
    }

    static boolean hasBit(long[] bitmap, int bit) {
        int word = bit / 64;
        return word < bitmap.length && (bitmap[word] & (1L << (bit % 64))) != 0;
    }
}
