package app.dadsaga.presentation.film.rendering

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.unit.Dp
import app.dadsaga.designsystem.DSFilmInk
import app.dadsaga.designsystem.DSFilmLayout
import app.dadsaga.designsystem.DSGround
import app.dadsaga.designsystem.DSTint
import app.dadsaga.heroart.ArtStill
import app.dadsaga.heroart.ChildAvatarDefaults
import app.dadsaga.heroart.HeroAvatarDefaults
import app.dadsaga.heroart.PlacedFigure
import app.dadsaga.heroart.StillFigure
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.resolve
import app.dadsaga.presentation.R
import app.dadsaga.presentation.film.SagaFilmCard
import app.dadsaga.presentation.film.SagaFilmCreditLine
import app.dadsaga.presentation.film.SagaFilmFamily
import app.dadsaga.presentation.home.FamilyStageSize
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One scene's card, drawn with `Canvas` at the film's size in pixels (ADR-0036 §4, ADR-0037 §2, ADR-0122 §4), iOS's
 * `SagaFilmCardView`: always dark, type and spacing from the frame's shorter side, so a card reads the same in both
 * formats and on every phone. A card of words fills its own ground; a card over a photo is clear except for its words
 * and the scrim under them. Its words are resolved with [resources], in the film's language.
 *
 * Nothing is shared between two cards drawn at once: each call makes its own paints and layouts.
 */
