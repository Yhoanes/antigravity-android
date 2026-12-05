# External File Access (DocumentsProvider)

Antigravity exposes its HOME directory (`getFilesDir()` — the workspace, `usr/` prefix,
projects, etc.) to other apps through the Android **Storage Access Framework**.

- Provider: `com.agy.provider.AgyDocumentsProvider`
- Authority: `com.agy.documents`
- Root id: `agy_home`

## Security model

- The provider is exported but protected by `android.permission.MANAGE_DOCUMENTS`, which only
  the system DocumentsUI holds. Other apps can't query it directly; they get a URI
  permission only for the file or folder the user picks in the system picker.
- Never exposed (hidden from listings and denied by document id, symlinks included):
  `.gemini/` (OAuth token, chats, core state), `runtime/`, `web/`, `logs/`.

## From the device

Open any file manager that uses the system picker (or the **Files** app), then
pick **Antigravity** in the sidebar.

## From another app

```java
// Pick a single file
Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
i.addCategory(Intent.CATEGORY_OPENABLE);
i.setType("*/*");
startActivityForResult(i, REQ_PICK);

// Or grant access to a whole folder
Intent t = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
startActivityForResult(t, REQ_TREE);

// In onActivityResult:
Uri uri = data.getData();
getContentResolver().takePersistableUriPermission(uri,
        Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
try (InputStream in = getContentResolver().openInputStream(uri)) {
    // read the content
}
```

Supported operations: list, search (filename, up to 50 results), open read/write,
create file/folder, rename, delete, and image thumbnails.
