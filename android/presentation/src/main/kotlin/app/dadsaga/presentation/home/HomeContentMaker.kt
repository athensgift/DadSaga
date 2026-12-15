package app.dadsaga.presentation.home

import app.dadsaga.application.HomeOverview
import app.dadsaga.application.WeeklyReminderStatus
import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ChildAge
import app.dadsaga.domain.DadStanding
import app.dadsaga.domain.Skill
import app.dadsaga.domain.SkillGrowth
import app.dadsaga.domain.Weekday
import app.dadsaga.domain.hero
import app.dadsaga.localization.LocalizedText
import app.dadsaga.localization.Strings
import app.dadsaga.localization.skillName
import app.dadsaga.presentation.reminder.ReminderUseCases
import app.dadsaga.presentation.shared.CardSymbol
import app.dadsaga.presentation.shared.ChildChoiceMaker
import app.dadsaga.presentation.shared.CompanionStage
import app.dadsaga.presentation.shared.MomentPageMaker
import app.dadsaga.presentation.shared.SagaTexts
import app.dadsaga.presentation.shared.avatarSkin
import app.dadsaga.presentation.shared.bilingual
import app.dadsaga.presentation.shared.childFeatures
import app.dadsaga.presentation.shared.childGender
import app.dadsaga.presentation.shared.childTrait
import app.dadsaga.presentation.shared.heroFeatures
import app.dadsaga.presentation.shared.heroItem
import app.dadsaga.presentation.shared.heroStyle
import app.dadsaga.presentation.shared.photoCountText
import java.time.LocalTime
import java.time.ZoneId

/**
 * Home's one query as home shows it (ADR-0098 §5): iOS's `makeContent`, `questCards`, `bossCards`, `companions`,
 * `makeTitleLine`, `makeSkillMarks` and `MomentsFormatter.section`. Pure.
 */
object HomeContentMaker {
    /**
     * @param zone the phone's zone, which a first's day is read in.
     * @param holds where the marks wait while their cards are celebrated (ADR-0100 §5).
     */
    fun make(
        overview: HomeOverview,
        zone: ZoneId,
        holds: MarkHolds = MarkHolds.NONE,
    ): HomeContent {
        val profile = overview.profile
        val child = overview.child
        val hero = overview.catalog.hero(profile)
        val childLine = ChildChoiceMaker.line(overview)
        val hasSiblings = profile.children.size > 1
        return HomeContent(
            heroTitle = hero?.title?.bilingual() ?: Strings.hero,
            hero =
                HomeHero(
                    style = heroStyle(hero?.look),
                    skin = profile.dadSkinTone.avatarSkin,
                    features = profile.dadAppearance.heroFeatures,
                    items = overview.equippedGear.mapNotNull { heroItem(it.look) },
                    medals = overview.progress.allDefeatedBossIDs.size,
                ),
            heroTagline = if (child.isBorn) hero?.tagline?.bilingual() else null,
            companionLine =
                if (hasSiblings) {
                    LocalizedText.Joined(profile.children.map { LocalizedText.Verbatim(it.name) })
                } else {
                    childLine
                },
            companions = companions(overview),
            selectedChildID = child.id,
            childTabs = ChildChoiceMaker.tabs(overview),
            selectedChildLine = if (hasSiblings) childLine else null,
            title = titleLine(overview.standing),
            skills = skillMarks(overview.skills, holds),
            worldTitle = overview.shownWorld?.title?.bilingual(),
            worldTagline = overview.shownWorld?.tagline?.bilingual(),
            arrivalLine = if (child.isBorn) null else Strings.unbornHint,
            emptyMessage = if (overview.adventure.isBeyondContent) Strings.adventuresComingSoon else null,
            cards = questCards(overview) + bossCards(overview.bosses, overview),
            situational = bossCards(overview.situationalBosses, overview),
            moments = moments(overview, zone),
            idealLine = overview.shownWorld?.takeIf { overview.isShowingWorldAhead }?.let(SagaTexts::idealStart),
            showsAnotherWorld = !overview.isShowingCurrentWorld,
        )
    }

    /** Every child as drawn beside the dad today, with the traits their captured firsts give. */
    private fun companions(overview: HomeOverview): List<Companion> =
        overview.profile.children.map { child ->
            val stage = CompanionStage.of(child.age(overview.today))
            val captured = overview.moments.capturedFirstIDs(child.id)
            val name = LocalizedText.Verbatim(child.name)
            Companion(
                id = child.id,
                spokenName = if (stage == CompanionStage.ON_THE_WAY) Strings.namedOnTheWay(name) else name,
                stage = stage,
                gender = child.gender.childGender,
                skin = child.skinTone.avatarSkin,
                features = child.look.childFeatures,
                traits =
                    overview.catalog.firsts
                        .filter { it.id in captured }
                        .mapNotNull { first -> first.companionTrait?.let(::childTrait) }
                        .toSet(),
            )
        }

    /** The level, which is the held title's order, then its name (ADR-0059 §1). No total and no next title. */
    private fun titleLine(standing: DadStanding): TitleLine? {
        val title = standing.title ?: return null
        val parts = listOf(Strings.level(title.order), title.name.bilingual())
        return TitleLine(text = LocalizedText.Joined(parts), spoken = LocalizedText.Joined(parts, SPOKEN_SEPARATOR))
    }

