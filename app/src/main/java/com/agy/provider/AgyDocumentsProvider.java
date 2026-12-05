package com.agy.provider;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.Point;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import android.webkit.MimeTypeMap;

import com.agy.R;
import com.agy.util.PathSafety;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Storage Access Framework provider that exposes the Antigravity HOME
 * ({@code getFilesDir()}) to other apps through {@code content://} URIs.
 *
 * <p>The provider is exported but guarded by {@code android.permission.MANAGE_DOCUMENTS},
 * which only the system DocumentsUI holds. Third-party apps therefore never talk to
 * it directly: the user picks a file or folder in the system picker
 * ({@code ACTION_OPEN_DOCUMENT} / {@code ACTION_OPEN_DOCUMENT_TREE}) and the system
 * grants that app a URI permission for exactly what was picked.</p>
 *
 * <p>Secrets never leave the app: {@code .gemini} (OAuth token, chats, core state) and
 * the regenerable runtime/web trees are hidden from listings and rejected on direct
 * document-id access, including through symlinks (paths are canonicalised).</p>
 */
public final class AgyDocumentsProvider extends DocumentsProvider {

    private static final String ROOT_ID = "agy_home";
    private static final String ALL_MIME_TYPES = "*/*";
    private static final int MAX_SEARCH_RESULTS = 50;

    /** Top-level HOME entries that must never be exposed (secrets / internal state). */
    private static final Set<String> HIDDEN_TOP_LEVEL;

    static {
        Set<String> s = new HashSet<>();
        s.add(".gemini");      // OAuth token, user state, chats
        s.add("runtime");      // extracted core + glibc loader
        s.add("web");          // extracted web UI
        s.add("logs");         // core logs may contain request/session details
        HIDDEN_TOP_LEVEL = Collections.unmodifiableSet(s);
    }

    private static final String[] DEFAULT_ROOT_PROJECTION = {
            Root.COLUMN_ROOT_ID, Root.COLUMN_MIME_TYPES, Root.COLUMN_FLAGS, Root.COLUMN_ICON,
            Root.COLUMN_TITLE, Root.COLUMN_SUMMARY, Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_AVAILABLE_BYTES
    };

    private static final String[] DEFAULT_DOCUMENT_PROJECTION = {
            Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_LAST_MODIFIED, Document.COLUMN_FLAGS, Document.COLUMN_SIZE
    };

    private File baseDir;

    @Override
    public boolean onCreate() {
        Context ctx = getContext();
        if (ctx == null) {
            return false;
        }
        baseDir = ctx.getFilesDir();
        return true;
    }

    // ---------------------------------------------------------------- roots

    @Override
    public Cursor queryRoots(String[] projection) {
        MatrixCursor result = new MatrixCursor(projection != null ? projection : DEFAULT_ROOT_PROJECTION);
        Context ctx = getContext();
        String appName = ctx != null ? ctx.getString(R.string.app_name) : "Antigravity";

        MatrixCursor.RowBuilder row = result.newRow();
        row.add(Root.COLUMN_ROOT_ID, ROOT_ID);
        row.add(Root.COLUMN_DOCUMENT_ID, docIdForFile(baseDir));
        row.add(Root.COLUMN_SUMMARY, null);
        row.add(Root.COLUMN_FLAGS, Root.FLAG_SUPPORTS_CREATE
                | Root.FLAG_SUPPORTS_SEARCH
                | Root.FLAG_SUPPORTS_IS_CHILD
                | Root.FLAG_LOCAL_ONLY);
        row.add(Root.COLUMN_TITLE, appName);
        row.add(Root.COLUMN_MIME_TYPES, ALL_MIME_TYPES);
        row.add(Root.COLUMN_AVAILABLE_BYTES, baseDir.getFreeSpace());
        row.add(Root.COLUMN_ICON, R.mipmap.ic_launcher);
        return result;
    }

    // ------------------------------------------------------------ documents

    @Override
    public Cursor queryDocument(String documentId, String[] projection) throws FileNotFoundException {
        MatrixCursor result = new MatrixCursor(projection != null ? projection : DEFAULT_DOCUMENT_PROJECTION);
        includeFile(result, documentId, null);
        return result;
    }

    @Override
    public Cursor queryChildDocuments(String parentDocumentId, String[] projection, String sortOrder)
            throws FileNotFoundException {
        MatrixCursor result = new MatrixCursor(projection != null ? projection : DEFAULT_DOCUMENT_PROJECTION);
        File parent = fileForDocId(parentDocumentId);
        File[] children = parent.listFiles();
        if (children != null) {
            for (File file : children) {
                if (isExposed(file)) {
                    includeFile(result, null, file);
                }
            }
        }
        return result;
    }

    @Override
    public Cursor querySearchDocuments(String rootId, String query, String[] projection)
            throws FileNotFoundException {
        MatrixCursor result = new MatrixCursor(projection != null ? projection : DEFAULT_DOCUMENT_PROJECTION);
        String needle = query == null ? "" : query.toLowerCase(Locale.ROOT);
        Deque<File> pending = new ArrayDeque<>();
        pending.add(baseDir);
        while (!pending.isEmpty() && result.getCount() < MAX_SEARCH_RESULTS) {
            File dir = pending.removeFirst();
            File[] children = dir.listFiles();
            if (children == null) {
                continue;
            }
            for (File file : children) {
                if (!isExposed(file)) {
                    continue;
                }
                if (file.isDirectory() && !isSymlink(file)) {
                    pending.add(file);
                }
                if (file.getName().toLowerCase(Locale.ROOT).contains(needle)) {
                    includeFile(result, null, file);
                    if (result.getCount() >= MAX_SEARCH_RESULTS) {
                        break;
                    }
                }
            }
        }
        return result;
    }

    @Override
    public boolean isChildDocument(String parentDocumentId, String documentId) {
        try {
            File parent = fileForDocId(parentDocumentId);
            File child = fileForDocId(documentId);
            return PathSafety.isInside(parent, child);
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public String getDocumentType(String documentId) throws FileNotFoundException {
        return getMimeType(fileForDocId(documentId));
    }

    @Override
    public ParcelFileDescriptor openDocument(String documentId, String mode, CancellationSignal signal)
            throws FileNotFoundException {
        File file = fileForDocId(documentId);
        if (file.isDirectory()) {
            throw new FileNotFoundException("Is a directory: " + documentId);
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public AssetFileDescriptor openDocumentThumbnail(String documentId, Point sizeHint,
                                                     CancellationSignal signal) throws FileNotFoundException {
        File file = fileForDocId(documentId);
        ParcelFileDescriptor pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
        return new AssetFileDescriptor(pfd, 0, file.length());
    }

    // --------------------------------------------------------------- writes

    @Override
    public String createDocument(String parentDocumentId, String mimeType, String displayName)
            throws FileNotFoundException {
        File parent = fileForDocId(parentDocumentId);
        if (!parent.isDirectory()) {
            throw new FileNotFoundException("Parent is not a directory: " + parentDocumentId);
        }
        File target = uniqueChild(parent, sanitizeName(displayName));
        assertExposed(target);
        try {
            boolean ok = Document.MIME_TYPE_DIR.equals(mimeType) ? target.mkdir() : target.createNewFile();
            if (!ok) {
                throw new FileNotFoundException("Failed to create " + target.getName());
            }
        } catch (IOException e) {
            throw new FileNotFoundException("Failed to create " + target.getName() + ": " + e.getMessage());
        }
        return docIdForFile(target);
    }

    @Override
    public String renameDocument(String documentId, String displayName) throws FileNotFoundException {
        File file = fileForDocId(documentId);
        if (file.equals(baseDir)) {
            throw new FileNotFoundException("Cannot rename root");
        }
        File target = uniqueChild(file.getParentFile(), sanitizeName(displayName));
        assertExposed(target);
        if (!file.renameTo(target)) {
            throw new FileNotFoundException("Failed to rename " + documentId);
        }
        return docIdForFile(target);
    }

    @Override
    public void deleteDocument(String documentId) throws FileNotFoundException {
        File file = fileForDocId(documentId);
        if (file.equals(baseDir)) {
            throw new FileNotFoundException("Cannot delete root");
        }
        if (!deleteRecursively(file)) {
            throw new FileNotFoundException("Failed to delete " + documentId);
        }
    }

    // -------------------------------------------------------------- helpers

    private static String docIdForFile(File file) {
        return file.getAbsolutePath();
    }

    /**
     * Resolves a document id to a file, rejecting anything outside HOME or inside a
     * hidden tree. Canonical paths are compared so {@code ..} and symlinks cannot
     * escape the sandbox.
     */
    private File fileForDocId(String docId) throws FileNotFoundException {
        if (docId == null) {
            throw new FileNotFoundException("Null document id");
        }
        File file = new File(docId);
        assertExposed(file);
        if (!file.exists()) {
            throw new FileNotFoundException("Missing document: " + docId);
        }
        return file;
    }

    private void assertExposed(File file) throws FileNotFoundException {
        if (!isExposed(file)) {
            throw new FileNotFoundException("Access denied: " + file.getName());
        }
    }

    private boolean isExposed(File file) {
        try {
            File canonical = file.getCanonicalFile();
            File base = baseDir.getCanonicalFile();
            if (!PathSafety.isInside(base, canonical)) {
                return false;
            }
            if (canonical.equals(base)) {
                return true;
            }
            String rel = canonical.getPath().substring(base.getPath().length() + 1);
            int slash = rel.indexOf(File.separatorChar);
            String top = slash < 0 ? rel : rel.substring(0, slash);
            return !HIDDEN_TOP_LEVEL.contains(top);
        } catch (IOException e) {
            return false;
        }
    }

    private void includeFile(MatrixCursor result, String docId, File file) throws FileNotFoundException {
        if (docId == null) {
            docId = docIdForFile(file);
        } else {
            file = fileForDocId(docId);
        }

        int flags = 0;
        if (file.isDirectory()) {
            if (file.canWrite()) {
                flags |= Document.FLAG_DIR_SUPPORTS_CREATE;
            }
        } else if (file.canWrite()) {
            flags |= Document.FLAG_SUPPORTS_WRITE;
        }
        if (!file.equals(baseDir) && file.getParentFile() != null && file.getParentFile().canWrite()) {
            flags |= Document.FLAG_SUPPORTS_DELETE | Document.FLAG_SUPPORTS_RENAME;
        }

        String mimeType = getMimeType(file);
        if (mimeType.startsWith("image/")) {
            flags |= Document.FLAG_SUPPORTS_THUMBNAIL;
        }

        String displayName = file.equals(baseDir) ? "home" : file.getName();

        MatrixCursor.RowBuilder row = result.newRow();
        row.add(Document.COLUMN_DOCUMENT_ID, docId);
        row.add(Document.COLUMN_DISPLAY_NAME, displayName);
        row.add(Document.COLUMN_SIZE, file.isDirectory() ? null : file.length());
        row.add(Document.COLUMN_MIME_TYPE, mimeType);
        row.add(Document.COLUMN_LAST_MODIFIED, file.lastModified());
        row.add(Document.COLUMN_FLAGS, flags);
        row.add(Document.COLUMN_ICON, null);
    }

    private static String getMimeType(File file) {
        if (file.isDirectory()) {
            return Document.MIME_TYPE_DIR;
        }
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot >= 0) {
            String ext = name.substring(dot + 1).toLowerCase(Locale.ROOT);
            String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
            if (mime != null) {
                return mime;
            }
        }
        return "application/octet-stream";
    }

    private static String sanitizeName(String name) throws FileNotFoundException {
        if (name == null) {
            throw new FileNotFoundException("Empty name");
        }
        String clean = name.replace('/', '_').replace('\0', '_').trim();
        if (clean.isEmpty() || ".".equals(clean) || "..".equals(clean)) {
            throw new FileNotFoundException("Invalid name: " + name);
        }
        return clean;
    }

    /** Returns {@code parent/name}, or {@code parent/name (n)} if it already exists. */
    private static File uniqueChild(File parent, String name) {
        File file = new File(parent, name);
        if (!file.exists()) {
            return file;
        }
        int dot = name.lastIndexOf('.');
        String stem = dot > 0 ? name.substring(0, dot) : name;
        String ext = dot > 0 ? name.substring(dot) : "";
        for (int i = 1; i < 1000; i++) {
            file = new File(parent, stem + " (" + i + ")" + ext);
            if (!file.exists()) {
                return file;
            }
        }
        return new File(parent, stem + " (" + System.currentTimeMillis() + ")" + ext);
    }

    private static boolean isSymlink(File file) {
        try {
            File parent = file.getParentFile();
            File resolvedParent = parent == null ? null : parent.getCanonicalFile();
            File candidate = resolvedParent == null ? file : new File(resolvedParent, file.getName());
            return !candidate.getCanonicalFile().equals(candidate.getAbsoluteFile());
        } catch (IOException e) {
            return true;
        }
    }

    /** Deletes a tree without following symlinks into other directories. */
    private static boolean deleteRecursively(File file) {
        if (file.isDirectory() && !isSymlink(file)) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) {
                    if (!deleteRecursively(child)) {
                        return false;
                    }
                }
            }
        }
        return file.delete();
    }
}