internal class SagaFilmCardPainter(
    private val context: Context,
    private val resources: Resources,
) {
    /** A software ARGB bitmap [width] × [height]: opaque for words alone, clear over a photo. The caller owns it. */
    suspend fun draw(
        card: SagaFilmCard,
        width: Int,
        height: Int,
    ): Bitmap {
        val frame = Frame(width, height)
        // The opening's family is drawn first: the only part that suspends.
        val family = (card as? SagaFilmCard.Opening)?.let { stage(it.family, frame) }
        var bitmap: Bitmap? = null
        try {
            bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            if (card.photoID == null) {
                canvas.drawColor(OPAQUE or DSFilmInk.ground)
                words(card, frame, family).draw(canvas, frame)
            } else {
                caption(card, frame).draw(canvas, frame)
            }
            return bitmap
        } catch (
            @Suppress("TooGenericExceptionCaught") failure: Throwable,
        ) {
            bitmap?.recycle()
            throw failure
        } finally {
            family?.bitmap?.recycle()
        }
    }

    // Cards of words

    private fun words(
        card: SagaFilmCard,
        frame: Frame,
        family: Stage?,
    ): Column =
        when (card) {
            is SagaFilmCard.Opening -> opening(card, frame, family)
            is SagaFilmCard.Chapter -> chapter(card, frame)
            is SagaFilmCard.First -> first(card, frame)
            is SagaFilmCard.Boss -> boss(card, frame)
            is SagaFilmCard.Credits -> credits(card.lines, card.signature, frame)
            is SagaFilmCard.Photo -> Column(emptyList())
        }

    private fun opening(
        card: SagaFilmCard.Opening,
        frame: Frame,
        family: Stage?,
    ): Column {
        val width = frame.contentWidth
        return Column(
            listOfNotNull(
                family?.let { Block.Picture(it) },
                Block.Gap(frame.gap * Spacing.UNDER_FAMILY),
                line(card.name, Type.TITLE, frame, width),
                Block.Gap(frame.gap),
                line(card.period, Type.HEADLINE, frame, width, color = DSFilmInk.legendary),
                card.dates?.let { Block.Gap(frame.gap) },
                card.dates?.let { line(it, Type.CAPTION, frame, width, color = DSFilmInk.secondaryText) },
            ),
        )
    }

    private fun chapter(
        card: SagaFilmCard.Chapter,
        frame: Frame,
    ): Column {
        val width = frame.contentWidth
        return Column(
            listOf(
                line(card.heading, Type.HEADLINE, frame, width, color = DSFilmInk.secondaryText),
                Block.Gap(frame.gap * Spacing.AROUND_CHAPTER),
                line(card.title, Type.TITLE, frame, width),
                Block.Gap(frame.gap * Spacing.AROUND_CHAPTER),
                line(card.tagline, Type.BODY, frame, width, color = DSFilmInk.secondaryText, lines = 2),
            ),
        )
    }

    private fun first(
        card: SagaFilmCard.First,
        frame: Frame,
    ): Column {
        val width = frame.contentWidth
        val emoji = emoji(card.emoji, frame, width)
        return Column(
            listOfNotNull(
                emoji,
                emoji?.let { Block.Gap(frame.gap * Spacing.UNDER_SYMBOL) },
                card.date?.let { line(it, Type.CAPTION, frame, width, color = DSFilmInk.secondaryText) },
                card.date?.let { Block.Gap(frame.gap * Spacing.UNDER_DATE) },
                line(card.title, Type.TITLE, frame, width, color = DSFilmInk.legendary, lines = 2),
                card.note?.let { Block.Gap(frame.gap * Spacing.UNDER_SYMBOL) },
                card.note?.let { line(LocalizedText.Verbatim(it), Type.BODY, frame, width, lines = 2) },
            ),
        )
    }

    private fun boss(
        card: SagaFilmCard.Boss,
        frame: Frame,
    ): Column {
        val width = frame.contentWidth
        return Column(
            listOfNotNull(
                Block.Flame(frame.side * DSFilmLayout.emojiSize.toFloat()),
                Block.Gap(frame.gap * Spacing.UNDER_SYMBOL),
                card.date?.let { line(it, Type.CAPTION, frame, width, color = DSFilmInk.secondaryText) },
                card.date?.let { Block.Gap(frame.gap * Spacing.UNDER_DATE) },
                line(card.title, Type.TITLE, frame, width, lines = 2),
                Block.Gap(frame.gap * Spacing.UNDER_SYMBOL),
                line(card.badge, Type.HEADLINE, frame, width, color = DSFilmInk.boss),
            ),
        )
    }

    private fun credits(
        lines: List<SagaFilmCreditLine>,
        signature: LocalizedText,
        frame: Frame,
    ): Column {
        val gap = frame.gap
        val width = frame.contentWidth
        val blocks = mutableListOf<Block>()
        lines.forEachIndexed { index, credit ->
            if (index > 0) blocks += Block.Gap(gap * Spacing.BETWEEN_CREDITS)
            blocks += line(credit.role, Type.CAPTION, frame, width, color = DSFilmInk.secondaryText)
            blocks += Block.Gap(gap * Spacing.UNDER_ROLE)
            blocks += line(credit.name, Type.HEADLINE, frame, width, lines = 2)
        }
        // The stack's spacing, and the signature's own padding above it.
        blocks += Block.Gap(gap * (Spacing.BETWEEN_CREDITS + Spacing.UNDER_SYMBOL))
        blocks += line(signature, Type.CAPTION, frame, width, color = DSFilmInk.secondaryText)
        return Column(blocks)
    }

    /** The emoji at its size, or nothing when the phone's emoji font has no glyph for it: never a box. */
    private fun emoji(
        emoji: String,
        frame: Frame,
        width: Int,
    ): Block.Text? {
        val paint = paint(Type.EMOJI, frame, DSFilmInk.text)
        return if (paint.hasGlyph(emoji)) fit(emoji, paint, width, 1, Layout.Alignment.ALIGN_CENTER) else null
    }

    // The opening's family

    /** The hero beside the child, as home draws them (iOS's `FamilyStage`), with no glow, as iOS's film. */
    private suspend fun stage(
        family: SagaFilmFamily,
        frame: Frame,
    ): Stage {
        val heroHeight =
            FamilyStageSize
                .heroSize(
                    frame.contentWidth.toFloat().dpAsPixels(),
                    companions = 1,
                    atMost =
                        min(frame.side * FAMILY_SHARE_OF_SIDE, frame.contentHeight * FAMILY_SHARE_OF_HEIGHT)
                            .dpAsPixels(),
                ).value
        val childHeight = heroHeight * FamilyStageSize.CHILD_SCALE.toFloat()
        val heroWidth = heroHeight * HeroAvatarDefaults.ASPECT_RATIO.toFloat()
        val childWidth = childHeight * ChildAvatarDefaults.ASPECT_RATIO.toFloat()
        val overlap = heroHeight * FamilyStageSize.OVERLAP.toFloat()
        // The stage is the content's width, as iOS's, the family centred in it.
        val width = frame.contentWidth
        val height = ceil(heroHeight).toInt()
        val left = (width - (heroWidth + childWidth - overlap)) / 2
        // The child stands on the dad's ground line.
        val childBottom =
            height -
                (
                    HeroAvatarDefaults.groundInset(heroHeight.dpAsPixels()).value -
                        ChildAvatarDefaults.groundInset(childHeight.dpAsPixels()).value
                )
        val childLeft = left + heroWidth - overlap
        val hero = family.hero
        val child = family.child
        val childStage = child.stage.childStage
        val figures =
            listOfNotNull(
                childStage?.let {
                    PlacedFigure(
                        StillFigure.Child(it, child.gender, child.skin, child.traits, child.features),
                        childLeft,
                        childBottom - childHeight,
                        childHeight,
                    )
                },
                PlacedFigure(
                    StillFigure.Hero(hero.style, hero.skin, hero.features, hero.items, hero.medals),
                    left,
                    0f,
                    heroHeight,
                ),
            )
        return Stage(
            ArtStill.draw(context, width, height, figures),
            onTheWay = if (childStage == null) OnTheWay(childLeft, childBottom, childWidth, childHeight) else null,
        )
    }

    /** A child not born yet: a small heart in a circle where a child would stand (ADR-0053 §2), iOS's mark. */
    private fun Canvas.drawOnTheWay(
        mark: OnTheWay,
        left: Float,
        top: Float,
    ) {
        val diameter = mark.height * MARK_SHARE
        val centerX = left + mark.left + mark.width / 2
        val bottom =
            top + mark.bottom - ChildAvatarDefaults.groundInset(mark.height.dpAsPixels()).value
        val centerY = bottom - diameter / 2
        val accent = OPAQUE or DSTint.accent.dark
        drawCircle(
            centerX,
            centerY,
            diameter / 2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color =
                    OPAQUE or DSGround.surface.dark
            },
        )
        val ring = max(1f, mark.height * RING_SHARE)
        drawCircle(
            centerX,
            centerY,
            diameter / 2 - ring / 2,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = ring
                color = accent
                alpha = (RING_OPACITY * MAX_ALPHA).roundToInt()
            },
        )
        val inset = diameter * HEART_INSET
        val heart = checkNotNull(context.getDrawable(R.drawable.symbol_favorite_fill)).mutate()
        heart.setBounds(
            (centerX - diameter / 2 + inset).roundToInt(),
            (centerY - diameter / 2 + inset).roundToInt(),
            (centerX + diameter / 2 - inset).roundToInt(),
            (centerY + diameter / 2 - inset).roundToInt(),
        )
        heart.colorFilter = BlendModeColorFilter(accent, BlendMode.SRC_IN)
        heart.draw(this)
    }

    // Cards over a photo

    /** The card's words at the bottom of the frame, on a scrim that fades in above them so the photo stays clear. */
    private fun caption(
        card: SagaFilmCard,
        frame: Frame,
    ): Caption {
        val gap = frame.gap
        val width = frame.contentWidth
        val left = Layout.Alignment.ALIGN_NORMAL
        val blocks =
            when (card) {
                // Over a photo the date is white as the title: grey can't reach 4.5:1 through the scrim (ADR-0041 §4).
                is SagaFilmCard.First -> {
                    listOfNotNull(
                        card.date?.let { line(it, Type.CAPTION, frame, width, alignment = left) },
                        line(
                            // An emoji the phone can't draw is left out, as on a card of words.
                            if (paint(Type.TITLE, frame, DSFilmInk.text).hasGlyph(card.emoji)) {
                                LocalizedText.Joined(listOf(LocalizedText.Verbatim(card.emoji), card.title), " ")
                            } else {
                                card.title
                            },
                            Type.TITLE,
                            frame,
                            width,
                            lines = 2,
                            alignment = left,
                        ),
                        card.note?.let {
                            line(LocalizedText.Verbatim(it), Type.BODY, frame, width, lines = 2, alignment = left)
                        },
                    )
                }

                // Over a photo the badge's name is white like the title: only the flame carries the boss colour.
                is SagaFilmCard.Boss -> {
                    val flame = frame.side * DSFilmLayout.headlineSize.toFloat() * FLAME_IN_LINE
                    listOfNotNull(
                        card.date?.let { line(it, Type.CAPTION, frame, width, alignment = left) },
                        line(card.title, Type.TITLE, frame, width, lines = 2, alignment = left),
                        Block.Badge(
                            flame,
                            gap,
                            line(card.badge, Type.HEADLINE, frame, width - (flame + gap).toInt(), alignment = left),
                        ),
                    )
                }

                else -> {
                    emptyList()
                }
            }
        // The stack's spacing between its blocks.
        val spaced =
            blocks.flatMapIndexed { index, block ->
                if (index ==
                    0
                ) {
                    listOf(block)
                } else {
                    listOf(Block.Gap(gap), block)
                }
            }
        return Caption(Column(spaced), fade = gap * FADE_GAPS)
    }

    // Text

    private enum class Type(
        val size: Double,
        val weight: Int,
    ) {
        TITLE(DSFilmLayout.titleSize, BOLD),
        HEADLINE(DSFilmLayout.headlineSize, SEMIBOLD),
        BODY(DSFilmLayout.bodySize, REGULAR),
        CAPTION(DSFilmLayout.captionSize, MEDIUM),
        EMOJI(DSFilmLayout.emojiSize, REGULAR),
    }

    /** [shadowed]: iOS's `.shadow(color: DSFilm.shadow, radius: gap * 0.4)`, under the words over a photo only. */
    private fun paint(
        type: Type,
        frame: Frame,
        color: Int,
        shadowed: Boolean = false,
    ): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = OPAQUE or color
            textSize = (frame.side * type.size).toFloat()
            typeface = Typeface.create(Typeface.DEFAULT, type.weight, false)
            if (shadowed) {
                setShadowLayer(
                    frame.gap * SHADOW_SHARE,
                    0f,
                    0f,
                    ((DSFilmInk.shadowOpacity * MAX_ALPHA).roundToInt() shl ALPHA_SHIFT) or DSFilmInk.scrim,
                )
            }
        }

    @Suppress("LongParameterList") // iOS's `line`: the text and how it is set.
    private fun line(
        text: LocalizedText,
        type: Type,
        frame: Frame,
        width: Int,
        color: Int = DSFilmInk.text,
        lines: Int = 1,
        alignment: Layout.Alignment = Layout.Alignment.ALIGN_CENTER,
    ): Block.Text {
        // Left-aligned lines are the caption's, over a photo.
        val shadowed = alignment == Layout.Alignment.ALIGN_NORMAL
        return fit(text.resolve(resources), paint(type, frame, color, shadowed), width, lines, alignment)
    }

    /**
     * One piece of text, as iOS's `line`: it shrinks to as little as 0.6 of its size before it is cut, and never takes
     * more than [lines].
     */
    private fun fit(
        text: String,
        paint: TextPaint,
        width: Int,
        lines: Int,
        alignment: Layout.Alignment,
    ): Block.Text {
        val full = paint.textSize
        val size = FitText.largestScale { scale -> fits(text, paint.withSize(full * scale), width, lines) }
        val sized = paint.withSize(full * size)
        val layout =
            StaticLayout.Builder
                .obtain(text, 0, text.length, sized, max(1, width))
                .setAlignment(alignment)
                .setMaxLines(lines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .setIncludePad(false)
                .build()
        return Block.Text(layout)
    }

    private fun fits(
        text: String,
        paint: TextPaint,
        width: Int,
        lines: Int,
    ): Boolean {
        val layout =
            StaticLayout.Builder
                .obtain(text, 0, text.length, paint, max(1, width))
                .setBreakStrategy(LineBreaker.BREAK_STRATEGY_SIMPLE)
                .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
                .setIncludePad(false)
                .build()
        if (layout.lineCount > lines) return false
        // A word wider than the line is broken inside it: it doesn't fit either.
        return (0 until layout.lineCount).all { layout.getLineMax(it) <= width + 1 } &&
            (1 until layout.lineCount).none { line -> isInsideAWord(text, layout.getLineStart(line)) }
    }

    /** A break between two letters or digits: a word too long for the line, cut inside it. */
    private fun isInsideAWord(
        text: String,
        index: Int,
    ): Boolean = index in 1 until text.length && text[index - 1].isLetterOrDigit() && text[index].isLetterOrDigit()

    private fun TextPaint.withSize(size: Float): TextPaint = TextPaint(this).apply { textSize = size }

    // Layout

    /** The frame and what is sized from it. */
    private class Frame(
        val width: Int,
        val height: Int,
    ) {
        /** Type and spacing are sized from the frame's shorter side. */
        val side: Float = min(width, height).toFloat()
        val gap: Float = side * DSFilmLayout.spacing.toFloat()
        private val tall = height > width
        val top: Float = height * (if (tall) DSFilmLayout.tallTop else DSFilmLayout.wideMargin).toFloat()
        val bottom: Float = height * (if (tall) DSFilmLayout.tallBottom else DSFilmLayout.wideMargin).toFloat()
        val sideMargin: Float = width * (if (tall) DSFilmLayout.tallSide else DSFilmLayout.wideMargin).toFloat()
        val contentWidth: Int = (width - 2 * sideMargin).toInt()
        val contentHeight: Float = height - top - bottom
    }

    private sealed interface Block {
        val height: Float

        class Text(
            val layout: StaticLayout,
        ) : Block {
            override val height: Float get() = layout.height.toFloat()
        }

        class Gap(
            override val height: Float,
        ) : Block

        class Picture(
            val stage: Stage,
        ) : Block {
            override val height: Float get() = stage.bitmap.height.toFloat()
        }

        /** The boss's flame, alone and centred, in the boss's colour. */
        class Flame(
            override val height: Float,
        ) : Block

        /** The flame in line with the badge's name, over a photo. */
        class Badge(
            val flame: Float,
            val gap: Float,
            val text: Text,
        ) : Block {
            override val height: Float get() = max(flame, text.height)
        }
    }

    /** The family's figures, and the mark when the child is on the way. */
    private class Stage(
        val bitmap: Bitmap,
        val onTheWay: OnTheWay?,
    )

    private class OnTheWay(
        val left: Float,
        val bottom: Float,
        val width: Float,
        val height: Float,
    )

    /** Blocks one under the other: centred in the frame's margins, as iOS's stack in its padding. */
    private inner class Column(
        val blocks: List<Block>,
    ) {
        val height: Float get() = blocks.sumOf { it.height.toDouble() }.toFloat()

        fun draw(
            canvas: Canvas,
            frame: Frame,
        ) {
            val top = frame.top + (frame.contentHeight - height) / 2
            drawFrom(canvas, frame, top)
        }

        fun drawFrom(
            canvas: Canvas,
            frame: Frame,
            top: Float,
        ) {
            var y = top
            for (block in blocks) {
                drawBlock(canvas, frame, block, y)
                y += block.height
            }
        }
    }

    private fun drawBlock(
        canvas: Canvas,
        frame: Frame,
        block: Block,
        y: Float,
    ) {
        when (block) {
            is Block.Text -> {
                canvas.save()
                canvas.translate(frame.sideMargin, y)
                block.layout.draw(canvas)
                canvas.restore()
            }

            is Block.Gap -> {
                Unit
            }

            is Block.Picture -> {
                val stage = block.stage
                canvas.drawBitmap(stage.bitmap, frame.sideMargin, y, Paint(Paint.FILTER_BITMAP_FLAG))
                stage.onTheWay?.let { canvas.drawOnTheWay(it, frame.sideMargin, y) }
            }

            is Block.Flame -> {
                drawFlame(canvas, frame.width / 2f - block.height / 2, y, block.height)
            }

            is Block.Badge -> {
                drawFlame(canvas, frame.sideMargin, y + (block.height - block.flame) / 2, block.flame)
                canvas.save()
                canvas.translate(frame.sideMargin + block.flame + block.gap, y + (block.height - block.text.height) / 2)
                block.text.layout.draw(canvas)
                canvas.restore()
            }
        }
    }

    private fun drawFlame(
        canvas: Canvas,
        left: Float,
        top: Float,
        side: Float,
    ) {
        val flame = checkNotNull(context.getDrawable(R.drawable.symbol_local_fire_department_fill)).mutate()
        flame.setBounds(left.roundToInt(), top.roundToInt(), (left + side).roundToInt(), (top + side).roundToInt())
        flame.colorFilter = BlendModeColorFilter(OPAQUE or DSFilmInk.boss, BlendMode.SRC_IN)
        flame.draw(canvas)
    }

    /** The words at the bottom, the scrim under them reaching [fade] above them. */
    private inner class Caption(
        val column: Column,
        val fade: Float,
    ) {
        fun draw(
            canvas: Canvas,
            frame: Frame,
        ) {
            if (column.blocks.isEmpty()) return
            val wordsTop = frame.height - frame.bottom - column.height
            val scrimTop = wordsTop - fade
            val alphas = ScrimRamp.alphas()
            val colors =
                IntArray(alphas.size) { ((alphas[it] * MAX_ALPHA).roundToInt() shl ALPHA_SHIFT) or DSFilmInk.scrim }
            val solid = colors.last()
            canvas.drawRect(
                0f,
                scrimTop,
                frame.width.toFloat(),
                wordsTop,
                Paint().apply {
                    shader = LinearGradient(0f, scrimTop, 0f, wordsTop, colors, null, Shader.TileMode.CLAMP)
                },
            )
            canvas.drawRect(
                0f,
                wordsTop,
                frame.width.toFloat(),
                frame.height.toFloat(),
                Paint().apply { color = solid },
            )
            column.drawFrom(canvas, frame, wordsTop)
        }
    }

    private companion object {
        const val OPAQUE = 0xFF shl 24
        const val RGB = 0xFFFFFF
        const val ALPHA_SHIFT = 24
        const val MAX_ALPHA = 255

        const val BOLD = 700
        const val SEMIBOLD = 600
        const val MEDIUM = 500
        const val REGULAR = 400

        /** iOS's shadow radius, a share of the gap. */
        const val SHADOW_SHARE = 0.4f

        /** How far above the words the scrim starts fading in, in gaps. */
        const val FADE_GAPS = 6

        /** The flame beside the badge, against the headline's size: SF Symbols fill about their font's size. */
        const val FLAME_IN_LINE = 1.1f

        /** The opening's family: at most this share of the frame's shorter side, and of the height inside margins. */
        const val FAMILY_SHARE_OF_SIDE = 0.62f
        const val FAMILY_SHARE_OF_HEIGHT = 0.5f

        /** iOS's OnTheWayMark, as shares of the child's canvas height and of the circle. */
        const val MARK_SHARE = 0.34f
        const val RING_SHARE = 0.015f
        const val RING_OPACITY = 0.35f
        const val HEART_INSET = 0.26f
    }
}

