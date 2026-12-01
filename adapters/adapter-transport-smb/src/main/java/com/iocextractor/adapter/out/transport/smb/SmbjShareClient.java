package com.iocextractor.adapter.out.transport.smb;

import com.hierynomus.msdtyp.AccessMask;
import com.hierynomus.msfscc.fileinformation.FileAllInformation;
import com.hierynomus.msfscc.fileinformation.FileIdBothDirectoryInformation;
import com.hierynomus.mssmb2.SMB2ShareAccess;
import com.hierynomus.smbj.SMBClient;
import com.hierynomus.smbj.share.DiskEntry;
import com.hierynomus.smbj.share.DiskShare;
import com.hierynomus.smbj.share.File;
import com.iocextractor.application.sync.DownloadBudget;
import com.iocextractor.application.sync.RemoteErrorKind;
import com.iocextractor.application.sync.RemoteTransportException;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import static com.hierynomus.msdtyp.AccessMask.FILE_LIST_DIRECTORY;
import static com.hierynomus.msdtyp.AccessMask.FILE_READ_ATTRIBUTES;
import static com.hierynomus.msdtyp.AccessMask.FILE_READ_EA;
import static com.hierynomus.msdtyp.AccessMask.GENERIC_READ;
import static com.hierynomus.msdtyp.AccessMask.GENERIC_WRITE;
import static com.hierynomus.msfscc.FileAttributes.FILE_ATTRIBUTE_DIRECTORY;
import static com.hierynomus.msfscc.FileAttributes.FILE_ATTRIBUTE_NORMAL;
import static com.hierynomus.msfscc.FileAttributes.FILE_ATTRIBUTE_REPARSE_POINT;
import static com.hierynomus.mssmb2.SMB2CreateDisposition.FILE_OPEN;
import static com.hierynomus.mssmb2.SMB2CreateDisposition.FILE_CREATE;
import static com.hierynomus.mssmb2.SMB2CreateDisposition.FILE_OVERWRITE_IF;
import static com.hierynomus.mssmb2.SMB2ShareAccess.FILE_SHARE_DELETE;
import static com.hierynomus.mssmb2.SMB2ShareAccess.FILE_SHARE_READ;
import static com.hierynomus.mssmb2.SMB2ShareAccess.FILE_SHARE_WRITE;

final class SmbjShareClient implements SmbShareClient {

    private static final EnumSet<SMB2ShareAccess> SHARE_ALL = EnumSet.of(
            FILE_SHARE_READ,
            FILE_SHARE_WRITE,
            FILE_SHARE_DELETE);
    private static final EnumSet<SMB2ShareAccess> SHARE_READ_DELETE = EnumSet.of(
            FILE_SHARE_READ,
            FILE_SHARE_DELETE);

    private final SMBClient client;
    private final DiskShare share;
    private final String endpoint;

    SmbjShareClient(SMBClient client, DiskShare share, String endpoint) {
        this.client = client;
        this.share = share;
        this.endpoint = endpoint;
    }

    @Override
    public List<SmbRemoteEntry> list(String remotePath) {
        return share.list(toSmbPath(remotePath)).stream()
                .filter(entry -> !isSpecial(entry.getFileName()))
                .map(entry -> remoteEntry(remotePath, entry))
                .toList();
    }

    @Override
    public List<SmbRemoteEntry> listForFetch(String remotePath, int maximumEntries) {
        try (var directory = share.openDirectory(toSmbPath(remotePath),
                EnumSet.of(FILE_LIST_DIRECTORY, FILE_READ_ATTRIBUTES, FILE_READ_EA),
                null, SHARE_ALL, FILE_OPEN, null)) {
            var entries = new ArrayList<SmbRemoteEntry>();
            for (var entry : directory) {
                if (isSpecial(entry.getFileName())) { continue; }
                if (entries.size() == maximumEntries) {
                    throw new RemoteTransportException(RemoteErrorKind.RESOURCE_EXHAUSTED,
                            "Ordinary SMB source exceeds its directory entry allowance");
                }
                entries.add(remoteEntry(remotePath, entry));
            }
            return List.copyOf(entries);
        }
    }

    private static SmbRemoteEntry remoteEntry(String remotePath, FileIdBothDirectoryInformation entry) {
        return new SmbRemoteEntry(SmbFileTransport.join(remotePath, entry.getFileName()),
                entry.getEndOfFile(), toInstant(entry.getLastWriteTime()),
                isDirectory(entry.getFileAttributes()), isReparsePoint(entry.getFileAttributes()), entry.getFileId());
    }

    @Override
    public Optional<SmbRemoteEntry> stat(String remotePath) {
        String smbPath = toSmbPath(remotePath);
        if (!share.fileExists(smbPath) && !share.folderExists(smbPath)) {
            return Optional.empty();
        }
        FileAllInformation information = share.getFileInformation(smbPath);
        return Optional.of(new SmbRemoteEntry(
                remotePath,
                information.getStandardInformation().getEndOfFile(),
                toInstant(information.getBasicInformation().getLastWriteTime()),
                information.getStandardInformation().isDirectory(),
                isReparsePoint(information.getBasicInformation().getFileAttributes()),
                information.getInternalInformation().getIndexNumber()));
    }

    @Override
    public void download(String remotePath, Path localDestination) {
        download(remotePath, localDestination, null);
    }

