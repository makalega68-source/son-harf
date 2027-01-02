package com.sonharf.game

/** A selection is not an entitlement. A draft never mutates the saved village. */
internal data class VillageAppearance(val roof: Int = 0, val banner: Int = 0, val night: Boolean = false) {
    init {
        require(roof in 0..2 && banner in 0..2)
    }

    fun nextRoof() = copy(roof = (roof + 1) % 3)
    fun nextBanner() = copy(banner = (banner + 1) % 3)
    fun toggleNight() = copy(night = !night)
}

/** A user can inspect any house, but only the next tier can be bought. */
internal fun villageUpgradeAllowed(owned: Int, preview: Int, seals: Long, cost: Int?): Boolean =
    owned in 0..2 && (preview == owned || preview == owned + 1) &&
        cost != null && cost > 0 && seals >= cost
