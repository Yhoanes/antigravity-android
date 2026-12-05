# External File Access (DocumentsProvider)

Antigravity exposes its whole HOME directory (`getFilesDir()`) to other apps through the
Android **Storage Access Framework**. On non-root phones, this lets you manage
`workspace/`, `usr/`, plugins (`.gemini/config/plugins`), skills, `mcp_config.json`, etc.
from any file manager.

- Provider: `com.agy.provider.AgyDocumentsProvider`
- Authority: `com.agy.documents`
- Root id: `agy_home`

## Supported operations

List, search (filename, up to 50 results), open read/write, create file/folder, rename,
delete, **copy**, **move**, and image thumbnails.

## Security model

- The provider is exported but protected by `android.permission.MANAGE_DOCUMENTS`, which only
  the system DocumentsUI holds. Other apps can't query it directly; they get a URI
  permission only for the file or folder the user picks in the system picker.
- `.gemini/jetski-standalone-oauth-token` is never exposed: it's hidden from listings,
  denied by document id (symlinks included), and skipped when copying `.gemini`.
- HOME itself and `.gemini/` can't be renamed, moved or deleted (that would log you out).
  Everything inside `.gemini/` stays editable.

## From the device

Open the **Files** app (or any file manager that uses the system picker), then pick
**Antigravity** in the sidebar.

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
