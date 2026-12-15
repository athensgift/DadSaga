package app.dadsaga.showcase

import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.dadsaga.designsystem.AdaptiveStack
import app.dadsaga.designsystem.CardTitle
import app.dadsaga.designsystem.CelebrationBurst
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
import app.dadsaga.heroart.AvatarSkin
import app.dadsaga.heroart.ChildAvatar
import app.dadsaga.heroart.ChildAvatarDefaults
import app.dadsaga.heroart.ChildGender
import app.dadsaga.heroart.ChildStage
import app.dadsaga.heroart.HeroArtReference
import app.dadsaga.heroart.HeroAvatar
import app.dadsaga.heroart.HeroAvatarDefaults
import app.dadsaga.heroart.HeroFeatures
import app.dadsaga.heroart.HeroItem
import app.dadsaga.heroart.HeroItemIcon
import app.dadsaga.heroart.HeroStyle

/**
 * The design system drawn on the emulator, in the debug build only (ADR-0092 §7): the family moving (ADR-0095),
 * the heroes (ADR-0093 §7), the children and the reference set beside iOS's images of it (ADR-0094 §5), the shared
 * components, the tints, the grounds with their text and a sheet on the theme. The sample texts are literals here, as
 * iOS's `#Preview` texts are, and never ship.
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
    // Lazy, so only what is on screen is composed and only it moves, as on a real screen (ADR-0095).
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .background(DSColor.background)
                .safeDrawingPadding(),
        contentPadding = PaddingValues(DSSpacing.m.dp),
        verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp),
    ) {
        item { Text("DadSaga", style = DSFont.largeTitle.style, color = DSColor.textPrimary) }
        item { Section { Family() } }
        item { Section { Heroes() } }
        item { Section { Children() } }
        item { Section { ReferenceSet() } }
        item { Section { Cards(onOpen = { sheetOpen = true }) } }
        item { Section { Layouts() } }
        item { Section { Burst() } }
        item { Section { Tints() } }
        item {
            Section {
                PrimaryButton("Άνοιξε το φύλλο", onClick = { sheetOpen = true })
                PrimaryButton("Disabled", onClick = {}, enabled = false)
            }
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
                PrimaryButton("Συνέχεια", onClick = { sheetOpen = false })
            }
        }
    }
}

/** One item of the list, its parts stacked as the screen's column stacked them. */
@Composable
private fun Section(content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.m.dp)) { content() }
}

/**
 * The family moving (ADR-0095): Super Dad and a child of each stage on one ground line, idling in step, the children
 * 0.7 s ahead. "Cheer" raises one trigger for all of them, and the dad cheers on a tap too.
 */
@Composable
private fun Family() {
    var cheers by remember { mutableIntStateOf(0) }
    val dadSize = 160.dp
    val childSize = 100.dp
    Text("Family", style = DSFont.title.style, color = DSColor.textPrimary)
    Row(verticalAlignment = Alignment.Bottom) {
        // Each lifted by its own ground inset, so every pair of feet stands on the same line.
        HeroAvatar(
            HeroStyle.HERO,
            Modifier.offset(y = HeroAvatarDefaults.groundInset(dadSize)),
            size = dadSize,
            cheerTrigger = cheers,
        )
        ChildStage.entries.forEach { stage ->
            ChildAvatar(
                stage,
                ChildGender.GIRL,
                AvatarSkin.MEDIUM,
                Modifier.offset(y = ChildAvatarDefaults.groundInset(childSize)),
                size = childSize,
                cheerTrigger = cheers,
            )
        }
    }
    PrimaryButton("Cheer", onClick = { cheers += 1 })
}

/**
 * The dad drawn from his description (ADR-0093 §7): the six styles at rest, iOS's "Looks" preview on medium skin, the
 * standard and the legendary gear, the six styles small, then the wardrobe's item icons.
 */
@Composable
private fun Heroes() {
    Text("Heroes", style = DSFont.title.style, color = DSColor.textPrimary)
    HeroGrid(HeroStyle.entries) { HeroAvatar(it, size = 120.dp) }
    HeroGrid(HeroStyle.entries.zip(LOOKS)) { (style, look) ->
        HeroAvatar(style, size = 120.dp, skin = AvatarSkin.MEDIUM, features = look)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp)) {
        HeroAvatar(
            HeroStyle.STRONG,
            size = 160.dp,
            items = HeroItem.entries.filter { it.tier == HeroItem.Tier.STANDARD },
            medals = 2,
        )
        HeroAvatar(
            HeroStyle.FIXER,
            size = 160.dp,
            items = HeroItem.entries.filter { it.tier == HeroItem.Tier.LEGENDARY },
            medals = 4,
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        HeroStyle.entries.forEach { HeroAvatar(it, size = 56.dp) }
    }
    // The wardrobe's eight icons at its size (ADR-0108 §6), standard above legendary, to compare with the simulator.
    for (tier in HeroItem.Tier.entries) {
        Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp)) {
            HeroItem.entries.filter { it.tier == tier }.forEach { HeroItemIcon(it, size = 60.dp) }
        }
    }
}

