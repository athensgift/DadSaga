package app.dadsaga.data.sagacopy

import app.dadsaga.domain.ChildLook
import app.dadsaga.domain.DadAppearance

/**
 * Format 2's names for the looks, both ways (ADR-0131 §5); every other value keeps format 1's. Each writing `when` is
 * exhaustive, so a new case doesn't compile until it has a name: here until a 1.1 build is sent to
 * Play, in a new format after.
 */
@Suppress("TooManyFunctions")
internal object SagaCopyNamesV2 {
    fun name(hair: DadAppearance.Hair): String =
        when (hair) {
            DadAppearance.Hair.SHORT -> "short"
            DadAppearance.Hair.CURLY -> "curly"
            DadAppearance.Hair.LONG -> "long"
            DadAppearance.Hair.SHAVED -> "shaved"
            DadAppearance.Hair.THINNING -> "thinning"
            DadAppearance.Hair.AFRO -> "afro"
            DadAppearance.Hair.BRAIDS -> "braids"
            DadAppearance.Hair.BUN -> "bun"
            DadAppearance.Hair.PONYTAIL -> "ponytail"
            DadAppearance.Hair.SIDE_PART -> "sidePart"
            DadAppearance.Hair.TURBAN -> "turban"
        }

    fun hair(name: String): DadAppearance.Hair =
        when (name) {
            "short" -> DadAppearance.Hair.SHORT
            "curly" -> DadAppearance.Hair.CURLY
            "long" -> DadAppearance.Hair.LONG
            "shaved" -> DadAppearance.Hair.SHAVED
            "thinning" -> DadAppearance.Hair.THINNING
            "afro" -> DadAppearance.Hair.AFRO
            "braids" -> DadAppearance.Hair.BRAIDS
            "bun" -> DadAppearance.Hair.BUN
            "ponytail" -> DadAppearance.Hair.PONYTAIL
            "sidePart" -> DadAppearance.Hair.SIDE_PART
            "turban" -> DadAppearance.Hair.TURBAN
            else -> throw SagaCopyNameException(name)
        }

    fun name(color: DadAppearance.HairColor): String =
        when (color) {
            DadAppearance.HairColor.BLACK -> "black"
            DadAppearance.HairColor.BROWN -> "brown"
            DadAppearance.HairColor.DARK_BLOND -> "darkBlond"
            DadAppearance.HairColor.BLOND -> "blond"
            DadAppearance.HairColor.RED -> "red"
            DadAppearance.HairColor.GREY -> "grey"
            DadAppearance.HairColor.SALT_AND_PEPPER -> "saltAndPepper"
            DadAppearance.HairColor.WHITE -> "white"
        }

    fun hairColor(name: String): DadAppearance.HairColor =
        when (name) {
            "black" -> DadAppearance.HairColor.BLACK
            "brown" -> DadAppearance.HairColor.BROWN
            "darkBlond" -> DadAppearance.HairColor.DARK_BLOND
            "blond" -> DadAppearance.HairColor.BLOND
            "red" -> DadAppearance.HairColor.RED
            "grey" -> DadAppearance.HairColor.GREY
            "saltAndPepper" -> DadAppearance.HairColor.SALT_AND_PEPPER
            "white" -> DadAppearance.HairColor.WHITE
            else -> throw SagaCopyNameException(name)
        }

    fun name(beard: DadAppearance.Beard): String =
        when (beard) {
            DadAppearance.Beard.NONE -> "none"
            DadAppearance.Beard.SHORT -> "short"
            DadAppearance.Beard.FULL -> "full"
            DadAppearance.Beard.MOUSTACHE -> "moustache"
            DadAppearance.Beard.GOATEE -> "goatee"
            DadAppearance.Beard.STUBBLE -> "stubble"
            DadAppearance.Beard.LONG -> "long"
        }

    fun beard(name: String): DadAppearance.Beard =
        when (name) {
            "none" -> DadAppearance.Beard.NONE
            "short" -> DadAppearance.Beard.SHORT
            "full" -> DadAppearance.Beard.FULL
            "moustache" -> DadAppearance.Beard.MOUSTACHE
            "goatee" -> DadAppearance.Beard.GOATEE
            "stubble" -> DadAppearance.Beard.STUBBLE
            "long" -> DadAppearance.Beard.LONG
            else -> throw SagaCopyNameException(name)
        }