    /**
     * The four skills in their order, each as far as the entries take it (ADR-0059 §2), except one whose card is still
     * celebrated, which waits where it was before that card: never above what the entries give, so a deletion meanwhile
     * still lowers it at once. iOS's `makeSkillMarks`.
     */
    fun skillMarks(
        skills: List<SkillGrowth>,
        holds: MarkHolds = MarkHolds.NONE,
    ): SkillMarks {
        val marks =
            skills.map {
                SkillMark(
                    symbol = SagaTexts.symbol(it.skill),
                    name = skillName(it.skill),
                    growth = minOf(holds.waiting[it.skill]?.firstOrNull() ?: it.value, it.value),
                    rises = holds.rises[it.skill] ?: 0,
                )
            }
        return SkillMarks(
            spoken =
                LocalizedText.Joined(
                    listOf(Strings.yourSkills, LocalizedText.AndList(marks.map { it.name })),
                    SPOKEN_SEPARATOR,
                ),
            marks = marks,
        )
    }

    private fun questCards(overview: HomeOverview): List<HomeCard> {
        val completions = overview.progress.questCompletions(overview.child.id)
        return overview.quests.map { quest ->
            HomeCard(
                id = quest.id,
                kind = CardKind.QUEST,
                title = quest.title.bilingual(),
                subtitle = quest.description.bilingual(),
                symbol = SagaTexts.symbol(quest.skill),
                doneLine = completions[quest.id]?.let(SagaTexts::doneTimes),
                hint = quest.tip?.title?.bilingual(),
                skill = skillName(quest.skill),
            )
        }
    }

    private fun bossCards(
        bosses: List<BossFight>,
        overview: HomeOverview,
    ): List<HomeCard> {
        val defeated = overview.defeatedBossIDs
        return bosses.map { boss ->
            HomeCard(
                id = boss.id,
                kind = CardKind.BOSS,
                title = boss.title.bilingual(),
                subtitle = boss.intro.bilingual(),
                symbol = CardSymbol.BOSS,
                doneLine = if (boss.id in defeated) SagaTexts.recorded(boss) else null,
                hint = null,
                skill = null,
            )
        }
    }

    /**
     * Every captured first of the child, a retired one's too, newest first, its day read in [zone]; the "+" while some
     * first offered at this age is not captured (ADR-0053 §3, §6).
     */
    private fun moments(
        overview: HomeOverview,
        zone: ZoneId,
    ): Moments {
        val captured = overview.moments.moments(overview.child.id)
        return Moments(
            count = captured.size,
            cards =
                captured.map { moment ->
                    val day = LocalizedText.Day(moment.date.atZone(zone).toLocalDate())
                    MomentCard(
                        id = moment.eventID,
                        title = MomentPageMaker.title(moment.first),
                        subtitle = LocalizedText.Joined(listOfNotNull(day, moment.note?.let(LocalizedText::Verbatim))),
                        photoIDs = moment.photoIDs,
                        photoCount = photoCountText(moment.photoIDs.size),
                    )
                },
            emptyText =
                if (overview.adventure.age == ChildAge.BeforeBirth) Strings.firstsEmptyUnborn else Strings.firstsEmpty,
            canCapture = HomeMomentMaker.firsts(overview).isNotEmpty(),
        )
    }

    /**
     * The card for the title home's query found (ADR-0055 §6, ADR-0059 §1), iOS's `makeTitleCard`, unless its title is
     * in [closed], the cards the dad closed in this session.
     */
    fun titleCard(
        standing: DadStanding,
        closed: Set<String>,
    ): TitleCard? {
        val news = standing.news?.takeUnless { it.title.id in closed } ?: return null
        return TitleCard(
            titleID = news.title.id,
            title = Strings.youBecame(news.title.name.bilingual()),
            level = Strings.level(news.title.order),
            message =
                if (news.gear.isEmpty()) {
                    null
                } else {
                    Strings.youGot(LocalizedText.AndList(news.gear.map { it.title.bilingual() }))
                },
        )
    }

    /** Whether the dad has recorded a quest with any of his children: the reminder is offered only after that. */
    fun hasDoneAQuest(overview: HomeOverview): Boolean =
        overview.profile.children.any { overview.progress.questCompletions(it.id).isNotEmpty() }

    /**
     * The reminder's offer for [overview], read only once a quest is done, and never after the dad [answered]:
     * otherwise home opens no settings.
     */
    suspend fun readReminderOffer(
        overview: HomeOverview,
        reminder: ReminderUseCases,
        answered: Boolean,
    ): ReminderOffer? = if (answered || !hasDoneAQuest(overview)) null else reminderOffer(reminder.status())

    /** iOS's `makeReminderOffer`: only while the dad has not answered it and the system has never asked him. */
    fun reminderOffer(status: WeeklyReminderStatus): ReminderOffer? {
        if (!status.canOffer) return null
        val reminder = status.reminder
        val time = LocalTime.of(reminder.hour, reminder.minute)
        return ReminderOffer(
            Strings.reminderExplainer(LocalizedText.WeekdayTime(Weekday.dayOfWeek(reminder.weekday), time)),
        )
    }

    /** TalkBack hears a comma where the eye reads a dot (ADR-0059 §1). */
    private const val SPOKEN_SEPARATOR = ", "
}

/**
 * Where the marks wait while their cards are celebrated (ADR-0100 §5), the view model's: each skill's growth before
 * each card it celebrates, oldest first, and how many times each mark has risen.
 */
data class MarkHolds(
    val waiting: Map<Skill, List<Double>>,
    val rises: Map<Skill, Int>,
) {
    companion object {
        val NONE = MarkHolds(emptyMap(), emptyMap())
    }
}
