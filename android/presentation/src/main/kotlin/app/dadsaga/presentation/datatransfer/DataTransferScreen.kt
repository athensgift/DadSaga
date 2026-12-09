package app.dadsaga.presentation.datatransfer

import android.content.ActivityNotFoundException
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.dadsaga.application.MadeSagaCopy
import app.dadsaga.application.PickedFile
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.shared.PageTopBar
import app.dadsaga.presentation.shared.ReadableWidth
import app.dadsaga.presentation.shared.text

/**
 * "Export and import" with its view model (ADR-0109 §8): the system's file picker saves the copy and opens one. While
 * a copy is made, saved, opened or imported, the back arrow is disabled and Back is consumed: Cancel is the way out.
 */
@Composable
fun DataExportRoute(
    viewModel: DataExportViewModel,
    onBack: () -> Unit,
) {
    val export by viewModel.state.collectAsStateWithLifecycle()
    val import by viewModel.importer.state.collectAsStateWithLifecycle()
    val isWorking = export.isWorking || import.isWorking
    BackHandler(onBack = { if (!isWorking) onBack() })
    val save =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(MadeSagaCopy.MEDIA_TYPE)) { uri ->
            uri?.let { viewModel.saveTo(PickedFile(it.toString())) }
        }
    val choose =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importer.picked(PickedFile(it.toString())) }
        }
    DataExportScreen(
        export = export,
        import = import,
        explanation = viewModel.importer.explanation,
        actions =
            DataTransferActions(
                makeCopy = viewModel::export,
                save = { (export as? DataExportState.Exported)?.let { save.launchOrIgnore(it.fileName) } },
                cancelExport = viewModel::cancel,
                chooseCopy = { choose.launchOrIgnore(ANY_FILE) },
                cancelImport = viewModel.importer::cancel,
                confirmImport = viewModel.importer::confirm,
                declineImport = viewModel.importer::decline,
            ),
        onBack = onBack,
    )
}

/** What the page's buttons do; a value, so the screen's tests pass a recorder. */
class DataTransferActions(
    val makeCopy: () -> Unit,
    val save: () -> Unit,
    val cancelExport: () -> Unit,
    val chooseCopy: () -> Unit,
    val cancelImport: () -> Unit,
    val confirmImport: () -> Unit,
    val declineImport: () -> Unit,
)

/**
 * The page, stateless: "Export data" (the explainer, "Make a copy" or its progress, the ready line and "Save", the
 * footer "It has no password…"), then "Import data". One part works at a time: each is disabled while the other works.
 */
@Suppress("LongParameterList") // The two states, the explainer, the actions and the way back.
@Composable
fun DataExportScreen(
    export: DataExportState,
    import: DataImportState,
    explanation: LocalizedText,
    actions: DataTransferActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier,
        containerColor = DSColor.background,
        topBar = {
            PageTopBar(Strings.exportAndImport.text(), onBack, backEnabled = !export.isWorking && !import.isWorking)
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DSSpacing.m.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = ReadableWidth).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(DSSpacing.l.dp),
            ) {
                Spacer(Modifier.height(DSSpacing.s.dp))
                ExportSection(export, enabled = !import.isWorking, actions)
                ImportSection(import, explanation, enabled = !export.isWorking, actions)
                Spacer(Modifier.height(DSSpacing.l.dp))
            }
        }
    }
    (import as? DataImportState.Asking)?.let { ImportQuestion(it.question, actions) }
}

