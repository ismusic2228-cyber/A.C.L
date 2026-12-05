package com.flowshortcuts.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.flowshortcuts.app.domain.catalog.ActionCatalog
import com.flowshortcuts.app.domain.catalog.ParamInputType
import com.flowshortcuts.app.domain.catalog.ParamSpec
import com.flowshortcuts.app.domain.catalog.VariableCatalog
import com.flowshortcuts.app.domain.catalog.VariableDescriptor
import com.flowshortcuts.app.domain.model.ActionCategory
import com.flowshortcuts.app.domain.model.ActionStep
import com.flowshortcuts.app.domain.model.ActionType
import com.flowshortcuts.app.domain.model.Shortcut
import com.flowshortcuts.app.system.InstalledAppInfo
import com.flowshortcuts.app.system.SystemIntegrationHelper
import com.flowshortcuts.app.ui.ShortcutIcons
import com.flowshortcuts.app.ui.UiStrings
import com.flowshortcuts.app.ui.components.TunnelConfigSelector
import com.flowshortcuts.app.ui.theme.LiquidGlassCard
import com.flowshortcuts.app.ui.theme.LiquidGlassPillSurface
import com.flowshortcuts.app.ui.theme.ShortcutPalette

private enum class BranchTarget {
    ROOT,
    THEN,
    ELSE
}

