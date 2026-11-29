package app.dadsaga.data

import app.dadsaga.domain.ContentCatalog

/**
 * The catalog from the JSON bundled with the app: read, mapped, then validated, as the Swift core's
 * `BundledContentRepository` does. The repository that keeps the loaded catalog arrives with the first use case that
 * asks for one.
 */
internal object BundledContentLoader {
    fun load(dataSource: JsonResourceDataSource = JsonResourceDataSource()): ContentCatalog {
        val catalog =
            ContentCatalog(
                worlds = dataSource.decode("worlds") { it.toWorldDto() }.map { it.toDomain() },
                quests = dataSource.decode("quests") { it.toQuestDto() }.map { it.toDomain() },
                bosses = dataSource.decode("bosses") { it.toBossFightDto() }.map { it.toDomain() },
                firsts = dataSource.decode("firsts") { it.toFirstMomentDto() }.map { it.toDomain() },
                heroClasses = dataSource.decode("heroes") { it.toHeroClassDto() }.map { it.toDomain() },
                gear = dataSource.decode("gear") { it.toGearItemDto() }.map { it.toDomain() },
                titles = dataSource.decode("titles") { it.toDadTitleDto() }.map { it.toDomain() },
                skillCurves = dataSource.decode("skills") { it.toSkillCurveDto() }.map { it.toDomain() },
                appearanceOptions =
                    dataSource
                        .decode(
                            "appearance",
                        ) { it.toAppearanceOptionDto() }
                        .map { it.toDomain() },
            )
        ContentValidator.validate(catalog)
        return catalog
    }
}
