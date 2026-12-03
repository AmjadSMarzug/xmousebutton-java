package io.github.amjadsmarzug.xmousebutton.platform;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProcessCatalogTest {

    @Test
    void fileNameHandlesUnixAndWindowsPaths() {
        assertEquals("chrome.exe", ProcessCatalog.fileName("C:\\Program Files\\Google\\Chrome\\chrome.exe"));
        assertEquals("firefox", ProcessCatalog.fileName("/usr/lib64/firefox/firefox"));
        assertEquals("notepad.exe", ProcessCatalog.fileName("notepad.exe"));
    }

    @Test
    void runningListIsSortedDistinctAndIncludesThisJvm() {
        List<String> running = ProcessCatalog.running();
        assertFalse(running.isEmpty());
        for (int i = 1; i < running.size(); i++) {
            assertTrue(running.get(i - 1).compareToIgnoreCase(running.get(i)) < 0,
                    "not sorted or duplicated at " + running.get(i));
        }
        String ownName = ProcessHandle.current().info().command()
                .map(ProcessCatalog::fileName).orElseThrow();
        assertTrue(running.contains(ownName), "missing " + ownName);
        assertEquals(running.size(), running.stream().distinct().count());
        assertEquals("", running.stream().filter(String::isBlank).findFirst().orElse(""));
    }
}