private data class AddTarget(
    val parentStepId: String?,
    val branch: BranchTarget
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShortcutEditorScreen(
    initialShortcut: Shortcut,
    allShortcuts: List<Shortcut>,
    strings: UiStrings,
    onSave: (Shortcut) -> Unit,
    onRunPreview: (Shortcut) -> Unit,
    onBack: () -> Unit
) {
    var draft by remember(initialShortcut.id) { mutableStateOf(initialShortcut) }
    var activeAddTarget by remember { mutableStateOf<AddTarget?>(null) }

    val context = LocalContext.current
    val installedApps = remember { SystemIntegrationHelper.getLaunchableApps(context) }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.close)
                    }
                },
                title = {
                    Text(
                        text = draft.name.ifBlank { strings.newShortcut },
                        maxLines = 1
                    )
                },
                actions = {
                    IconButton(onClick = { onRunPreview(draft) }) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = strings.run)
                    }
                    TextButton(onClick = {
                        val cleaned = draft.copy(
                            name = draft.name.trim().ifEmpty { strings.newShortcut }
                        )
                        onSave(cleaned)
                    }) {
                        Text(strings.save, fontWeight = FontWeight.Bold)
                    }
                }
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                LiquidGlassPillSurface(
                    shape = RoundedCornerShape(26.dp),
                    tintColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .clickable { activeAddTarget = AddTarget(null, BranchTarget.ROOT) }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.addAction, color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ShortcutHeaderEditor(
                    shortcut = draft,
                    strings = strings,
                    onChange = { draft = it }
                )
            }

            if (draft.steps.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (strings.isRu) {
                                "Добавьте первый блок действия кнопкой ниже. Блоки выполняются сверху вниз и передают результат дальше через переменную «Результат прошлого шага» ({{PreviousOutput}})."
                            } else {
                                "Tap 'Add Action' below to start building your workflow. Steps run top-to-bottom and pass data via 'Previous step result' ({{PreviousOutput}})."
                            },
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                itemsIndexed(draft.steps, key = { _, s -> s.id }) { index, step ->
                    ActionStepCard(
                        step = step,
                        index = index,
                        totalCount = draft.steps.size,
                        depth = 0,
                        strings = strings,
                        installedApps = installedApps,
                        allShortcuts = allShortcuts,
                        onUpdate = { updatedStep ->
                            draft = draft.copy(steps = replaceStep(draft.steps, step.id, updatedStep))
                        },
                        onMoveUp = {
                            draft = draft.copy(steps = moveStep(draft.steps, index, index - 1))
                        },
                        onMoveDown = {
                            draft = draft.copy(steps = moveStep(draft.steps, index, index + 1))
                        },
                        onDelete = {
                            draft = draft.copy(steps = removeStep(draft.steps, step.id))
                        },
                        onRequestAddChild = { parentId, branch ->
                            activeAddTarget = AddTarget(parentId, branch)
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    activeAddTarget?.let { target ->
        ActionPickerBottomSheet(
            strings = strings,
            onDismiss = { activeAddTarget = null },
            onSelectAction = { type ->
                val newStep = ActionCatalog.createDefaultStep(type)
                draft = if (target.parentStepId == null) {
                    draft.copy(steps = draft.steps + newStep)
                } else {
                    draft.copy(
                        steps = addChildStep(
                            steps = draft.steps,
                            parentId = target.parentStepId,
                            branch = target.branch,
                            newChild = newStep
                        )
                    )
                }
                activeAddTarget = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutHeaderEditor(
    shortcut: Shortcut,
    strings: UiStrings,
    onChange: (Shortcut) -> Unit
) {
    LiquidGlassCard(
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = shortcut.name,
                onValueChange = { onChange(shortcut.copy(name = it)) },
                label = { Text(strings.shortcutName) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Color selector
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortcutPalette.forEach { hex ->
                    val selected = shortcut.colorHex == hex
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .then(
                                if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { onChange(shortcut.copy(colorHex = hex)) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Icon selector
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ShortcutIcons.selectableIcons.forEach { (iconKey, vector) ->
                    val selected = shortcut.iconName == iconKey
                    Surface(
                        color = if (selected) Color(shortcut.colorHex) else MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onChange(shortcut.copy(iconName = iconKey)) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                vector,
                                contentDescription = iconKey,
                                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Integration toggles
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = shortcut.showInWidget,
                    onClick = { onChange(shortcut.copy(showInWidget = !shortcut.showInWidget)) },
                    label = { Text(strings.showInWidget) }
                )
                FilterChip(
                    selected = shortcut.showInShareSheet,
                    onClick = { onChange(shortcut.copy(showInShareSheet = !shortcut.showInShareSheet)) },
                    label = { Text(strings.showInShareSheet) }
                )
                FilterChip(
                    selected = shortcut.isQuickTileTarget,
                    onClick = { onChange(shortcut.copy(isQuickTileTarget = !shortcut.isQuickTileTarget)) },
                    label = { Text(strings.quickTile) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionStepCard(
    step: ActionStep,
    index: Int,
    totalCount: Int,
    depth: Int,
    strings: UiStrings,
    installedApps: List<InstalledAppInfo>,
    allShortcuts: List<Shortcut>,
    onUpdate: (ActionStep) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit,
    onRequestAddChild: (parentId: String, branch: BranchTarget) -> Unit
) {
    val meta = ActionCatalog.get(step.type)
    val accent = Color(meta.colorHex)
    var activeParamKeyForVariable by remember { mutableStateOf<String?>(null) }

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        elevation = if (depth == 0) 6.dp else 1.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Colored header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = accent,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ShortcutIcons.forAction(step.type),
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meta.title(strings.isRu),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (index > 0) {
                    IconButton(onClick = onMoveUp, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                if (index < totalCount - 1) {
                    IconButton(onClick = onMoveDown, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Rounded.Delete,
                        contentDescription = strings.delete,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                meta.params.forEach { spec ->
                    val currentValue = step.parameters[spec.key] ?: spec.defaultValue
                    ParameterField(
                        spec = spec,
                        value = currentValue,
                        isRu = strings.isRu,
                        strings = strings,
                        installedApps = installedApps,
                        allShortcuts = allShortcuts,
                        associatedPackage = step.parameters["packageName"].orEmpty(),
                        onValueChange = { newVal ->
                            onUpdate(step.copy(parameters = step.parameters + (spec.key to newVal)))
                        },
                        onFocusForVariables = {
                            activeParamKeyForVariable = spec.key
                        }
                    )
                }

                // Quick variable insertion chips for text parameters
                val textParams = meta.params.filter {
                    it.inputType == ParamInputType.TEXT || it.inputType == ParamInputType.MULTILINE_TEXT
                }
                var showVariablesHelp by remember { mutableStateOf(false) }
                if (textParams.isNotEmpty()) {
                    val targetKey = activeParamKeyForVariable ?: textParams.first().key
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.variablesInsert,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        VariableCatalog.quickChips.forEach { variable ->
                            AssistChip(
                                onClick = {
                                    val prev = step.parameters[targetKey].orEmpty()
                                    onUpdate(step.copy(parameters = step.parameters + (targetKey to (prev + variable.token))))
                                },
                                label = {
                                    Text(
                                        text = variable.label(strings.isRu),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                        AssistChip(
                            onClick = { showVariablesHelp = true },
                            label = {
                                Text(
                                    text = if (strings.isRu) "Все переменные (?)" else "All variables (?)",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }

                if (showVariablesHelp) {
                    VariableReferenceDialog(
                        isRu = strings.isRu,
                        strings = strings,
                        onInsert = { variable ->
                            val targetKey = activeParamKeyForVariable ?: textParams.firstOrNull()?.key
                            if (targetKey != null) {
                                val prev = step.parameters[targetKey].orEmpty()
                                onUpdate(step.copy(parameters = step.parameters + (targetKey to (prev + variable.token))))
                            }
                            showVariablesHelp = false
                        },
                        onDismiss = { showVariablesHelp = false }
                    )
                }

                if (meta.producesOutput) {
                    OutlinedTextField(
                        value = step.outputVariableName.orEmpty(),
                        onValueChange = {
                            onUpdate(step.copy(outputVariableName = it.ifBlank { null }))
                        },
                        label = { Text(strings.outputVarLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Nested children blocks for If / Repeat / ForEach
                if (step.type.hasChildren) {
                    val branchTitle = if (step.type == ActionType.IF_CONDITION) strings.branchThen else strings.branchBody
                    NestedBranchSection(
                        title = branchTitle,
                        accent = accent,
                        children = step.children,
                        depth = depth,
                        strings = strings,
                        installedApps = installedApps,
                        allShortcuts = allShortcuts,
                        onUpdateChildren = { updated -> onUpdate(step.copy(children = updated)) },
                        onRequestAddChild = { branchTarget ->
                            onRequestAddChild(step.id, branchTarget)
                        },
                        branchTarget = BranchTarget.THEN,
                        onForwardNestedAdd = onRequestAddChild
                    )
                }

                if (step.type.hasElseBranch) {
                    NestedBranchSection(
                        title = strings.branchElse,
                        accent = Color(0xFF64748B),
                        children = step.elseChildren,
                        depth = depth,
                        strings = strings,
                        installedApps = installedApps,
                        allShortcuts = allShortcuts,
                        onUpdateChildren = { updated -> onUpdate(step.copy(elseChildren = updated)) },
                        onRequestAddChild = { branchTarget ->
                            onRequestAddChild(step.id, branchTarget)
                        },
                        branchTarget = BranchTarget.ELSE,
                        onForwardNestedAdd = onRequestAddChild
                    )
                }
            }
        }
    }
}

@Composable
private fun NestedBranchSection(
    title: String,
    accent: Color,
    children: List<ActionStep>,
    depth: Int,
    strings: UiStrings,
    installedApps: List<InstalledAppInfo>,
    allShortcuts: List<Shortcut>,
    onUpdateChildren: (List<ActionStep>) -> Unit,
    onRequestAddChild: (BranchTarget) -> Unit,
    branchTarget: BranchTarget,
    onForwardNestedAdd: (parentId: String, branch: BranchTarget) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent
        )
        children.forEachIndexed { idx, child ->
            ActionStepCard(
                step = child,
                index = idx,
                totalCount = children.size,
                depth = depth + 1,
                strings = strings,
                installedApps = installedApps,
                allShortcuts = allShortcuts,
                onUpdate = { updated ->
                    onUpdateChildren(children.map { if (it.id == child.id) updated else it })
                },
                onMoveUp = { onUpdateChildren(moveStep(children, idx, idx - 1)) },
                onMoveDown = { onUpdateChildren(moveStep(children, idx, idx + 1)) },
                onDelete = { onUpdateChildren(children.filterNot { it.id == child.id }) },
                onRequestAddChild = onForwardNestedAdd
            )
        }
        OutlinedButton(
            onClick = { onRequestAddChild(branchTarget) },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.addAction)
        }
    }
}

@Composable
fun ParameterField(
    spec: ParamSpec,
    value: String,
    isRu: Boolean,
    strings: UiStrings,
    installedApps: List<InstalledAppInfo>,
    allShortcuts: List<Shortcut>,
    associatedPackage: String = "",
    onValueChange: (String) -> Unit,
    onFocusForVariables: () -> Unit = {}
) {
    val label = if (isRu) spec.labelRu else spec.labelEn
    when (spec.inputType) {
        ParamInputType.TEXT, ParamInputType.MULTILINE_TEXT -> {
            val tokenExplanation = remember(value, isRu) {
                VariableCatalog.explainTokensIn(value, isRu)
            }
            OutlinedTextField(
                value = value,
                onValueChange = {
                    onFocusForVariables()
                    onValueChange(it)
                },
                label = { Text(label) },
                supportingText = tokenExplanation?.let { explanation ->
                    {
                        Text(
                            text = explanation,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                singleLine = spec.inputType == ParamInputType.TEXT,
                maxLines = if (spec.inputType == ParamInputType.MULTILINE_TEXT) 5 else 1,
                modifier = Modifier.fillMaxWidth()
            )
        }

        ParamInputType.NUMBER -> {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        }

        ParamInputType.SELECT -> {
            var expanded by remember { mutableStateOf(false) }
            val currentLabel = spec.options.firstOrNull { it.first == value }?.second ?: value
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(currentLabel, style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }
                }
                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    spec.options.forEach { (optValue, optLabel) ->
                        DropdownMenuItem(
                            text = { Text(optLabel) },
                            onClick = {
                                onValueChange(optValue)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        ParamInputType.APP_PICKER -> {
            var showPicker by remember { mutableStateOf(false) }
            val appLabel = installedApps.firstOrNull { it.packageName == value }?.label ?: value
            OutlinedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showPicker = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = appLabel.ifBlank { strings.pickApp },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                }
            }
            if (showPicker) {
                AppPickerDialog(
                    apps = installedApps,
                    strings = strings,
                    onSelect = {
                        onValueChange(it.packageName)
                        showPicker = false
                    },
                    onDismiss = { showPicker = false }
                )
            }
        }

        ParamInputType.SHORTCUT_PICKER -> {
            var expanded by remember { mutableStateOf(false) }
            val scName = allShortcuts.firstOrNull { it.id == value }?.name ?: strings.pickShortcut
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(scName, style = MaterialTheme.typography.bodyMedium)
                        }
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    allShortcuts.forEach { sc ->
                        DropdownMenuItem(
                            text = { Text(sc.name) },
                            onClick = {
                                onValueChange(sc.id)
                                expanded = false
                            }
                        )
                    }
                }
            }
        }

        ParamInputType.TUNNEL_PICKER -> {
            TunnelConfigSelector(
                targetPackage = associatedPackage,
                value = value,
                label = label,
                isRu = isRu,
                onValueChange = onValueChange
            )
        }
    }
}

@Composable
fun AppPickerDialog(
    apps: List<InstalledAppInfo>,
    strings: UiStrings,
    onlyVpnDefault: Boolean = false,
    onSelect: (InstalledAppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf("") }
    var onlyVpn by remember { mutableStateOf(onlyVpnDefault) }
    val filtered = remember(apps, filter, onlyVpn) {
        apps.filter { app ->
            val matchesVpn = !onlyVpn || app.isVpnLikely
            val matchesText = filter.isBlank() ||
                app.label.contains(filter, ignoreCase = true) ||
                app.packageName.contains(filter, ignoreCase = true)
            matchesVpn && matchesText
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.pickApp) },
        text = {
            Column(modifier = Modifier.height(400.dp)) {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    placeholder = { Text(strings.searchPlaceholder) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !onlyVpn,
                        onClick = { onlyVpn = false },
                        label = { Text(if (strings.isRu) "Все приложения" else "All Apps") }
                    )
                    FilterChip(
                        selected = onlyVpn,
                        onClick = { onlyVpn = true },
                        label = { Text("VPN") }
                    )
                }
                Spacer(Modifier.height(6.dp))
                LazyColumn {
                    items(filtered, key = { it.packageName }) { app ->
                        val bitmap = remember(app.packageName) {
                            runCatching { app.icon?.toBitmap(72, 72)?.asImageBitmap() }.getOrNull()
                        }
                        ListItem(
                            leadingContent = {
                                if (bitmap != null) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = app.label,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                }
                            },
                            headlineContent = { Text(app.label) },
                            supportingContent = { Text(app.packageName, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.clickable { onSelect(app) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActionPickerBottomSheet(
    strings: UiStrings,
    onDismiss: () -> Unit,
    onSelectAction: (ActionType) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ActionCategory?>(null) }

    val items = remember(search, selectedCategory, strings.isRu) {
        ActionCatalog.all.filter { meta ->
            val matchesCat = selectedCategory == null || meta.category == selectedCategory
            val matchesSearch = search.isBlank() ||
                meta.title(strings.isRu).contains(search, ignoreCase = true) ||
                meta.description(strings.isRu).contains(search, ignoreCase = true)
            matchesCat && matchesSearch
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = strings.addAction,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(strings.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(if (strings.isRu) "Все" else "All") }
                )
                ActionCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(strings.categoryLabel(cat)) }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            LazyColumn(
                modifier = Modifier.height(380.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items, key = { it.type.name }) { meta ->
                    ListItem(
                        leadingContent = {
                            Surface(
                                color = Color(meta.colorHex),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        ShortcutIcons.forAction(meta.type),
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        },
                        headlineContent = { Text(meta.title(strings.isRu), fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(meta.description(strings.isRu), maxLines = 2) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectAction(meta.type) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VariableReferenceDialog(
    isRu: Boolean,
    strings: UiStrings,
    onInsert: (VariableDescriptor) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isRu) "Справка по переменным" else "Variables Guide") },
        text = {
            LazyColumn(modifier = Modifier.height(380.dp)) {
                items(VariableCatalog.all, key = { it.key }) { variable ->
                    ListItem(
                        headlineContent = {
                            Text(
                                text = variable.label(isRu),
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        supportingContent = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = variable.description(isRu),
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = variable.token,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        modifier = Modifier.clickable { onInsert(variable) }
                    )
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

private fun moveStep(list: List<ActionStep>, from: Int, to: Int): List<ActionStep> {
    if (from !in list.indices || to !in list.indices || from == to) return list
    val mutable = list.toMutableList()
    val item = mutable.removeAt(from)
    mutable.add(to, item)
    return mutable
}

private fun replaceStep(list: List<ActionStep>, targetId: String, replacement: ActionStep): List<ActionStep> {
    return list.map { step ->
        if (step.id == targetId) replacement
        else step.copy(
            children = replaceStep(step.children, targetId, replacement),
            elseChildren = replaceStep(step.elseChildren, targetId, replacement)
        )
    }
}

private fun removeStep(list: List<ActionStep>, targetId: String): List<ActionStep> {
    return list.filterNot { it.id == targetId }.map { step ->
        step.copy(
            children = removeStep(step.children, targetId),
            elseChildren = removeStep(step.elseChildren, targetId)
        )
    }
}

private fun addChildStep(
    steps: List<ActionStep>,
    parentId: String,
    branch: BranchTarget,
    newChild: ActionStep
): List<ActionStep> {
    return steps.map { step ->
        if (step.id == parentId) {
            when (branch) {
                BranchTarget.ELSE -> step.copy(elseChildren = step.elseChildren + newChild)
                else -> step.copy(children = step.children + newChild)
            }
        } else {
            step.copy(
                children = addChildStep(step.children, parentId, branch, newChild),
                elseChildren = addChildStep(step.elseChildren, parentId, branch, newChild)
            )
        }
    }
}
