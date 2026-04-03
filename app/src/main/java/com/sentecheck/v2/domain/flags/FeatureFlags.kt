package com.sentecheck.v2.domain.flags

import com.sentecheck.v2.data.prefs.SecurePrefs

interface FeatureFlags {
    val maxFreePeople: Int
    val isPremium: Boolean
}

// v1 — all values are local constants
// v2 — swap for RemoteFeatureFlags that fetches from backend with local fallback
class LocalFeatureFlags(private val prefs: SecurePrefs) : FeatureFlags {
    override val maxFreePeople: Int get() = 5
    override val isPremium: Boolean get() = prefs.isPremium
}