    @Override
    public void download(String remotePath, Path localDestination,
            DownloadBudget budget) {
        try (File remote = share.openFile(
                toSmbPath(remotePath),
                EnumSet.of(GENERIC_READ),
                EnumSet.of(FILE_ATTRIBUTE_NORMAL),
                SHARE_READ_DELETE,
                FILE_OPEN,
                null);
             InputStream input = remote.getInputStream();
             OutputStream output = Files.newOutputStream(localDestination)) {
            if (budget == null) { input.transferTo(output); }
            else { budget.copy(input, output); }
        } catch (IOException e) {
            throw SmbExceptionMapper.map(e, "download", endpoint);
        }
    }

    @Override
    public void delete(String remotePath) {
        String smbPath = toSmbPath(remotePath);
        if (share.fileExists(smbPath)) {
            share.rm(smbPath);
        } else if (share.folderExists(smbPath)) {
            share.rmdir(smbPath, true);
        }
    }

    @Override
    public void deleteRegularFile(String remotePath) {
        String smbPath = toSmbPath(remotePath);
        Optional<SmbRemoteEntry> entry = stat(remotePath);
        if (entry.isPresent() && !entry.orElseThrow().regularFile()) {
            throw new IllegalArgumentException("SMB delete target is not a regular file");
        }
        if (entry.isPresent()) {
            share.rm(smbPath);
        }
    }

    @Override
    public boolean fileExists(String remotePath) {
        return share.fileExists(toSmbPath(remotePath));
    }

    @Override
    public boolean directoryExists(String remotePath) {
        return share.folderExists(toSmbPath(remotePath));
    }

    @Override
    public String readText(String remotePath) {
        try (File remote = share.openFile(
                toSmbPath(remotePath),
                EnumSet.of(GENERIC_READ),
                EnumSet.of(FILE_ATTRIBUTE_NORMAL),
                SHARE_ALL,
                FILE_OPEN,
                null);
             InputStream input = remote.getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw SmbExceptionMapper.map(e, "read", endpoint);
        }
    }

    @Override
    public void createDirectories(String remotePath) {
        ArrayDeque<String> segments = new ArrayDeque<>(List.of(remotePath.split("/")));
        StringBuilder current = new StringBuilder();
        while (!segments.isEmpty()) {
            String segment = segments.removeFirst();
            if (segment.isBlank()) {
                continue;
            }
            if (!current.isEmpty()) {
                current.append('/');
            }
            current.append(segment);
            String smbPath = toSmbPath(current.toString());
            if (!share.folderExists(smbPath)) {
                share.mkdir(smbPath);
            }
        }
    }

    @Override
    public void createEmptyFile(String remotePath) {
        try (File ignored = share.openFile(
                toSmbPath(remotePath),
                EnumSet.of(GENERIC_WRITE),
                EnumSet.of(FILE_ATTRIBUTE_NORMAL),
                SHARE_ALL,
                FILE_CREATE,
                null)) {
            // Opening with FILE_CREATE is the exclusive empty-object probe.
        }
    }

    @Override
    public void upload(Path localFile, String remotePath) {
        try (File remote = share.openFile(
                toSmbPath(remotePath),
                EnumSet.of(GENERIC_WRITE),
                EnumSet.of(FILE_ATTRIBUTE_NORMAL),
                SHARE_ALL,
                FILE_OVERWRITE_IF,
                null);
             OutputStream output = remote.getOutputStream()) {
            Files.copy(localFile, output);
        } catch (IOException e) {
            throw SmbExceptionMapper.map(e, "upload", endpoint);
        }
    }

    @Override
    public void rename(String sourcePath, String targetPath) {
        boolean directory = stat(sourcePath).map(SmbRemoteEntry::directory)
                .orElseThrow(() -> new IllegalArgumentException("SMB rename source does not exist"));
        try (DiskEntry entry = share.open(
                toSmbPath(sourcePath),
                EnumSet.of(AccessMask.DELETE),
                EnumSet.of(directory ? FILE_ATTRIBUTE_DIRECTORY : FILE_ATTRIBUTE_NORMAL),
                SHARE_ALL,
                FILE_OPEN,
                null)) {
            entry.rename(toSmbPath(targetPath), false);
        }
    }

    @Override
    public void deleteTree(String remotePath) {
        delete(remotePath);
    }

    File openWriteHandleWithoutDeleteSharing(String remotePath) {
        return share.openFile(
                toSmbPath(remotePath),
                EnumSet.of(GENERIC_WRITE),
                EnumSet.of(FILE_ATTRIBUTE_NORMAL),
                EnumSet.of(FILE_SHARE_READ, FILE_SHARE_WRITE),
                FILE_OPEN,
                null);
    }

    @Override
    public void close() {
        try {
            closeResources();
        } catch (RuntimeException failure) {
            throw SmbExceptionMapper.map(failure, "close", endpoint);
        }
    }

    private void closeResources() {
        try {
            share.close();
        } catch (IOException ignored) {
            // Best-effort close; SMBJ client close below closes remaining connections.
        } finally {
            client.close();
        }
    }

    private static boolean isSpecial(String fileName) {
        return ".".equals(fileName) || "..".equals(fileName);
    }

    private static boolean isDirectory(long attributes) {
        return (attributes & FILE_ATTRIBUTE_DIRECTORY.getValue()) != 0;
    }

    private static boolean isReparsePoint(long attributes) {
        return (attributes & FILE_ATTRIBUTE_REPARSE_POINT.getValue()) != 0;
    }

    private static Instant toInstant(com.hierynomus.msdtyp.FileTime fileTime) {
        return fileTime == null ? Instant.EPOCH : fileTime.toInstant();
    }

    private static String toSmbPath(String remotePath) {
        return remotePath.replace('/', '\\');
    }
}
