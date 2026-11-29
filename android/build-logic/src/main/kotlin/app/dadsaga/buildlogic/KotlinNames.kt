package app.dadsaga.buildlogic

/** Names a generator must not write as an identifier: Java's and Kotlin's keywords. */
internal object KotlinNames {
    val reserved: Set<String> =
        listOf(
            "abstract assert boolean break byte case catch char class const continue default do double else enum",
            "extends false final finally float for goto if implements import instanceof int interface long native",
            "new null package private protected public return short static strictfp super switch synchronized this",
            "throw throws transient true try void volatile while as fun in is object typealias typeof val var when",
        ).flatMap { it.split(' ') }.toSet()
}
