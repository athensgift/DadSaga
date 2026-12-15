package app.dadsaga.data.sagacopy

import app.dadsaga.data.JsonFields
import app.dadsaga.domain.Child
import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance
import app.dadsaga.domain.SagaCopy
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant

/**
 * Format 2's `saga.json` (ADR-0131 §5): format 1's, with a child's look and names for the looks 1.0 didn't have.
 * Written only for a saga format 1 can't name whole. Changed in place until a 1.1 build is sent to Play, and FROZEN
 * after, as format 1 is. It is read as strictly: a look it has no name for throws, never guessed.
 */
internal object SagaCopyV2Json {
    fun saga(copy: SagaCopy): ByteArray {
        val look = copy.saga.profile.dadAppearance
        return SagaCopyV1Json.saga(
            copy,
            SagaCopyLookNames(
                hair = SagaCopyNamesV2.name(look.hair),
                hairColor = SagaCopyNamesV2.name(look.hairColor),
                beard = SagaCopyNamesV2.name(look.beard),
                glasses = SagaCopyNamesV2.name(look.glasses),
            ),
            ::childLook,
        )
    }

    fun saga(
        bytes: ByteArray,
        madeAt: Instant,
    ): SagaCopy = SagaCopyV1Json.saga(bytes, madeAt, ::dadLook, ::childLook)

    private fun dadLook(names: SagaCopyLookNames) =
        DadAppearance(
            hair = SagaCopyNamesV2.hair(names.hair),
            hairColor = SagaCopyNamesV2.hairColor(names.hairColor),
            beard = SagaCopyNamesV2.beard(names.beard),
            glasses = SagaCopyNamesV2.glasses(names.glasses),
        )

    /** A part not chosen has no key. */
    private fun childLook(child: Child): List<Pair<String, JsonElement?>> {
        val look = child.look
        return listOf(
            "accessory" to look.accessory?.let { JsonPrimitive(SagaCopyNamesV2.name(it)) },
            "glasses" to look.glasses?.let { JsonPrimitive(SagaCopyNamesV2.name(it)) },
            "hair" to look.hair?.let { JsonPrimitive(SagaCopyNamesV2.name(it)) },
            "hairColor" to look.hairColor?.let { JsonPrimitive(SagaCopyNamesV2.name(it)) },
        )
    }

    private fun childLook(fields: JsonFields) =
        ChildLook(
            hair = fields.optionalString("hair")?.let(SagaCopyNamesV2::childHair),
            hairColor = fields.optionalString("hairColor")?.let(SagaCopyNamesV2::childHairColor),
            accessory = fields.optionalString("accessory")?.let(SagaCopyNamesV2::childAccessory),
            glasses = fields.optionalString("glasses")?.let(SagaCopyNamesV2::childGlasses),
        )
}
