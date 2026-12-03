package io.github.amjadsmarzug.xmousebutton.platform;

import java.util.List;
import java.util.TreeSet;

/**
 * Lists running program names in the same form the platform backend reports them
 * (file name only, for example {@code chrome.exe} on Windows or {@code firefox} on Linux).
 */
public final class ProcessCatalog {

    private ProcessCatalog() {
    }

    /** Sorted, distinct executable names of running processes. Processes without a visible path are skipped. */
    public static List<String> running() {
        TreeSet<String> names = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        ProcessHandle.allProcesses().forEach(handle -> handle.info().command().ifPresent(command -> {
            String name = fileName(command);
            if (!name.isEmpty()) {
                names.add(name);
            }
        }));
        return List.copyOf(names);
    }

    /** Last path segment, accepting both {@code /} and {@code \\} so Windows paths work on any OS. */
    static String fileName(String command) {
        int slash = Math.max(command.lastIndexOf('/'), command.lastIndexOf('\\'));
        return command.substring(slash + 1);
    }
}
