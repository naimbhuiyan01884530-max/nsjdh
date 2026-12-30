package com.example.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.WordDocApplication
import com.example.data.local.AppPreferences
import com.example.data.local.DocumentEntity
import com.example.data.local.DocumentRepository
import com.example.data.local.ExportFormat
import com.example.data.local.FolderEntity
import com.example.data.local.PreferencesManager
import com.example.data.model.AppThemeMode
import com.example.data.model.EditorViewMode
import com.example.data.model.PageSizePreset
import com.example.data.model.SortMode
import com.example.data.model.TemplateKind
import com.example.data.util.SecurityUtil
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab(val label: String) {
    RECENT("Recent"),
    PINNED("Pinned"),
    FOLDERS("Folders"),
}

data class HomeUiState(
    val tab: HomeTab = HomeTab.RECENT,
    val selectedFolderId: String? = null,
    val searchQuery: String = "",
    val sortMode: SortMode = SortMode.MODIFIED,
    val documents: List<DocumentEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val statusMessage: String? = null,
    val isImporting: Boolean = false,
    val importProgress: Float = 0f,
    val importLabel: String = "",
)

class HomeViewModel(
    private val repository: DocumentRepository,
    private val preferences: PreferencesManager,
) : ViewModel() {

    private val tabFlow = MutableStateFlow(HomeTab.RECENT)
    private val folderIdFlow = MutableStateFlow<String?>(null)
    private val searchFlow = MutableStateFlow("")
    private val sortFlow = MutableStateFlow(SortMode.MODIFIED)
    private val statusFlow = MutableStateFlow<String?>(null)
    private val importStateFlow = MutableStateFlow(Triple(false, 0f, ""))

    private val uiFilterFlow = combine(tabFlow, folderIdFlow, searchFlow, sortFlow, statusFlow) { tab, folderId, query, sort, status ->
        FilterState(tab, folderId, query, sort, status)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        uiFilterFlow,
        repository.documentsFlow,
        repository.foldersFlow,
        preferences.preferencesFlow,
        importStateFlow,
    ) { filter, allDocs, folders, prefs, imp ->
        val filtered = allDocs
            .filter { doc ->
                when (filter.tab) {
                    HomeTab.RECENT -> true
                    HomeTab.PINNED -> doc.isPinned
                    HomeTab.FOLDERS -> if (filter.folderId != null) doc.folderId == filter.folderId else true
                }
            }
            .filter { doc ->
                val q = filter.query.trim()
                q.isEmpty() || doc.title.contains(q, ignoreCase = true) || doc.previewText.contains(q, ignoreCase = true)
            }
            .let { list ->
                when (filter.sort) {
                    SortMode.MODIFIED -> list.sortedWith(compareByDescending<DocumentEntity> { it.isPinned }.thenByDescending { it.updatedAt })
                    SortMode.TITLE -> list.sortedBy { it.title.lowercase() }
                    SortMode.WORD_COUNT -> list.sortedByDescending { it.wordCount }
                    SortMode.SIZE -> list.sortedByDescending { it.fileSizeBytes }
                    SortMode.PAGES -> list.sortedByDescending { it.pageCount }
                }
            }

        HomeUiState(
            tab = filter.tab,
            selectedFolderId = filter.folderId,
            searchQuery = filter.query,
            sortMode = filter.sort,
            documents = filtered,
            folders = folders,
            preferences = prefs,
            statusMessage = filter.status,
            isImporting = imp.first,
            importProgress = imp.second,
            importLabel = imp.third,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeUiState())

    private data class FilterState(
        val tab: HomeTab,
        val folderId: String?,
        val query: String,
        val sort: SortMode,
        val status: String?,
    )

    fun setTab(tab: HomeTab) {
        tabFlow.value = tab
        if (tab != HomeTab.FOLDERS) folderIdFlow.value = null
    }
    fun selectFolder(folderId: String?) { folderIdFlow.value = folderId }
    fun setSearch(query: String) { searchFlow.value = query }
    fun setSort(mode: SortMode) { sortFlow.value = mode }
    fun clearStatusMessage() { statusFlow.value = null }

    fun createFromTemplate(
        kind: TemplateKind,
        customPageSetup: com.example.data.model.PageSetup? = null,
        onCreated: (String) -> Unit,
    ) {
        viewModelScope.launch {
            val prefs = uiState.value.preferences
            val doc = repository.createFromTemplate(
                kind = kind,
                defaultFont = prefs.defaultFont,
                defaultPageSize = customPageSetup?.pageSize ?: prefs.defaultPageSize,
                folderId = if (tabFlow.value == HomeTab.FOLDERS) folderIdFlow.value else null,
                customPageSetup = customPageSetup,
            )
            onCreated(doc.id)
        }
    }

    fun resolveDisplayName(uri: Uri): String = repository.resolveDisplayName(uri) ?: "Document"

    fun isPdfUri(context: Context, uri: Uri): Boolean {
        val name = resolveDisplayName(uri).lowercase()
        val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
        return name.endsWith(".pdf") || mime == "application/pdf"
    }

    fun importFromUri(uri: Uri, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            importStateFlow.value = Triple(true, 0.05f, "Opening file…")
            try {
                val doc = repository.importFromUri(uri) { p, label ->
                    importStateFlow.value = Triple(true, p, label)
                }
                if (doc != null) onOpened(doc.id) else statusFlow.value = "Failed to open file"
            } catch (_: OutOfMemoryError) {
                statusFlow.value = "File too large for device memory"
            } catch (t: Throwable) {
                statusFlow.value = "Could not open file: ${t.message?.take(48) ?: "unknown error"}"
            } finally {
                importStateFlow.value = Triple(false, 0f, "")
            }
        }
    }

    fun importPdfAnnotate(uri: Uri, displayName: String, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            importStateFlow.value = Triple(true, 0.05f, "Opening PDF…")
            try {
                val doc = repository.importPdfAsAnnotatable(uri, displayName) { p, label ->
                    importStateFlow.value = Triple(true, p, label)
                }
                if (doc != null) onOpened(doc.id) else statusFlow.value = "PDF import failed"
            } catch (_: OutOfMemoryError) {
                statusFlow.value = "PDF too large for device memory"
            } catch (t: Throwable) {
                statusFlow.value = "PDF open failed: ${t.message?.take(48) ?: "unknown error"}"
            } finally {
                importStateFlow.value = Triple(false, 0f, "")
            }
        }
    }

    fun importPdfExtract(uri: Uri, displayName: String, onOpened: (String) -> Unit) {
        viewModelScope.launch {
            importStateFlow.value = Triple(true, 0.02f, "Extracting PDF…")
            try {
                val doc = repository.importPdfExtractText(uri, displayName) { p, label ->
                    importStateFlow.value = Triple(true, p, label)
                }
                if (doc != null) onOpened(doc.id) else statusFlow.value = "PDF extract failed"
            } catch (_: OutOfMemoryError) {
                statusFlow.value = "PDF text too large — try View & Annotate mode"
            } catch (t: Throwable) {
                statusFlow.value = "PDF extract failed: ${t.message?.take(48) ?: "unknown error"}"
            } finally {
                importStateFlow.value = Triple(false, 0f, "")
            }
        }
    }

    fun mergePdfs(uris: List<Uri>, onOpened: (String) -> Unit) {
        if (uris.size < 2) return
        viewModelScope.launch {
            try {
                val doc = repository.mergePdfsAsDocument(uris)
                if (doc != null) onOpened(doc.id) else statusFlow.value = "Merge failed"
            } catch (_: OutOfMemoryError) {
                statusFlow.value = "PDFs too large to merge in memory"
            } catch (_: Throwable) {
                statusFlow.value = "Merge failed"
            }
        }
    }

    fun verifyPinAndOpen(docId: String, pin: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val doc = repository.loadDocument(docId)
            val ok = SecurityUtil.verifyPin(pin, doc?.pinHash)
            onResult(ok)
        }
    }

    fun exportFullBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            val ok = context.contentResolver.openOutputStream(uri)?.use { repository.exportFullBackup(it) } ?: false
            statusFlow.value = if (ok) "Backup saved" else "Backup failed"
        }
    }

    fun restoreFullBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            val count = context.contentResolver.openInputStream(uri)?.use { repository.importFullBackup(it) } ?: 0
            statusFlow.value = "Restored $count"
        }
    }

    fun togglePinned(entity: DocumentEntity) { viewModelScope.launch { repository.setPinned(entity.id, !entity.isPinned) } }
    fun renameDocument(id: String, newTitle: String) { viewModelScope.launch { repository.renameDocument(id, newTitle) } }
    fun duplicateDocument(id: String) { viewModelScope.launch { repository.duplicateDocument(id) } }
    fun deleteDocument(id: String) { viewModelScope.launch { repository.deleteDocument(id) } }
    fun moveToFolder(docId: String, folderId: String?) { viewModelScope.launch { repository.moveToFolder(docId, folderId) } }
    fun createFolder(name: String) { viewModelScope.launch { repository.createFolder(name) } }
    fun deleteFolder(id: String) {
        viewModelScope.launch {
            if (folderIdFlow.value == id) folderIdFlow.value = null
            repository.deleteFolder(id)
        }
    }

    fun shareDocument(docId: String, format: ExportFormat, onIntentReady: (Intent) -> Unit) {
        viewModelScope.launch {
            val doc = repository.loadDocument(docId) ?: return@launch
            onIntentReady(repository.buildShareIntent(doc, format))
        }
    }
    fun exportDocument(docId: String, format: ExportFormat, targetUri: Uri) {
        viewModelScope.launch {
            val doc = repository.loadDocument(docId) ?: return@launch
            val ok = repository.exportToUri(doc, format, targetUri)
            statusFlow.value = if (ok) "Exported ${format.extension.uppercase()}" else "Export failed"
        }
    }

    fun setThemeMode(mode: AppThemeMode) { viewModelScope.launch { preferences.setThemeMode(mode) } }
    fun setLanguage(lang: AppLanguage) { viewModelScope.launch { preferences.setLanguage(lang) } }
    fun setDefaultFont(font: String) { viewModelScope.launch { preferences.setDefaultFont(font) } }
    fun setDefaultPageSize(size: PageSizePreset) { viewModelScope.launch { preferences.setDefaultPageSize(size) } }
    fun setDefaultViewMode(mode: EditorViewMode) { viewModelScope.launch { preferences.setDefaultViewMode(mode) } }
    fun setAutoSave(enabled: Boolean) { viewModelScope.launch { preferences.setAutoSave(enabled) } }

    class Factory(private val app: WordDocApplication) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(app.repository, app.preferences) as T
    }
}
