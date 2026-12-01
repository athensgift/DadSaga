package app.dadsaga.showcase

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.DSColor
import app.dadsaga.designsystem.DSFont
import app.dadsaga.designsystem.DSShape
import app.dadsaga.designsystem.DSSpacing
import app.dadsaga.designsystem.DSTint
import app.dadsaga.designsystem.DadSagaTheme
import app.dadsaga.designsystem.style

/**
 * The design system drawn on the emulator, in the debug build only (ADR-0092 §7): the grounds with their text, the
 * tints, Material's button and a sheet on the theme. The sample texts are literals here, as iOS's `#Preview` texts are,
 * and never ship. The shared components join it in 2.4a-ii.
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
        Grounds()
        Tints()
        Button(onClick = { sheetOpen = true }, modifier = Modifier.fillMaxWidth(), contentPadding = buttonPadding) {
            Text("Άνοιξε το φύλλο", style = DSFont.headline.style)
        }
        Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth(), contentPadding = buttonPadding) {
            Text("Disabled", style = DSFont.headline.style)
        }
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
                Button(
                    onClick = { sheetOpen = false },
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = buttonPadding,
                ) { Text("Συνέχεια", style = DSFont.headline.style) }
            }
        }
    }
}

private val buttonPadding = PaddingValues(horizontal = DSSpacing.l.dp, vertical = DSSpacing.m.dp)

@Composable
private fun Grounds() {
    Column(
        modifier = Modifier.fillMaxWidth().background(DSColor.surface, DSShape.card).padding(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.xs.dp),
    ) {
        Text("Νυχτερινή βάρδια", style = DSFont.headline.style, color = DSColor.textPrimary)
        Text(
            "Ανάλαβε μια ολόκληρη νυχτερινή βάρδια. Take a whole night shift.",
            style = DSFont.subheadline.style,
            color = DSColor.textSecondary,
        )
        Text("Υπομονή · Patience", style = DSFont.caption.style, color = DSColor.textSecondary)
        Text("BOSS", style = DSFont.badge.style, color = DSColor.boss)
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
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        for ((name, tint) in tints) {
            Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
                Box(Modifier.size(TILE.dp).background(tint, DSShape.tile))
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

private const val TILE = 36
