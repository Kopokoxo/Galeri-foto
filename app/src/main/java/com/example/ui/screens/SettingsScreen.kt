package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.AccentPreset
import com.example.data.AlbumViewMode
import com.example.data.AutoLockTimeout
import com.example.data.ThemeMode
import com.example.data.formatFileSize
import com.example.ui.GalleryUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: GalleryUiState,
    onBack: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onChangePin: () -> Unit,
    onToggleVaultLock: (Boolean) -> Unit,
    onToggleBiometric: (Boolean) -> Unit,
    onSelectAutoLock: (AutoLockTimeout) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAccent: (AccentPreset) -> Unit,
    onSelectAlbumView: (AlbumViewMode) -> Unit,
    onSelectGridCols: (Int) -> Unit,
    onToggleShowFilenames: (Boolean) -> Unit,
    onToggleShowHidden: (Boolean) -> Unit,
    onRemoveExcludedFolder: (String) -> Unit,
    onOpenVault: () -> Unit,
    onOpenTrash: () -> Unit,
    onClearCache: () -> Unit,
) {
    val context = LocalContext.current
    val s = state.settings

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("settings_back_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                title = { Text("Pengaturan Galeri Foto") },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard(title = "Keamanan & Kunci Aplikasi") {
                    ToggleSettingRow(
                        title = "Kunci Aplikasi dengan PIN",
                        subtitle = if (s.appLockEnabled) "Aktif — galeri terlindungi saat dibuka" else "Lindungi galeri dari akses tanpa izin",
                        checked = s.appLockEnabled,
                        testTag = "settings_app_lock_switch",
                        onCheckedChange = onToggleAppLock,
                    )
                    if (s.hasPinSet) {
                        ClickableSettingRow(
                            title = "Ubah PIN",
                            subtitle = "Perbarui 4 digit PIN keamanan Anda",
                            testTag = "settings_change_pin_row",
                            onClick = onChangePin,
                        )
                    }
                    ToggleSettingRow(
                        title = "Kunci Brankas Privat",
                        subtitle = "Selalu minta PIN saat membuka folder Brankas",
                        checked = s.vaultLockEnabled,
                        testTag = "settings_vault_lock_switch",
                        onCheckedChange = onToggleVaultLock,
                    )
                    ToggleSettingRow(
                        title = "Buka dengan Sidik Jari",
                        subtitle = "Gunakan sensor biometrik perangkat bila tersedia",
                        checked = s.biometricEnabled,
                        testTag = "settings_biometric_switch",
                        onCheckedChange = onToggleBiometric,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Kunci Otomatis saat Keluar",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AutoLockTimeout.entries) { timeout ->
                            FilterChip(
                                selected = s.autoLockTimeout == timeout,
                                onClick = { onSelectAutoLock(timeout) },
                                label = { Text(timeout.label) },
                            )
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Tampilan & Gaya QuickPic") {
                    Text("Mode Tema", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ThemeMode.entries) { mode ->
                            FilterChip(
                                selected = s.themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Warna Aksen", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccentPreset.entries.forEach { preset ->
                            val selected = s.accentPreset == preset
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color(preset.colorHex))
                                    .then(
                                        if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        else Modifier,
                                    )
                                    .clickable { onSelectAccent(preset) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Tampilan Album", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AlbumViewMode.entries.forEach { vm ->
                            FilterChip(
                                selected = s.albumViewMode == vm,
                                onClick = { onSelectAlbumView(vm) },
                                label = { Text(vm.label) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Kolom Grid Foto", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 3, 4, 5).forEach { cols ->
                            FilterChip(
                                selected = s.gridColumns == cols,
                                onClick = { onSelectGridCols(cols) },
                                label = { Text("$cols") },
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    ToggleSettingRow(
                        title = "Tampilkan Nama File",
                        subtitle = "Munculkan label nama file di grid foto",
                        checked = s.showFilenames,
                        testTag = "settings_filenames_switch",
                        onCheckedChange = onToggleShowFilenames,
                    )
                    ToggleSettingRow(
                        title = "Tampilkan Folder Tersembunyi",
                        subtitle = "Tampilkan album berawalan titik (.)",
                        checked = s.showHiddenFolders,
                        testTag = "settings_hidden_switch",
                        onCheckedChange = onToggleShowHidden,
                    )
                }
            }

            if (s.excludedFolders.isNotEmpty()) {
                item {
                    SectionCard(title = "Folder Dikecualikan (${s.excludedFolders.size})") {
                        s.excludedFolders.forEach { path ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = path,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { onRemoveExcludedFolder(path) }) {
                                    Text("Tampilkan")
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Penyimpanan Privat & Sampah") {
                    ClickableSettingRow(
                        title = "Brankas Privat",
                        subtitle = "${state.vaultItems.size} item tersembunyi & terlindungi PIN",
                        testTag = "settings_open_vault_row",
                        trailingIconRes = R.drawable.ic_vault,
                        onClick = onOpenVault,
                    )
                    ClickableSettingRow(
                        title = "Sampah",
                        subtitle = "${state.trashItems.size} item sebelum dihapus permanen",
                        testTag = "settings_open_trash_row",
                        trailingIconRes = R.drawable.ic_restore,
                        onClick = onOpenTrash,
                    )
                }
            }

            item {
                SectionCard(title = "Performa & Rilis Otomatis") {
                    ClickableSettingRow(
                        title = "Bersihkan Cache Thumbnail",
                        subtitle = "Ukuran cache saat ini: ${formatFileSize(state.cacheSizeBytes)}",
                        testTag = "settings_clear_cache_row",
                        onClick = onClearCache,
                    )
                    ClickableSettingRow(
                        title = "Cek Pembaruan di GitHub Releases",
                        subtitle = "Versi ${BuildConfig.VERSION_NAME} • Build ultra-ringan",
                        testTag = "settings_check_updates_row",
                        trailingIconRes = R.drawable.ic_download,
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                        },
                    )
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ClickableSettingRow(
    title: String,
    subtitle: String,
    testTag: String,
    trailingIconRes: Int? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trailingIconRes != null) {
            Icon(
                painter = painterResource(trailingIconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