/** iOS's "Looks" preview, one per style. */
private val LOOKS =
    listOf(
        HeroFeatures.STANDARD,
        HeroFeatures(
            HeroFeatures.Hair.CURLY,
            HeroFeatures.HairColor.RED,
            HeroFeatures.Beard.SHORT,
            HeroFeatures.Glasses.ROUND,
        ),
        HeroFeatures(
            HeroFeatures.Hair.AFRO,
            HeroFeatures.HairColor.BLACK,
            HeroFeatures.Beard.GOATEE,
            HeroFeatures.Glasses.OFF,
        ),
        HeroFeatures(
            HeroFeatures.Hair.TURBAN,
            HeroFeatures.HairColor.SALT_AND_PEPPER,
            HeroFeatures.Beard.LONG,
        ),
        HeroFeatures(
            HeroFeatures.Hair.BRAIDS,
            HeroFeatures.HairColor.BLACK,
            HeroFeatures.Beard.MOUSTACHE,
            HeroFeatures.Glasses.SQUARE,
        ),
        HeroFeatures(
            HeroFeatures.Hair.BUN,
            HeroFeatures.HairColor.WHITE,
            HeroFeatures.Beard.FULL,
        ),
    )

/**
 * iOS's "Children" preview: every stage, a row per gender, standing on one ground line. Tapping a row raises its
 * trigger, and each child springs into a cheer for 450 ms.
 */
@Composable
private fun Children() {
    Text("Children", style = DSFont.title.style, color = DSColor.textPrimary)
    for (gender in ChildGender.entries) {
        var cheers by remember { mutableIntStateOf(0) }
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier.clickable(onClickLabel = "Cheer") { cheers += 1 },
        ) {
            ChildStage.entries.forEach { stage ->
                ChildAvatar(
                    stage,
                    gender,
                    if (gender == ChildGender.BOY) AvatarSkin.MEDIUM else AvatarSkin.MEDIUM_DARK,
                    size = 100.dp,
                    cheerTrigger = cheers,
                )
            }
        }
    }
}

/**
 * The reference set (ADR-0094 §5): iOS's PNG on the left, Android's drawing on the right, each on its appearance's
 * ground, to be compared by eye.
 */
@Composable
private fun ReferenceSet() {
    val assets = LocalContext.current.assets
    Text("Reference set: iOS | Android", style = DSFont.title.style, color = DSColor.textPrimary)
    for (figure in HeroArtReference.figures) {
        val image =
            remember(figure.file) {
                val bitmap = assets.open(figure.file).use(BitmapFactory::decodeStream)
                checkNotNull(bitmap) { "Not a PNG: ${figure.file}" }.asImageBitmap()
            }
        val height = REFERENCE_HEIGHT.dp
        val width = height * figure.aspectRatio.toFloat()
        Text(figure.file, style = DSFont.caption.style, color = DSColor.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
            Image(image, contentDescription = null, modifier = Modifier.size(width, height))
            DadSagaTheme(darkTheme = figure.isDark) {
                Column(Modifier.background(DSColor.background)) { figure.draw(height) }
            }
        }
    }
}

private const val REFERENCE_HEIGHT = 160

/** Three a row, as iOS's previews. */
@Composable
private fun <T> HeroGrid(
    values: List<T>,
    hero: @Composable (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        values.chunked(HEROES_PER_ROW).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(DSSpacing.m.dp)) { row.forEach { hero(it) } }
        }
    }
}

private const val HEROES_PER_ROW = 3

/** iOS's `#Preview("Components")` pair, its folded done cards, and an English card with a long title. */
@Composable
private fun Cards(onOpen: () -> Unit) {
    val checkCircle = R.drawable.symbol_check_circle_fill
    val lightbulb = R.drawable.symbol_lightbulb_fill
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
    // iOS's DoneCardRow pair (ADR-0102 §2).
    QuestCard(
        title = "Νυχτερινή βάρδια",
        subtitle = "",
        icon = checkCircle,
        onClick = onOpen,
        footnote = "Το έκανες 3 φορές",
        folded = true,
    )
    QuestCard(
        title = "Ο Πρώτος Πυρετός",
        subtitle = "",
        icon = lightbulb,
        onClick = onOpen,
        badge = "BOSS",
        style = QuestCardStyle.BOSS,
        footnote = "Νικήθηκε · Θερμόμετρο",
        folded = true,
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

/**
 * A boss's celebration burst (ADR-0100 §6): ten sparkles in the boss tint, played again by the button. With the
 * system's animations off it draws nothing.
 */
@Composable
private fun Burst() {
    var plays by remember { mutableIntStateOf(0) }
    Text("Burst", style = DSFont.title.style, color = DSColor.textPrimary)
    Box(Modifier.fillMaxWidth().height(BURST_ROOM.dp), contentAlignment = Alignment.Center) {
        key(plays) { CelebrationBurst(DSColor.boss, sparkles = BURST_SPARKLES) }
        Text("Η Πρώτη Νύχτα", style = DSFont.headline.style, color = DSColor.boss)
    }
    PrimaryButton("Burst", onClick = { plays += 1 })
}

private const val BURST_ROOM = 280
private const val BURST_SPARKLES = 10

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
    Column(verticalArrangement = Arrangement.spacedBy(DSSpacing.s.dp)) {
        for ((name, tint) in tints) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(DSSpacing.s.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconTile(painterResource(R.drawable.symbol_check_circle_fill), tint)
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
