package app.dadsaga.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.style
import app.dadsaga.presentation.shared.text
import java.util.UUID

/**
 * The dad and his children, his lines, and his level, title and skills under them (iOS's `heroPanel` on a phone,
 * ADR-0098 §7). One column on every window: no pane beside it. The dad and the child shown cheer with each
 * celebration, [celebrationID] (ADR-0100 §6).
 */
@Composable
internal fun HeroPanel(
    content: HomeContent,
    celebrationID: Int?,
    onSelectChild: (UUID) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FamilyStage(content, celebrationID, onSelectChild, Modifier.padding(top = DSSpacing.xl.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The primary colour: several hero colours are below 3:1 as text (ADR-0033).
            Text(
                content.companionLine.text(),
                style = DSFont.headline.style,
                color = DSColor.textPrimary,
                textAlign = TextAlign.Center,
            )
            content.heroTagline?.let {
                Text(
                    it.text(),
                    style = DSFont.subheadline.style,
                    color = DSColor.textSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }
        StandingPanel(content.title, content.skills)
    }
}
