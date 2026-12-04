package com.iocextractor.adapter.in.ingest;

import org.springframework.integration.file.DefaultDirectoryScanner;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchService;
import java.util.LinkedHashSet;
import java.util.Iterator;

/** Advances one bounded directory slice per scan and continues the cycle on the next scan. */
final class BoundedInboxScanner extends DefaultDirectoryScanner implements AutoCloseable {
    private final int entriesPerScan;
    private final boolean watchHints;
    private WatchService watch;
    private DirectoryStream<Path> stream;
    private Iterator<Path> entries;

    BoundedInboxScanner(int entriesPerScan) {
        this(entriesPerScan, false);
    }

    BoundedInboxScanner(int entriesPerScan, boolean watchHints) {
        this.entriesPerScan = entriesPerScan;
        this.watchHints = watchHints;
    }

    @Override
    protected synchronized File[] listEligibleFiles(File directory) {
        try {
            if (stream == null) {
                stream = Files.newDirectoryStream(directory.toPath());
                entries = stream.iterator();
            }
            var files = new LinkedHashSet<File>();
            addHints(directory.toPath(), files);
            int scanned = files.size();
            while (scanned++ < entriesPerScan && entries.hasNext()) {
                files.add(entries.next().toFile());
            }
            if (!entries.hasNext()) { closeScan(); }
            return files.toArray(File[]::new);
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot scan ordinary inbox", failure);
        } catch (java.nio.file.DirectoryIteratorException failure) {
            try { closeScan(); }
            catch (IOException cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
    }

    private void addHints(Path directory, LinkedHashSet<File> candidates) throws IOException {
        if (!watchHints) { return; }
        if (watch == null) {
            var service = directory.getFileSystem().newWatchService();
            try {
                directory.register(service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_MODIFY);
                watch = service;
            } catch (IOException | RuntimeException failure) {
                try { service.close(); }
                catch (IOException cleanup) { failure.addSuppressed(cleanup); }
                throw failure;
            }
        }
        var key = watch.poll();
        if (key == null) { return; }
        try {
            for (var event : key.pollEvents()) {
                if (candidates.size() >= entriesPerScan / 2) { break; }
                if (event.context() instanceof Path entry) { candidates.add(directory.resolve(entry).toFile()); }
            }
        } finally {
            if (!key.reset()) {
                watch.close();
                watch = null;
            }
        }
    }

    @Override
    public synchronized void close() throws IOException {
        try { closeScan(); }
        finally {
            if (watch != null) {
                watch.close();
                watch = null;
            }
        }
    }

    private void closeScan() throws IOException {
        var open = stream;
        stream = null;
        entries = null;
        if (open != null) { open.close(); }
    }
}
