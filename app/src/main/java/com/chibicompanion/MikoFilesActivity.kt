package com.chibicompanion

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.database.Cursor
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private data class MikoDocumentEntry(val id: String, val name: String, val mime: String, val size: Long)

class MikoFilesActivity : Activity() {
    companion object {
        private const val REQUEST_TREE = 731
        private const val PREFS = "miko_file_browser"
        private const val TREE = "tree_uri"
    }

    private lateinit var root: LinearLayout
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private lateinit var status: TextView
    private var treeUri: Uri? = null
    private var currentDocumentId: String = ""
    private var currentTitle: String = "Files"
    private val backStack = ArrayDeque<Pair<String, String>>()
    private var entries: List<MikoDocumentEntry> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CompanionUi.applySystemBars(this)
        root = CompanionUi.column(this, 12).apply {
            setPadding(CompanionUi.dp(this@MikoFilesActivity, 20), CompanionUi.dp(this@MikoFilesActivity, 18),
                CompanionUi.dp(this@MikoFilesActivity, 20), CompanionUi.dp(this@MikoFilesActivity, 30))
            setBackgroundColor(CompanionUi.bg)
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(root) }
        setContentView(MikoHubNavigation.attach(this, scroll, "tools"))
        root.addView(CompanionUi.button(this, "←  Back to Miko") { finish() })
        root.addView(CompanionUi.heading(this, "Miko's file shelf", 25f))
        root.addView(CompanionUi.text(this,
            "Search and browse the folder you choose. Files stay on your device; Android grants access only to that folder.",
            12f, CompanionUi.muted))
        search = EditText(this).apply {
            hint = "Search this folder…"
            setSingleLine()
            setTextColor(CompanionUi.ink)
            setHintTextColor(CompanionUi.muted)
            background = CompanionUi.panel(this@MikoFilesActivity, CompanionUi.surfaceRaised, 14)
            setPadding(CompanionUi.dp(this@MikoFilesActivity, 14), CompanionUi.dp(this@MikoFilesActivity, 12),
                CompanionUi.dp(this@MikoFilesActivity, 14), CompanionUi.dp(this@MikoFilesActivity, 12))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderEntries() }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        root.addView(search)
        status = CompanionUi.text(this, "Choose a folder to begin.", 12f, CompanionUi.muted)
        root.addView(status)
        root.addView(CompanionUi.button(this, "Choose / change folder", true) { chooseFolder() })
        list = CompanionUi.column(this, 8)
        root.addView(list)
        val saved = getSharedPreferences(PREFS, 0).getString(TREE, null)
        if (saved != null) {
            runCatching { Uri.parse(saved) }.getOrNull()?.let {
                treeUri = it
                currentDocumentId = DocumentsContract.getTreeDocumentId(it)
                currentTitle = "Selected folder"
                loadDirectory(currentDocumentId, currentTitle)
            } ?: chooseFolder()
        } else chooseFolder()
    }

    private fun chooseFolder() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
        )
        startActivityForResult(intent, REQUEST_TREE)
    }

    @Deprecated("Android document picker callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_TREE || resultCode != RESULT_OK || data?.data == null) return
        val uri = data.data!!
        val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        runCatching { contentResolver.takePersistableUriPermission(uri, flags) }
        treeUri = uri
        currentDocumentId = DocumentsContract.getTreeDocumentId(uri)
        currentTitle = "Selected folder"
        backStack.clear()
        getSharedPreferences(PREFS, 0).edit().putString(TREE, uri.toString()).apply()
        loadDirectory(currentDocumentId, currentTitle)
    }

    private fun loadDirectory(documentId: String, title: String) {
        val uri = treeUri ?: return
        currentDocumentId = documentId
        currentTitle = title
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(uri, documentId)
        val found = mutableListOf<MikoDocumentEntry>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )
        try {
            contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor: Cursor ->
                val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                while (cursor.moveToNext()) {
                    found.add(MikoDocumentEntry(
                        cursor.getString(idCol),
                        cursor.getString(nameCol) ?: "Unnamed file",
                        cursor.getString(mimeCol) ?: "application/octet-stream",
                        if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    ))
                }
            }
            entries = found.sortedWith(compareBy<MikoDocumentEntry> { it.mime != DocumentsContract.Document.MIME_TYPE_DIR }.thenBy { it.name.lowercase() })
            status.text = "$title · ${entries.size} items"
            renderEntries()
        } catch (error: Exception) {
            status.text = "I couldn't read this folder. Re-select it and grant access again."
            Toast.makeText(this, error.message ?: "Folder access failed", Toast.LENGTH_LONG).show()
        }
    }

    private fun renderEntries() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        val query = search.text.toString().trim().lowercase()
        val visible = entries.filter { it.name.lowercase().contains(query) }
        if (visible.isEmpty()) {
            list.addView(CompanionUi.text(this, if (query.isBlank()) "This folder is empty." else "No matching files in this folder.", 13f, CompanionUi.muted))
            return
        }
        visible.forEach { entry ->
            val folder = entry.mime == DocumentsContract.Document.MIME_TYPE_DIR
            val card = CompanionUi.card(this, 12, CompanionUi.surfaceRaised).apply {
                isClickable = true
                isFocusable = true
                setOnClickListener { if (folder) {
                    backStack.addLast(currentDocumentId to currentTitle)
                    loadDirectory(entry.id, entry.name)
                } else openDocument(entry) }
                addView(CompanionUi.text(this@MikoFilesActivity, (if (folder) "📁  " else "📄  ") + entry.name, 14f, CompanionUi.ink, true))
                if (!folder) addView(CompanionUi.text(this@MikoFilesActivity, entry.mime + if (entry.size > 0) " · " + android.text.format.Formatter.formatShortFileSize(this@MikoFilesActivity, entry.size) else "", 10f, CompanionUi.muted))
            }
            list.addView(card)
        }
    }

    private fun openDocument(entry: MikoDocumentEntry) {
        val tree = treeUri ?: return
        val uri = DocumentsContract.buildDocumentUriUsingTree(tree, entry.id)
        try {
            val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, entry.mime)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "No app can open this file type.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onBackPressed() {
        if (backStack.isNotEmpty()) {
            val previous = backStack.removeLast()
            loadDirectory(previous.first, previous.second)
        } else super.onBackPressed()
    }
}
