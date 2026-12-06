package app.dadsaga.presentation.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.localization.Strings
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.PhotoLoader
import app.dadsaga.presentation.shared.PhotoViewerRequest
import app.dadsaga.presentation.shared.text

/**
 * A first's sheet (ADR-0104 §1, §8), iOS's `MomentSheet`: the grid, with Close and the child's name, then a first's
 * page pushed over it, with a back arrow named after the child and "👣 First steps". A recorded first's page is the
 * root, with Close.
 */
@Composable
internal fun MomentSheetContent(
    capture: MomentCapture,
    sheet: HomeSheet,
    saving: Boolean,
    photos: PhotoLoader,
    actions: HomeActions,
    onOpen: (PhotoViewerRequest) -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        val details = capture.step as? MomentStep.Details
        if (sheet.isNewMomentPage) {
            TopRow(
                icon = R.drawable.symbol_arrow_back,
                label = capture.title.text(),
                title =
                    details
                        ?.page
                        ?.title
                        ?.text()
                        .orEmpty(),
                enabled = !saving,
                onClick = actions::backToFirsts,
            )
        } else {
            TopRow(
                icon = R.drawable.symbol_close,
                label = Strings.close.text(),
                title = (details?.page?.title ?: capture.title).text(),
                enabled = !saving,
                onClick = actions::dismissSheet,
            )
        }
        // The grid and a page are two steps: a page slides over the grid and back as iOS's navigation does.
        AnimatedContent(
            capture.step,
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
            label = "moment step",
            contentKey = { it is MomentStep.Choice },
        ) { step ->
            if (step is MomentStep.Choice) {
                MomentChoiceGrid(step.firsts, enabled = !saving, onPick = actions::pickFirst)
            } else if (step is MomentStep.Details) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MomentPageView(step, sheet, saving, photos, actions, onOpen)
                }
            }
        }
    }
}

/** The sheet's top row: its one way out at the start, then the inline title. */
@Composable
private fun TopRow(
    icon: Int,
    label: String,
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = DSSpacing.s.dp),
        horizontalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(painterResource(icon), contentDescription = label)
        }
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = DSFont.headline.style,
            color = DSColor.textPrimary,
        )
    }
}
