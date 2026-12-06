package com.flowshortcuts.app.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.ui.ShortcutIcons
import com.flowshortcuts.app.ui.UiStrings
import com.flowshortcuts.app.ui.theme.LiquidGlassCard
import com.flowshortcuts.app.ui.theme.LiquidGlassPillSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutsGridScreen(
    shortcuts: List<Shortcut>,
    runningShortcutId: String?,
    strings: UiStrings,
    onRunShortcut: (Shortcut) -> Unit,
    onEditShortcut: (Shortcut) -> Unit,
    onCreateShortcut: () -> Unit,
    onDuplicateShortcut: (Shortcut) -> Unit,
    onDeleteShortcut: (Shortcut) -> Unit,
    onPinShortcut: (Shortcut) -> Unit,
    onWriteToNfc: (Shortcut) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onOpenPermissions: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenOnboarding: () -> Unit = {}
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var showTopMenu by remember { mutableStateOf(false) }

    val filtered = remember(shortcuts, query) {
        if (query.isBlank()) shortcuts
        else shortcuts.filter { it.name.contains(query, ignoreCase = true) }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ShortcutIcons.comLabIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.appTitle,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = strings.appSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    LiquidGlassPillSurface(
                        shape = CircleShape,
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        IconButton(
                            onClick = {
                                val tgIntent = Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse("https://t.me/itfish54")
                                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                runCatching { context.startActivity(tgIntent) }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = ShortcutIcons.telegramIcon,
                                contentDescription = "Telegram @itfish54",
                                tint = Color(0xFF26A5E4),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    LiquidGlassPillSurface(
                        shape = CircleShape,
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        IconButton(onClick = onOpenPermissions, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Rounded.Settings, contentDescription = strings.permissions, modifier = Modifier.size(20.dp))
                        }
                    }
                    Box(modifier = Modifier.padding(end = 10.dp)) {
                        LiquidGlassPillSurface(shape = CircleShape) {
                            IconButton(onClick = { showTopMenu = true }, modifier = Modifier.size(40.dp)) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = strings.exportJson, modifier = Modifier.size(20.dp))
                            }
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false },
                            shape = RoundedCornerShape(22.dp),
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp
                        ) {
                            LiquidGlassCard(
                                shape = RoundedCornerShape(22.dp),
                                modifier = Modifier.width(232.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showTopMenu = false
                                            onExportJson()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.UploadFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = strings.exportJson,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            showTopMenu = false
                                            onImportJson()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(Color(0xFF10B981).copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Download,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = strings.importJson,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            LiquidGlassPillSurface(
                shape = CircleShape,
                tintColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(bottom = 84.dp)
                    .size(58.dp)
                    .clip(CircleShape)
                    .clickable { onCreateShortcut() }
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = strings.newShortcut,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
        ) {
            LiquidGlassPillSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = strings.searchPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    LiquidGlassCard(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = strings.emptyShortcuts,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 110.dp)
                ) {
                    items(filtered, key = { it.id }) { shortcut ->
                        ShortcutTileCard(
                            shortcut = shortcut,
                            isRunning = shortcut.id == runningShortcutId,
                            strings = strings,
                            onRun = { onRunShortcut(shortcut) },
                            onEdit = { onEditShortcut(shortcut) },
                            onDuplicate = { onDuplicateShortcut(shortcut) },
                            onPin = { onPinShortcut(shortcut) },
                            onWriteNfc = { onWriteToNfc(shortcut) },
                            onDelete = { onDeleteShortcut(shortcut) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShortcutTileCard(
    shortcut: Shortcut,
    isRunning: Boolean,
    strings: UiStrings,
    onRun: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onPin: () -> Unit,
    onWriteNfc: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val baseColor = Color(shortcut.colorHex)

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .height(138.dp),
        shape = RoundedCornerShape(24.dp),
        tintColor = baseColor,
        elevation = 8.dp,
        onClick = onRun
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.28f),
                    shape = CircleShape,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isRunning) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = ShortcutIcons.byName(shortcut.iconName),
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                Box {
                    Surface(
                        color = Color.White.copy(alpha = 0.28f),
                        shape = CircleShape,
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable { menuExpanded = true }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = strings.edit,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.edit) },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.run) },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                            onClick = {
                                menuExpanded = false
                                onRun()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (strings.isRu) "Записать на NFC-метку" else "Write to NFC Tag") },
                            leadingIcon = { Icon(Icons.Rounded.Nfc, null) },
                            onClick = {
                                menuExpanded = false
                                onWriteNfc()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.pinToHome) },
                            onClick = {
                                menuExpanded = false
                                onPin()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.duplicate) },
                            onClick = {
                                menuExpanded = false
                                onDuplicate()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(strings.delete, color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Column {
                Text(
                    text = shortcut.name,
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = strings.stepsCount(shortcut.steps.size),
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}
