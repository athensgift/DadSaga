package app.dadsaga.showcase

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.CardTitle
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.DSTint
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.designsystem.IconTile
import app.dadsaga.designsystem.PrimaryButton
import app.dadsaga.designsystem.QuestCard
import app.dadsaga.designsystem.QuestCardStyle
import app.dadsaga.designsystem.R
import app.dadsaga.designsystem.style

/**
 * The design system drawn on the emulator, in the debug build only (ADR-0092 §7): the shared components, the tints, the
 * grounds with their text and a sheet on the theme. The sample texts are literals here, as iOS's `#Preview` texts are,
 * and never ship.
 */
class ShowcaseActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { DadSagaTheme { ShowcaseScreen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShowcaseScreen() {
    var sheetOpen by remember { mutableStateOf(false) }
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DSColor.background)
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
    ) {
        Text("DadSaga", style = DSFont.largeTitle.style, color = DSColor.textPrimary)
        Cards(onOpen = { sheetOpen = true })
        Layouts()
        Tints()
        PrimaryButton("Άνοιξε το φύλλο", onClick = { sheetOpen = true })
        PrimaryButton("Disabled", onClick = {}, enabled = false)
    }
    if (sheetOpen) {
        ModalBottomSheet(onDismissRequest = { sheetOpen = false }) {
            Column(
                modifier = Modifier.padding(DSSpacing.m.dp),
                verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
            ) {
                Text("Ο Πρώτος Πυρετός", style = DSFont.title.style, color = DSColor.textPrimary)
                Text(
                    "A sheet draws on the surface ground, with Material's handle and corners.",
                    style = DSFont.subheadline.style,
                    color = DSColor.textSecondary,
                )
                PrimaryButton("Συνέχεια", onClick = { sheetOpen = false })
            }
        }
    }
}

/** iOS's `#Preview("Components")` pair, and an English card with a long title. */
@Composable
private fun Cards(onOpen: () -> Unit) {
    val checkCircle = painterResource(R.drawable.symbol_check_circle_fill)
    val lightbulb = painterResource(R.drawable.symbol_lightbulb_fill)
    QuestCard(
        title = "Νυχτερινή βάρδια",
        subtitle = "Ανάλαβε μια ολόκληρη νυχτερινή βάρδια.",
        icon = checkCircle,
        onClick = onOpen,
        footnote = "Το έκανες 1 φορά",
        hint = "Ο καναπές είναι παγίδα",
        skill = "Υπομονή",
    )
    QuestCard(
        title = "Ο Πρώτος Πυρετός",
        subtitle = "Δεν είσαι μόνος.",
        icon = lightbulb,
        onClick = onOpen,
        badge = "BOSS",
        style = QuestCardStyle.BOSS,
    )
    QuestCard(
        title = "The first fever, and the long night after it",
        subtitle = "You're not alone. Not clickable: no ripple, no button.",
        icon = lightbulb,
        badge = "BOSS",
        style = QuestCardStyle.BOSS,
        hint = "Keep the room cool",
    )
}

@Composable
private fun Layouts() {
    Column(
        modifier = Modifier.fillMaxWidth().background(DSColor.surface, DSShape.card).padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
    ) {
        CardTitle("CardTitle with a badge", DSColor.legendary, badge = "LEGENDARY")
        AdaptiveStack(DSSpacing.m.dp) {
            Text("AdaptiveStack", style = DSFont.body.style, color = DSColor.textPrimary)
            Text(
                "fills the rest, or the width once stacked",
                modifier = Modifier.fillRest(),
                style = DSFont.subheadline.style,
                color = DSColor.textSecondary,
            )
        }
    }
}

@Composable
private fun Tints() {
    val tints =
        listOf(
            "accent" to DSColor.accent,
            "xp" to DSColor.xp,
            "legendary" to DSColor.legendary,
            "boss" to DSColor.boss,
        )
    val icon = painterResource(R.drawable.symbol_check_circle_fill)
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        for ((name, tint) in tints) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(icon, tint)
                Text(
                    name,
                    style = DSFont.body.style,
                    color = tint,
                    modifier =
                        Modifier
                            .background(tint.copy(alpha = DSTint.washOpacity.toFloat()), DSShape.tile)
                            .padding(horizontal = DSSpacing.s.dp),
                )
                Text(
                    name,
                    style = DSFont.body.style,
                    color = DSColor.onTint,
                    modifier = Modifier.background(tint, DSShape.tile).padding(horizontal = DSSpacing.s.dp),
                )
            }
        }
        Text(
            "Photo label",
            style = DSFont.caption.style,
            color = DSColor.onPhoto,
            modifier =
                Modifier
                    .background(Color.White)
                    .background(DSColor.photoLabelGround)
                    .padding(DSSpacing.xs.dp),
        )
    }
}
