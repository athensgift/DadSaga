package app.dadsaga.heroart

/**
 * Things the hero has earned and carries. Each lives in its own slot, chosen so it never clashes with what a dad
 * archetype already wears or holds.
 */
enum class HeroItem(
    val tier: Tier,
    internal val slot: Slot,
) {
    BURP_CLOTH(Tier.STANDARD, Slot.SHOULDER),
    BURP_CLOTH_GOLD(Tier.LEGENDARY, Slot.SHOULDER),
    MUG(Tier.STANDARD, Slot.LEFT_HAND),
    THERMOS(Tier.LEGENDARY, Slot.LEFT_HAND),
    DUCK(Tier.STANDARD, Slot.GROUND),
    BLOCKS(Tier.LEGENDARY, Slot.GROUND),
    DIAPER_BAG(Tier.STANDARD, Slot.HIP),
    MEGA_BAG(Tier.LEGENDARY, Slot.HIP),
    ;

    /**
     * Each skill has a first item and an upgrade. Upgrades read as special from their shape and a gold glow, not from
     * colour alone.
     */
    enum class Tier { STANDARD, LEGENDARY }

    internal enum class Slot {
        /** Over the left shoulder. */
        SHOULDER,

        /** In the left hand (the right hand holds the archetype's own item). */
        LEFT_HAND,

        /** On the ground, at the dad's feet. */
        GROUND,

        /** Worn crossbody: strap from the right shoulder, bag on the left hip. */
        HIP,
    }
}

/** What the hero carries: one item per slot at most, and up to four boss medals. */
internal data class HeroEquipment(
    val items: List<HeroItem> = emptyList(),
    val medals: Int = 0,
) {
    /** The last item of the slot: the one worn. */
    fun item(slot: HeroItem.Slot): HeroItem? = items.lastOrNull { it.slot == slot }
}
