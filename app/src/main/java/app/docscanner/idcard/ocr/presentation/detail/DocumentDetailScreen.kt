package app.docscanner.idcard.ocr.presentation.detail

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.docscanner.idcard.ocr.ads.AdManager
import app.docscanner.idcard.ocr.domain.model.CompressionPreset
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.PdfExportOptions
import app.docscanner.idcard.ocr.domain.model.PdfPageSize
import app.docscanner.idcard.ocr.presentation.util.ScannerIntentHelper
import coil3.compose.AsyncImage
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    adManager: AdManager,
    isAdFreeActive: Boolean,
    onBack: () -> Unit,
    viewModel: DocumentDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val document = uiState.document
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }

    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var showExportSheet by remember { mutableStateOf(false) }
    var showSignatureDialog by remember { mutableStateOf(false) }
    var showDeletePageConfirm by remember { mutableStateOf(false) }

    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingSaveFile
        if (uri != null && file != null) {
            viewModel.saveExportedFileToUri(file, uri)
            pendingSaveFile = null
        }
    }

    val appendScanner = remember { ScannerIntentHelper.createMultiPageScanner(maxPages = 20) }
    val appendScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val uris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            if (uris.isNotEmpty()) viewModel.appendScannedPages(uris)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is DocumentDetailEvent.PdfExportReady -> {
                    val completeAction = {
                        if (event.saveToDevice) {
                            pendingSaveFile = event.file
                            savePdfLauncher.launch("${event.title}.pdf")
                        } else {
                            ScannerIntentHelper.sharePdfFile(context, event.file, event.title)
                        }
                    }
                    if (activity != null) {
                        adManager.maybeShowPostActionInterstitial(
                            activity = activity,
                            isAdFreeActive = isAdFreeActive,
                            onComplete = completeAction
                        )
                    } else {
                        completeAction()
                    }
                }
                is DocumentDetailEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                DocumentDetailEvent.DocumentDeleted -> onBack()
            }
        }
    }

    val pages = document?.pages.orEmpty()
    val pagerState = rememberPagerState(pageCount = { pages.size.coerceAtLeast(1) })
    val currentPage = pages.getOrNull(pagerState.currentPage)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column(
                        modifier = Modifier.clickable {
                            if (document != null) {
                                renameText = document.title
                                showRenameDialog = true
                            }
                        }
                    ) {
                        Text(
                            text = document?.title ?: "Document",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1
                        )
                        if (pages.isNotEmpty()) {
                            Text(
                                text = "Page ${pagerState.currentPage + 1} of ${pages.size} • Tap title to rename",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        if (activity != null) {
                            appendScanner.getStartScanIntent(activity)
                                .addOnSuccessListener { sender ->
                                    appendScanLauncher.launch(
                                        IntentSenderRequest.Builder(sender).build()
                                    )
                                }
                        }
                    }) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = "Add Pages")
                    }
                    IconButton(onClick = { showExportSheet = true }) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = "Export PDF",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (pages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Main Page Pager
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    ) { pageIndex ->
                        val page = pages[pageIndex]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = File(page.processedFilePath),
                                contentDescription = "Scanned page ${pageIndex + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }
                    }

                    // Filter Strip
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp
                    ) {
                        Column {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(ImageFilter.entries) { filter ->
                                    FilterChip(
                                        selected = currentPage?.filter == filter,
                                        onClick = {
                                            currentPage?.let { viewModel.applyFilter(it.id, filter) }
                                        },
                                        label = { Text(filter.displayName) }
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Bottom Action Toolbar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 8.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                DetailToolbarButton(
                                    icon = Icons.Rounded.TextFields,
                                    label = "OCR Text",
                                    onClick = {
                                        currentPage?.let {
                                            viewModel.openOcrForPage(it.id, it.ocrText)
                                        }
                                    }
                                )
                                DetailToolbarButton(
                                    icon = Icons.Rounded.RotateRight,
                                    label = "Rotate",
                                    onClick = {
                                        currentPage?.let { viewModel.rotatePage(it.id) }
                                    }
                                )
                                DetailToolbarButton(
                                    icon = Icons.Rounded.Draw,
                                    label = "Sign",
                                    onClick = { showSignatureDialog = true }
                                )
                                if (pages.size > 1) {
                                    DetailToolbarButton(
                                        icon = Icons.Rounded.SwapHoriz,
                                        label = "Shift",
                                        onClick = {
                                            val delta = if (pagerState.currentPage < pages.lastIndex) 1 else -1
                                            viewModel.movePage(pagerState.currentPage, delta)
                                        }
                                    )
                                }
                                DetailToolbarButton(
                                    icon = Icons.Rounded.DeleteOutline,
                                    label = "Delete",
                                    onClick = { showDeletePageConfirm = true }
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
        }
    }

    // Rename Dialog
    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Rename Document") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameDocument(renameText)
                    showRenameDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Delete Page Confirmation
    if (showDeletePageConfirm && currentPage != null) {
        AlertDialog(
            onDismissRequest = { showDeletePageConfirm = false },
            title = { Text(if (pages.size <= 1) "Delete Document?" else "Delete Page?") },
            text = {
                Text(
                    if (pages.size <= 1) {
                        "This is the only page. Deleting it will remove the entire document."
                    } else {
                        "Remove page ${pagerState.currentPage + 1} from this document?"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePage(currentPage.id)
                    showDeletePageConfirm = false
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeletePageConfirm = false }) { Text("Cancel") }
            }
        )
    }

    // E-Signature Pad
    if (showSignatureDialog && currentPage != null) {
        SignaturePadDialog(
            onDismiss = { showSignatureDialog = false },
            onApplySignature = { bitmap ->
                showSignatureDialog = false
                viewModel.applySignature(currentPage.id, bitmap)
            }
        )
    }

    // Offline OCR Sheet
    if (uiState.showOcrSheet) {
        ModalBottomSheet(onDismissRequest = viewModel::dismissOcrSheet) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Offline OCR Text", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "100% on-device • Editable & searchable",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        enabled = !uiState.isRunningOcr && uiState.ocrPageId != null,
                        onClick = { uiState.ocrPageId?.let { viewModel.runOcr(it) } }
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Re-run OCR")
                    }
                }

                if (uiState.isRunningOcr) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(modifier = Modifier.height(10.dp))
                            Text("Recognizing text offline...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = uiState.ocrText,
                        onValueChange = viewModel::onOcrTextChanged,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        placeholder = { Text("Recognized text will appear here...") },
                        shape = RoundedCornerShape(12.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                ScannerIntentHelper.copyToClipboard(context, "OCR Text", uiState.ocrText)
                            },
                            enabled = uiState.ocrText.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = {
                                ScannerIntentHelper.sharePlainText(
                                    context,
                                    uiState.ocrText,
                                    document?.title ?: "OCR Text"
                                )
                            },
                            enabled = uiState.ocrText.isNotBlank(),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }

                    Button(
                        onClick = viewModel::saveEditedOcrText,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Save & Index for Search")
                    }
                }
            }
        }
    }

    // Export PDF Bottom Sheet (Zero Forced Watermark + Compression + SAF Save)
    if (showExportSheet && document != null) {
        ExportPdfBottomSheet(
            defaultFileName = document.title,
            onDismiss = { showExportSheet = false },
            onExport = { options, saveToDevice ->
                showExportSheet = false
                viewModel.exportPdf(options, saveToDevice)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExportPdfBottomSheet(
    defaultFileName: String,
    onDismiss: () -> Unit,
    onExport: (PdfExportOptions, Boolean) -> Unit
) {
    var fileName by remember { mutableStateOf(defaultFileName) }
    var selectedCompression by remember { mutableStateOf(CompressionPreset.HIGH) }
    var selectedPageSize by remember { mutableStateOf(PdfPageSize.A4) }
    var customWatermark by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Export Clean PDF", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Zero forced watermarks. Choose compression quality or save directly to your device folders.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("PDF File Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Text("Quality & Compression", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CompressionPreset.entries) { preset ->
                    FilterChip(
                        selected = selectedCompression == preset,
                        onClick = { selectedCompression = preset },
                        label = { Text(preset.label) }
                    )
                }
            }
            Text(
                text = selectedCompression.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text("Page Size", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(PdfPageSize.entries) { size ->
                    FilterChip(
                        selected = selectedPageSize == size,
                        onClick = { selectedPageSize = size },
                        label = { Text(size.label) }
                    )
                }
            }

            OutlinedTextField(
                value = customWatermark,
                onValueChange = { customWatermark = it },
                label = { Text("Optional Watermark (leave empty for none)") },
                placeholder = { Text("e.g. FOR KYC ONLY") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        onExport(
                            PdfExportOptions(
                                fileName = fileName.ifBlank { defaultFileName },
                                compression = selectedCompression,
                                pageSize = selectedPageSize,
                                customWatermark = customWatermark
                            ),
                            true
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.SaveAlt, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save File")
                }
                Button(
                    onClick = {
                        onExport(
                            PdfExportOptions(
                                fileName = fileName.ifBlank { defaultFileName },
                                compression = selectedCompression,
                                pageSize = selectedPageSize,
                                customWatermark = customWatermark
                            ),
                            false
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share PDF")
                }
            }
        }
    }
}

@Composable
private fun DetailToolbarButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
