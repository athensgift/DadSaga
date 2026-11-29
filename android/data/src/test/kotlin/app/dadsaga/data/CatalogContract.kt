package app.dadsaga.data

import app.dadsaga.domain.BossFight
import app.dadsaga.domain.ContentCatalog
import app.dadsaga.domain.DadTitle
import app.dadsaga.domain.FirstMoment
import app.dadsaga.domain.GearItem
import app.dadsaga.domain.HeroClass
import app.dadsaga.domain.LocalizedText
import app.dadsaga.domain.Quest
import app.dadsaga.domain.QuestTip
import app.dadsaga.domain.World
import app.dadsaga.domain.WorldSpan
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// `contract/content/catalog.json`: a catalog as Domain holds it after the mappers, every default filled in. The
// shape is the Swift core's CatalogContract.swift:
// - a missing value is a missing key, never null;
// - `worlds`, `firsts`, `heroClasses` and `titles` are sorted by `order`, as ContentCatalog holds them;
// - `quests`, `bosses`, `gear`, `skillCurves` and `appearanceOptions` keep the file's order;
// - `onlyFor`, a set, is ascending by raw value. Every other list keeps the file's order.

internal fun ContentCatalog.toContract(): JsonObject =
    buildJsonObject {
        put("worlds", list(worlds) { it.toContract() })
        put("quests", list(quests) { it.toContract() })
        put("bosses", list(bosses) { it.toContract() })
        put("firsts", list(firsts) { it.toContract() })
        put("heroClasses", list(heroClasses) { it.toContract() })
        put("gear", list(gear) { it.toContract() })
        put("titles", list(titles) { it.toContract() })
        put(
            "skillCurves",
            list(skillCurves) {
                buildJsonObject {
                    put("skill", it.skill.rawValue)
                    put("halfGrownXP", it.halfGrownXP)
                }
            },
        )
        put(
            "appearanceOptions",
            list(appearanceOptions) {
                buildJsonObject {
                    put("part", it.part.rawValue)
                    put("id", it.id)
                    put("title", it.title.toContract())
                }
            },
        )
    }

private fun FirstMoment.toContract(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("formerIDs", strings(formerIDs))
        put("order", order)
        put("emoji", emoji)
        put("title", title.toContract())
        put("xp", xp)
        companionTrait?.let { put("companionTrait", it) }
        put("isBeforeBirth", isBeforeBirth)
        put("isRetired", isRetired)
    }

private fun HeroClass.toContract(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("formerIDs", strings(formerIDs))
        put("order", order)
        put("title", title.toContract())
        put("tagline", tagline.toContract())
        put("look", look)
    }

private fun GearItem.toContract(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("formerIDs", strings(formerIDs))
        put("skill", skill.rawValue)
        put("look", look)
        put("title", title.toContract())
    }

private fun DadTitle.toContract(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("formerIDs", strings(formerIDs))
        put("order", order)
        put("minCards", minCards)
        put("minXP", minXP)
        put("gearIDs", strings(gearIDs))
        put("name", name.toContract())
    }

private fun LocalizedText.toContract(): JsonObject =
    buildJsonObject {
        put("el", el)
        put("en", en)
    }

/** `span` is the three keys of ages here. */
private fun World.toContract(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("formerIDs", strings(formerIDs))
        put("order", order)
        put("title", title.toContract())
        put("tagline", tagline.toContract())
        put("isBeforeBirth", isBeforeBirth)
        (span as? WorldSpan.Months)?.let { months ->
            put("minAgeMonths", months.min)
            months.max?.let { put("maxAgeMonths", it) }
        }
    }

private fun Quest.toContract(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("formerIDs", strings(formerIDs))
        put("worldID", worldID)
        put("title", title.toContract())
        put("description", description.toContract())
        put("skill", skill.rawValue)
        put("xp", xp)
        put("minAgeMonths", minAgeMonths)
        tip?.let { put("tip", it.toContract()) }
        put("isEvergreen", isEvergreen)
        put("onlyFor", strings(onlyFor.map { it.rawValue }.sorted()))
        put("isRetired", isRetired)
        put("isWeekly", isWeekly)
    }

private fun QuestTip.toContract(): JsonObject =
    buildJsonObject {
        put("title", title.toContract())
        put("steps", list(steps) { it.toContract() })
        put("isMedical", isMedical)
    }

private fun BossFight.toContract(): JsonObject =
    buildJsonObject {
        put("id", id)
        put("formerIDs", strings(formerIDs))
        put("worldID", worldID)
        put("title", title.toContract())
        put("intro", intro.toContract())
        put("guide", list(guide) { it.toContract() })
        put("badge", badge.toContract())
        put("skill", skill.rawValue)
        put("xp", xp)
        put("minAgeMonths", minAgeMonths)
        put("onlyFor", strings(onlyFor.map { it.rawValue }.sorted()))
        put("isSituational", isSituational)
        put("isEvergreen", isEvergreen)
    }

private fun <T> list(
    items: List<T>,
    toContract: (T) -> JsonElement,
) = JsonArray(items.map(toContract))

private fun strings(values: List<String>) = JsonArray(values.map { JsonPrimitive(it) })

/**
 * Where two parsed values first differ, as a path from the root, or `null` when they are equal. Key order and
 * whitespace mean nothing; array order, value types and missing keys do (`contract/README.md`).
 */
internal fun firstDifference(
    recorded: JsonElement,
    replayed: JsonElement,
    path: String = "$",
): String? =
    when {
        recorded == replayed -> {
            null
        }

        recorded is JsonObject && replayed is JsonObject -> {
            (recorded.keys + replayed.keys).sorted().firstNotNullOfOrNull { key ->
                val (old, new) = recorded[key] to replayed[key]
                when {
                    old == null -> "$path.$key: not in the recorded file, replayed as $new"
                    new == null -> "$path.$key: recorded as $old, missing from the replay"
                    else -> firstDifference(old, new, "$path.$key")
                }
            }
        }

        recorded is JsonArray && replayed is JsonArray && recorded.size == replayed.size -> {
            recorded.indices.firstNotNullOfOrNull { firstDifference(recorded[it], replayed[it], "$path[$it]") }
        }

        recorded is JsonArray && replayed is JsonArray -> {
            "$path: ${recorded.size} recorded, ${replayed.size} replayed"
        }

        else -> {
            "$path: recorded as $recorded, replayed as $replayed"
        }
    }
