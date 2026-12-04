package com.iocextractor.adapter.out.source;

import org.apache.tika.io.TikaInputStream;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import java.util.zip.ZipFile;

/** Preflights ZIP members before Tika opens an Office container. */
final class DocumentArchiveBudget {
    private static final byte[] ZIP_LOCAL_HEADER = {'P', 'K', 3, 4};
    private static final String TIKA_SECURITY_FAILURE =
            "org.apache.tika.sax.SecureContentHandler$SecureSAXException";

    private DocumentArchiveBudget() { }

    /**
     * Recognizes Tika's ratio rejection through bounded parser wrappers.
     * Tika uses a private SAX exception shared with nesting guards, so its
     * output-character suffix distinguishes ratio failure. Tika's OOXML parser
     * disables POI's separate ratio guard in favor of its own handler.
     * Keep the match next to the integration and qualify it against the real parser.
     */
    static boolean compressionRatioExceeded(Throwable failure) {
        Throwable current = failure;
        for (int depth = 0; depth < 8 && current != null; depth++) {
            String message = Objects.toString(current.getMessage(), "");
            if (current.getClass().getName().equals(TIKA_SECURITY_FAILURE)
                    && message.endsWith(" output characters")) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    static void verify(TikaInputStream input, Path source, int maximumEntries, long maximumExpandedBytes)
            throws IOException {
        byte[] signature = new byte[ZIP_LOCAL_HEADER.length];
        input.peek(signature);
        if (!Arrays.equals(signature, ZIP_LOCAL_HEADER)) { return; }
        try (var archive = new ZipFile(source.toFile())) {
            if (archive.size() > maximumEntries) { throw new Exceeded("archive entry allowance exceeded"); }
            long remaining = maximumExpandedBytes;
            var entries = archive.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                long size = entry.getSize();
                if (size < 0 || size > remaining) { throw new Exceeded("archive expanded byte allowance exceeded"); }
                remaining -= size;
            }
        }
    }

    static final class Exceeded extends IOException {
        private static final long serialVersionUID = 1L;
        Exceeded(String reason) { super(reason); }
    }
}
