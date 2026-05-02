package com.sentecheck.v2.data.bundle

enum class BundleType { DATA, VOICE, COMBO }

enum class TimeRestriction {
    NONE,       // available anytime
    NIGHT,      // midnight to ~10am
    WEEKDAY,    // Mon–Fri
    WEEKEND     // Thu/Fri–Mon depending on network
}

data class BundleOffer(
    val id: String,
    val network: String,                        // "MTN" | "AIRTEL"
    val type: BundleType,
    val series: String,                         // "GagaNite", "Freaky Friday", "Regular", etc.
    val sizeMb: Int? = null,                    // null = unlimited or voice-only
    val minutes: Int? = null,                   // null = data-only
    val price: Long,                            // UGX
    val validityDays: Int,                      // -1 = no expiry, 0 = time-window only
    val timeRestriction: TimeRestriction = TimeRestriction.NONE,
    val activeWindowStart: Int? = null,         // hour 0–23 (inclusive)
    val activeWindowEnd: Int? = null,           // hour 0–23 (exclusive)
    val isOnNet: Boolean = false,               // voice: same network only
    val appRestriction: String? = null,         // e.g. "TikTok" for Gaga4Pulse
    val dialCode: String? = null,
    val isUserAdded: Boolean = false,
    val needsVerification: Boolean = false      // price may be outdated — prompt user to verify
)