@Composable
private fun ExportSection(
    state: DataExportState,
    enabled: Boolean,
    actions: DataTransferActions,
) {
    TransferSection(Strings.exportData, footer = Strings.copyHasNoPassword) {
        Secondary(Strings.copyExportExplainer)
        when (state) {
            DataExportState.Ready, is DataExportState.Failed -> {
                Button(onClick = actions.makeCopy, enabled = enabled) { Text(Strings.makeACopy.text()) }
            }

            is DataExportState.Exporting -> {
                Working(Strings.makingYourCopy, state.fraction, actions.cancelExport)
            }

            is DataExportState.Exported -> {
                Announced(state.readyLine, DSColor.textPrimary)
                when (val saving = state.saving) {
                    is CopySaving.Saving -> {
                        Working(Strings.savingYourCopy, saving.fraction, actions.cancelExport)
                    }

                    else -> {
                        if (saving == CopySaving.Saved) Announced(Strings.saved, DSColor.textSecondary)
                        Button(onClick = actions.save, enabled = enabled) { Text(Strings.save.text()) }
                        (saving as? CopySaving.Failed)?.let { Announced(it.message, MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        (state as? DataExportState.Failed)?.let { Announced(it.message, MaterialTheme.colorScheme.error) }
    }
}

/**
 * "Import data": the explainer, "Choose a copy" or its progress, and a failure. Shared by the page and onboarding's
 * sheet (ADR-0109 §11).
 */
@Composable
fun ImportSection(
    state: DataImportState,
    explanation: LocalizedText,
    enabled: Boolean,
    actions: DataTransferActions,
    title: LocalizedText? = Strings.importData,
) {
    TransferSection(title) {
        Secondary(explanation)
        when (state) {
            DataImportState.Ready, is DataImportState.Asking, is DataImportState.Failed -> {
                OutlinedButton(onClick = actions.chooseCopy, enabled = enabled) { Text(Strings.chooseACopy.text()) }
            }

            is DataImportState.Opening -> {
                Working(Strings.openingTheCopy, state.fraction, actions.cancelImport)
            }

            DataImportState.Importing -> {
                Working(Strings.importingYourSaga, fraction = null, onCancel = null)
            }
        }
        (state as? DataImportState.Failed)?.let { Announced(it.message, MaterialTheme.colorScheme.error) }
    }
}

/**
 * "Import this copy?", as an alert: every answer is a visible button, and dismissing it is Cancel. "Import" is drawn
 * as a deletion when it replaces a saga.
 */
@Composable
fun ImportQuestion(
    question: DataImportQuestion,
    actions: DataTransferActions,
) {
    val message = listOfNotNull(question.made, question.replaces).map { it.text() }.joinToString("\n\n")
    AlertDialog(
        onDismissRequest = actions.declineImport,
        title = { Text(Strings.importThisCopy.text()) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = actions.confirmImport) {
                Text(
                    Strings.importAction.text(),
                    color = if (question.isDestructive) MaterialTheme.colorScheme.error else DSColor.accent,
                )
            }
        },
        dismissButton = { TextButton(onClick = actions.declineImport) { Text(Strings.cancel.text()) } },
    )
}

/**
 * Onboarding's "Import data" (ADR-0109 §11): the same section in a sheet, which can't be dismissed while it works.
 * Closing it lets go of a copy read but not answered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportSheet(
    viewModel: DataImportViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isWorking by rememberUpdatedState(state.isWorking)
    val sheet = rememberModalBottomSheetState(confirmValueChange = { it != SheetValue.Hidden || !isWorking })
    val choose =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.picked(PickedFile(it.toString())) }
        }
    val actions =
        DataTransferActions(
            makeCopy = {},
            save = {},
            cancelExport = {},
            chooseCopy = { choose.launchOrIgnore(ANY_FILE) },
            cancelImport = viewModel::cancel,
            confirmImport = viewModel::confirm,
            declineImport = viewModel::decline,
        )
    ModalBottomSheet(
        onDismissRequest = { if (!isWorking) onClose() },
        sheetState = sheet,
        containerColor = DSColor.background,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DSSpacing.m.dp)
                .padding(bottom = DSSpacing.l.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        ) {
            Text(
                Strings.importData.text(),
                Modifier.semantics { heading() },
                style = DSFont.headline.style,
                color = DSColor.textPrimary,
            )
            ImportSection(state, viewModel.explanation, enabled = true, actions, title = null)
        }
    }
    (state as? DataImportState.Asking)?.let { ImportQuestion(it.question, actions) }
}

/** A heading, a card and an optional footer, as Settings' sections. */
@Composable
private fun TransferSection(
    title: LocalizedText?,
    footer: LocalizedText? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        if (title != null) {
            Text(
                title.text(),
                Modifier.padding(start = DSSpacing.m.dp).semantics { heading() },
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(DSShape.card)
                .background(DSColor.surface)
                .padding(DSSpacing.m.dp),
            verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
            content = content,
        )
        if (footer != null) {
            Text(
                footer.text(),
                Modifier.padding(horizontal = DSSpacing.m.dp),
                style = DSFont.caption.style,
                color = DSColor.textSecondary,
            )
        }
    }
}

@Composable
private fun Secondary(text: LocalizedText) {
    Text(text.text(), style = DSFont.body.style, color = DSColor.textSecondary)
}

/** A line TalkBack hears as it appears, iOS's announcement: the ready line, "Saved" and each failure. */
@Composable
private fun Announced(
    text: LocalizedText,
    color: Color,
) {
    Text(
        text.text(),
        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = DSFont.body.style,
        color = color,
    )
}

/** What is working, its progress when it has one, and Cancel when it can stop. */
@Composable
private fun Working(
    title: LocalizedText,
    fraction: Double?,
    onCancel: (() -> Unit)?,
) {
    Text(title.text(), style = DSFont.body.style, color = DSColor.textPrimary)
    if (fraction != null) {
        LinearProgressIndicator(progress = { fraction.toFloat() }, modifier = Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
    if (onCancel != null) OutlinedButton(onClick = onCancel) { Text(Strings.cancel.text()) }
}

/** The system's file picker; a phone without one (none is known) leaves the button doing nothing. */
private fun <I> ActivityResultLauncher<I>.launchOrIgnore(input: I) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
    }
}

/** Any file: an iPhone's copy must be pickable to be refused in calm words (ADR-0091's deferral). */
private val ANY_FILE = arrayOf("*/*")
