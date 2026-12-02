package app.dadsaga.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.IconLabel
import app.dadsaga.presentation.R
import app.dadsaga.presentation.shared.text

/**
 * The dad's level and title, then his four skills, in one panel on the surface (iOS's `StandingPanel`, ADR-0059 §3).
 * No bar, no total and no next title (ADR-0006).
 */
@Composable
internal fun StandingPanel(
    title: TitleLine?,
    skills: SkillMarks,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .background(DSColor.surface, DSShape.card)
            .padding(horizontal = DSSpacing.m.dp, vertical = DSSpacing.s.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        title?.let { TitleLine(it) }
        SkillMarks(skills)
    }
}

/**
 * "Επίπεδο 4 · Σίγουρα χέρια" with `workspace_premium`, Material Symbols having no laurel (ADR-0098 §9). TalkBack hears
 * a comma for the dot.
 */
@Composable
private fun TitleLine(title: TitleLine) {
    val spoken = title.spoken.text()
    IconLabel(
        title.text.text(),
        painterResource(R.drawable.symbol_workspace_premium_fill),
        DSColor.textPrimary,
        Modifier.clearAndSetSemantics { contentDescription = spoken },
        font = DSFont.headline,
        textAlign = TextAlign.Center,
    )
}
