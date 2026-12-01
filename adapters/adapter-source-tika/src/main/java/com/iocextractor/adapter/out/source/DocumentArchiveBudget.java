package com.iocextractor.adapter.out.source;

import org.apache.tika.io.TikaInputStream;

import java.io.IOException;
import java.nio.file.Path;
import java.util.zip.ZipFile;

/** Preflights ZIP members before Tika opens an Office container. */
final class DocumentArchiveBudget {
    private DocumentArchiveBudget() { }

    static void verify(TikaInputStream input, Path source, int maximumEntries, long maximumExpandedBytes)
            throws IOException {
        byte[] signature = new byte[4];
        if (input.peek(signature) != signature.length || signature[0] != 'P' || signature[1] != 'K'
                || signature[2] != 3 || signature[3] != 4) { return; }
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
