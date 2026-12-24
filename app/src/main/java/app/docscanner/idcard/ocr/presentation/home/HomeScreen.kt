package app.docscanner.idcard.ocr.presentation.home

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.docscanner.idcard.ocr.ads.AdaptiveBannerAd
import app.docscanner.idcard.ocr.domain.model.DocumentCategory
import app.docscanner.idcard.ocr.domain.model.ScannedDocument
import app.docscanner.idcard.ocr.presentation.components.DocumentListItem
import app.docscanner.idcard.ocr.presentation.components.EmptyDocumentsState
import app.docscanner.idcard.ocr.presentation.components.QuickActionCard
import app.docscanner.idcard.ocr.presentation.util.ScannerIntentHelper
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    canRequestAds: Boolean,
    isAdFreeActive: Boolean,
    onOpenDocument: (Long) -> Unit,
    onOpenIdCardWizard: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }

    var actionMenuDocument by remember { mutableStateOf<ScannedDocument?>(null) }
    var renameDocument by remember { mutableStateOf<ScannedDocument?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var categoryDialogDocument by remember { mutableStateOf<ScannedDocument?>(null) }
    var deleteConfirmDocument by remember { mutableStateOf<ScannedDocument?>(null) }

    val mlKitScanner = remember { ScannerIntentHelper.createMultiPageScanner() }
    val scanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (uris.isNotEmpty()) {
                viewModel.onScannedPagesReceived(uris, prefix = "Scan")
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onScannedPagesReceived(uris, prefix = "Import")
        }
    }

    val launchDocumentScan: () -> Unit = {
        if (activity != null) {
            mlKitScanner.getStartScanIntent(activity)
                .addOnSuccessListener { intentSender ->
                    scanLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                }
                .addOnFailureListener {
                    // Fallback to Photo Picker if Google Play Services scanner module is unavailable
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeEvent.OpenDocument -> onOpenDocument(event.documentId)
                is HomeEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "DocID Scanner",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Offline • No Watermark • Private",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenTools) {
                        Icon(
                            imageVector = Icons.Rounded.Build,
                            contentDescription = "PDF Tools"
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "Settings"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = launchDocumentScan,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.DocumentScanner,
                        contentDescription = "Scan Document"
                    )
                },
                text = { Text("Scan") }
            )
        },
        bottomBar = {
            AdaptiveBannerAd(
                canRequestAds = canRequestAds,
                isAdFreeActive = isAdFreeActive
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "quick_actions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickActionCard(
                                title = "Scan Document",
                                subtitle = "Auto-crop & enhance",
                                icon = Icons.Rounded.DocumentScanner,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = launchDocumentScan,
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionCard(
                                title = "ID Card (1-Page)",
                                subtitle = "Front + Back to A4",
                                icon = Icons.Rounded.Badge,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = onOpenIdCardWizard,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            QuickActionCard(
                                title = "Import Photos",
                                subtitle = "Gallery to PDF & OCR",
                                icon = Icons.Rounded.PhotoLibrary,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageOnly
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                            QuickActionCard(
                                title = "PDF Tools",
                                subtitle = "Merge & clean cache",
                                icon = Icons.Rounded.Build,
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                onClick = onOpenTools,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                item(key = "search_bar") {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Search titles or OCR text...") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }

                item(key = "categories") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(DocumentCategory.entries) { category ->
                            FilterChip(
                                selected = uiState.selectedCategory == category,
                                onClick = { viewModel.onCategorySelected(category) },
                                label = { Text(category.displayName) }
                            )
                        }
                    }
                }

                if (uiState.documents.isEmpty()) {
                    item(key = "empty") {
                        EmptyDocumentsState(
                            hasSearchFilter = uiState.searchQuery.isNotBlank() ||
                                uiState.selectedCategory != DocumentCategory.ALL,
                            onScanDocument = launchDocumentScan,
                            onScanIdCard = onOpenIdCardWizard
                        )
                    }
                } else {
                    item(key = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "My Scans (${uiState.documents.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    items(
                        items = uiState.documents,
                        key = { it.id }
                    ) { doc ->
                        DocumentListItem(
                            document = doc,
                            onClick = { onOpenDocument(doc.id) },
                            onMoreClick = { actionMenuDocument = doc }
                        )
                    }
                }
            }

            if (uiState.isImporting) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    actionMenuDocument?.let { doc ->
        ModalBottomSheet(onDismissRequest = { actionMenuDocument = null }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                ListItem(
                    headlineContent = { Text("Rename") },
                    leadingContent = { Icon(Icons.Rounded.DriveFileRenameOutline, null) },
                    modifier = Modifier.clickableItem {
                        renameInput = doc.title
                        renameDocument = doc
                        actionMenuDocument = null
                    }
                )
                ListItem(
                    headlineContent = { Text("Move to Folder") },
                    leadingContent = { Icon(Icons.Rounded.Folder, null) },
                    modifier = Modifier.clickableItem {
                        categoryDialogDocument = doc
                        actionMenuDocument = null
                    }
                )
                ListItem(
                    headlineContent = {
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    },
                    leadingContent = {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    modifier = Modifier.clickableItem {
                        deleteConfirmDocument = doc
                        actionMenuDocument = null
                    }
                )
            }
        }
    }

    renameDocument?.let { doc ->
        AlertDialog(
            onDismissRequest = { renameDocument = null },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    singleLine = true,
                    label = { Text("Document Title") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameDocument(doc.id, renameInput)
                    renameDocument = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameDocument = null }) { Text("Cancel") }
            }
        )
    }

    categoryDialogDocument?.let { doc ->
        AlertDialog(
            onDismissRequest = { categoryDialogDocument = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DocumentCategory.assignableCategories.forEach { cat ->
                        TextButton(
                            onClick = {
                                viewModel.updateCategory(doc.id, cat)
                                categoryDialogDocument = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = cat.displayName,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { categoryDialogDocument = null }) { Text("Close") }
            }
        )
    }

    deleteConfirmDocument?.let { doc ->
        AlertDialog(
            onDismissRequest = { deleteConfirmDocument = null },
            title = { Text("Delete Document?") },
            text = { Text("\"${doc.title}\" and all its scanned pages will be permanently removed from this device.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteDocument(doc.id)
                    deleteConfirmDocument = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmDocument = null }) { Text("Cancel") }
            }
        )
    }
}

private fun Modifier.clickableItem(onClick: () -> Unit): Modifier =
    this.then(
        androidx.compose.foundation.clickable(onClick = onClick)
    )
