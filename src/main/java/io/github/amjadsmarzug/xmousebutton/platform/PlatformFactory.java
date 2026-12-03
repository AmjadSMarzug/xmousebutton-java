package io.github.amjadsmarzug.xmousebutton.platform;

import io.github.amjadsmarzug.xmousebutton.platform.linux.LinuxPlatform;
import io.github.amjadsmarzug.xmousebutton.platform.windows.WindowsPlatform;

import java.util.Locale;

/** Picks the backend for the current operating system. */
public final class PlatformFactory {

    private PlatformFactory() {
    }

    public static Platform detect() {
        String os = System.getProperty("os.name", "unknown");
        String lower = os.toLowerCase(Locale.ROOT);
        if (lower.startsWith("windows")) {
            return new WindowsPlatform();
        }
        if (lower.startsWith("linux")) {
            return new LinuxPlatform();
        }
        return new UnsupportedPlatform(os);
    }
}