    fun name(glasses: DadAppearance.Glasses): String =
        when (glasses) {
            DadAppearance.Glasses.HEROS -> "none"
            DadAppearance.Glasses.ROUND_UNDER_HEROS -> "round"
            DadAppearance.Glasses.OFF -> "off"
            DadAppearance.Glasses.ROUND -> "roundFrames"
            DadAppearance.Glasses.SQUARE -> "square"
        }

    fun glasses(name: String): DadAppearance.Glasses =
        when (name) {
            "none" -> DadAppearance.Glasses.HEROS
            "round" -> DadAppearance.Glasses.ROUND_UNDER_HEROS
            "off" -> DadAppearance.Glasses.OFF
            "roundFrames" -> DadAppearance.Glasses.ROUND
            "square" -> DadAppearance.Glasses.SQUARE
            else -> throw SagaCopyNameException(name)
        }

    fun name(hair: ChildLook.Hair): String =
        when (hair) {
            ChildLook.Hair.LITTLE -> "little"
            ChildLook.Hair.SHORT -> "short"
            ChildLook.Hair.CURLY -> "curly"
            ChildLook.Hair.AFRO -> "afro"
            ChildLook.Hair.LONG -> "long"
            ChildLook.Hair.PONYTAIL -> "ponytail"
            ChildLook.Hair.PIGTAILS -> "pigtails"
            ChildLook.Hair.BRAIDS -> "braids"
        }

    fun childHair(name: String): ChildLook.Hair =
        when (name) {
            "little" -> ChildLook.Hair.LITTLE
            "short" -> ChildLook.Hair.SHORT
            "curly" -> ChildLook.Hair.CURLY
            "afro" -> ChildLook.Hair.AFRO
            "long" -> ChildLook.Hair.LONG
            "ponytail" -> ChildLook.Hair.PONYTAIL
            "pigtails" -> ChildLook.Hair.PIGTAILS
            "braids" -> ChildLook.Hair.BRAIDS
            else -> throw SagaCopyNameException(name)
        }

    fun name(color: ChildLook.HairColor): String =
        when (color) {
            ChildLook.HairColor.BLACK -> "black"
            ChildLook.HairColor.BROWN -> "brown"
            ChildLook.HairColor.DARK_BLOND -> "darkBlond"
            ChildLook.HairColor.BLOND -> "blond"
            ChildLook.HairColor.RED -> "red"
        }

    fun childHairColor(name: String): ChildLook.HairColor =
        when (name) {
            "black" -> ChildLook.HairColor.BLACK
            "brown" -> ChildLook.HairColor.BROWN
            "darkBlond" -> ChildLook.HairColor.DARK_BLOND
            "blond" -> ChildLook.HairColor.BLOND
            "red" -> ChildLook.HairColor.RED
            else -> throw SagaCopyNameException(name)
        }

    fun name(accessory: ChildLook.Accessory): String =
        when (accessory) {
            ChildLook.Accessory.OFF -> "none"
            ChildLook.Accessory.BOW -> "bow"
            ChildLook.Accessory.CLIP -> "clip"
            ChildLook.Accessory.HEADBAND -> "headband"
        }

    fun childAccessory(name: String): ChildLook.Accessory =
        when (name) {
            "none" -> ChildLook.Accessory.OFF
            "bow" -> ChildLook.Accessory.BOW
            "clip" -> ChildLook.Accessory.CLIP
            "headband" -> ChildLook.Accessory.HEADBAND
            else -> throw SagaCopyNameException(name)
        }

    fun name(glasses: ChildLook.Glasses): String =
        when (glasses) {
            ChildLook.Glasses.ROUND -> "round"
            ChildLook.Glasses.SQUARE -> "square"
        }

    fun childGlasses(name: String): ChildLook.Glasses =
        when (name) {
            "round" -> ChildLook.Glasses.ROUND
            "square" -> ChildLook.Glasses.SQUARE
            else -> throw SagaCopyNameException(name)
        }
}