/** A size in pixels through home's arithmetic, which counts in density-independent pixels: one for one here. */
private fun Float.dpAsPixels(): Dp = Dp(this)

/** iOS's `SagaFilmCardView` spacings, in the card's gap (`side × spacing`). */
private object Spacing {
    const val UNDER_FAMILY = 3f
    const val AROUND_CHAPTER = 1.5f
    const val UNDER_SYMBOL = 2f
    const val UNDER_DATE = 0.5f
    const val BETWEEN_CREDITS = 2.5f
    const val UNDER_ROLE = 0.4f
}

/** The largest scale, from 1 down to 0.6, at which a text fits; 0.6 when none does, and the text is then cut. */
internal object FitText {
    const val MINIMUM_SCALE = 0.6f
    private const val STEPS = 20

    fun largestScale(fits: (Float) -> Boolean): Float =
        when {
            fits(1f) -> 1f
            !fits(MINIMUM_SCALE) -> MINIMUM_SCALE
            else -> search(fits)
        }

    /** The largest of the steps that fits, step 0 fitting and the last not: a binary search over a monotone answer. */
    private fun search(fits: (Float) -> Boolean): Float {
        var low = 0
        var high = STEPS
        while (high - low > 1) {
            val middle = (low + high) / 2
            if (fits(scale(middle))) low = middle else high = middle
        }
        return scale(low)
    }

    /** Step [step] of [STEPS] from 0.6 (step 0) to 1 (step [STEPS]). */
    private fun scale(step: Int): Float = MINIMUM_SCALE + (1 - MINIMUM_SCALE) * step / STEPS
}
