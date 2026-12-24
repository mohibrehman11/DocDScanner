package app.docscanner.idcard.ocr.presentation.settings

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.StarRate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.docscanner.idcard.ocr.BuildConfig
import app.docscanner.idcard.ocr.R
import app.docscanner.idcard.ocr.ads.AdManager
import app.docscanner.idcard.ocr.ads.ConsentManager
import app.docscanner.idcard.ocr.domain.model.AccentPalette
import app.docscanner.idcard.ocr.domain.model.ImageFilter
import app.docscanner.idcard.ocr.domain.model.ThemeMode
import app.docscanner.idcard.ocr.presentation.util.ScannerIntentHelper
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    adManager: AdManager,
    consentManager: ConsentManager,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings
    val isPrivacyOptionsRequired by consentManager.isPrivacyOptionsRequired.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = context as? Activity
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Theme & Appearance
            item(key = "appearance") {
                SettingsSectionCard(title = "Appearance & Theme") {
                    Text(
                        text = "Theme Mode",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ThemeMode.entries) { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Accent Color",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AccentPalette.entries.forEach { palette ->
                            val selected = settings.accentPalette == palette
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable { viewModel.setAccentPalette(palette) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color(palette.previewHex))
                                        .border(
                                            width = if (selected) 3.dp else 0.dp,
                                            color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = palette.label,
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = palette.label.substringBefore(" "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    Text(
                        text = "Default Scan Enhancement",
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(ImageFilter.entries) { filter ->
                            FilterChip(
                                selected = settings.defaultFilter == filter,
                                onClick = { viewModel.setDefaultFilter(filter) },
                                label = { Text(filter.displayName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            // 2. Rewarded Ad-Free Pass
            item(key = "ad_free_pass") {
                val adFreeActive = settings.isAdFreeActive()
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (adFreeActive) "Ad-Free Pass Active" else "Go Ad-Free for 24 Hours",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = if (adFreeActive) {
                                "Enjoy uninterrupted scanning and exports until ${ScannerIntentHelper.formatDate(settings.adFreeUntilMillis)}."
                            } else {
                                "Watch 1 short video ad to hide all banners and interstitials for 24 hours — no subscription needed."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Button(
                            onClick = {
                                if (activity != null) {
                                    adManager.showRewardedAd(
                                        activity = activity,
                                        onRewardEarned = { viewModel.onAdFreeRewardEarned() },
                                        onUnavailable = {
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "Ad is still loading. Please try again in a moment."
                                                )
                                            }
                                        }
                                    )
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Rounded.PlayCircleOutline, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (adFreeActive) "Extend +24 Hours" else "Watch Short Ad")
                        }
                    }
                }
            }

            // 3. Privacy & Security
            item(key = "privacy") {
                SettingsSectionCard(title = "Privacy & Security") {
                    ListItem(
                        headlineContent = { Text("Biometric / PIN App Lock") },
                        supportingContent = {
                            Text("Require fingerprint, face, or PIN to open your ID cards")
                        },
                        leadingContent = { Icon(Icons.Rounded.Fingerprint, null) },
                        trailingContent = {
                            Switch(
                                checked = settings.biometricLockEnabled,
                                onCheckedChange = viewModel::setBiometricLock
                            )
                        }
                    )
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text("Block Screenshots") },
                        supportingContent = {
                            Text("Hide sensitive IDs from screenshots & recent apps preview")
                        },
                        leadingContent = { Icon(Icons.Rounded.ScreenshotMonitor, null) },
                        trailingContent = {
                            Switch(
                                checked = settings.preventScreenshots,
                                onCheckedChange = viewModel::setPreventScreenshots
                            )
                        }
                    )
                    if (isPrivacyOptionsRequired) {
                        HorizontalDivider()
                        SettingsClickRow(
                            icon = Icons.Rounded.GppGood,
                            title = "Manage Ad Privacy Choices",
                            subtitle = "Update GDPR / CCPA ad consent preferences",
                            onClick = {
                                if (activity != null) {
                                    consentManager.showPrivacyOptionsForm(activity)
                                }
                            }
                        )
                    }
                    HorizontalDivider()
                    SettingsClickRow(
                        icon = Icons.Rounded.CleaningServices,
                        title = "Clear Export Cache",
                        subtitle = "App storage: ${ScannerIntentHelper.formatFileSize(uiState.storageUsageBytes)}",
                        onClick = viewModel::clearExportCache
                    )
                }
            }

            // 4. Support & More Apps (Rate Us, Share App, More Apps, Privacy Policy)
            item(key = "support") {
                SettingsSectionCard(title = "Support & Community") {
                    SettingsClickRow(
                        icon = Icons.Rounded.StarRate,
                        title = "Rate Us on Google Play",
                        subtitle = "Love zero-watermark scanning? Leave a quick 5-star review",
                        onClick = {
                            if (activity != null) {
                                ScannerIntentHelper.launchRateUs(activity)
                            } else {
                                ScannerIntentHelper.openPlayStoreListing(context)
                            }
                        }
                    )
                    HorizontalDivider()
                    SettingsClickRow(
                        icon = Icons.Rounded.Share,
                        title = "Share App",
                        subtitle = "Send DocID Scanner to friends and colleagues",
                        onClick = { ScannerIntentHelper.shareApp(context) }
                    )
                    HorizontalDivider()
                    SettingsClickRow(
                        icon = Icons.Rounded.Apps,
                        title = "More Apps",
                        subtitle = "Explore our other lightweight offline utility tools",
                        onClick = { ScannerIntentHelper.openMoreApps(context) }
                    )
                    HorizontalDivider()
                    SettingsClickRow(
                        icon = Icons.Rounded.PrivacyTip,
                        title = "Privacy Policy",
                        subtitle = "All scans & OCR stay 100% on your device",
                        onClick = {
                            ScannerIntentHelper.openWebUrl(
                                context,
                                context.getString(R.string.privacy_policy_url)
                            )
                        }
                    )
                    HorizontalDivider()
                    ListItem(
                        headlineContent = { Text("App Version") },
                        supportingContent = {
                            Text("v${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})")
                        },
                        leadingContent = { Icon(Icons.Rounded.Info, null) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsClickRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = title) },
        modifier = Modifier.clickable(onClick = onClick)
    )
}
