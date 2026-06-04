package com.sentecheck.v2.data.bundle

// -----------------------------------------------------------------------
// MTN — Regular Data (verified from *160*33# USSD screenshots)
// -----------------------------------------------------------------------

internal val mtnRegularData = listOf(
    // Daily
    BundleOffer(
        id = "mtn_data_30mb_1d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 30, price = 250, validityDays = 1,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_70mb_1d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 70, price = 500, validityDays = 1,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_165mb_1d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 165, price = 1000, validityDays = 1,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_500mb_1d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 500, price = 2000, validityDays = 1,
        dialCode = "*160*33#"
    ),
    // 3-day
    BundleOffer(
        id = "mtn_data_2gb_3d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 2000, price = 5000, validityDays = 3,
        dialCode = "*160*33#"
    ),
    // Weekly
    BundleOffer(
        id = "mtn_data_3500mb_7d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 3500, price = 10000, validityDays = 7,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_12gb_7d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 12000, price = 28000, validityDays = 7,
        dialCode = "*160*33#"
    ),
    // Monthly
    BundleOffer(
        id = "mtn_data_1500mb_30d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 1500, price = 6500, validityDays = 30,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_3200mb_30d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 3200, price = 10000, validityDays = 30,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_10gb_30d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 10000, price = 26000, validityDays = 30,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_22gb_30d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 22000, price = 50000, validityDays = 30,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_48gb_30d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 48000, price = 100000, validityDays = 30,
        dialCode = "*160*33#"
    ),
    BundleOffer(
        id = "mtn_data_85gb_30d", network = "MTN", type = BundleType.DATA,
        series = "Regular", sizeMb = 85000, price = 170000, validityDays = 30,
        dialCode = "*160*33#"
    ),
)

// -----------------------------------------------------------------------
// MTN — GagaNite (midnight–10am)
// -----------------------------------------------------------------------

internal val mtnGagaNite = listOf(
    BundleOffer(
        id = "mtn_gaganite_2gb", network = "MTN", type = BundleType.DATA,
        series = "GagaNite", sizeMb = 2000, price = 2000, validityDays = 1,
        timeRestriction = TimeRestriction.NIGHT, activeWindowStart = 0, activeWindowEnd = 10,
        dialCode = "*100*0#"
    ),
    BundleOffer(
        id = "mtn_gaganite_5gb", network = "MTN", type = BundleType.DATA,
        series = "GagaNite", sizeMb = 5000, price = 4000, validityDays = 1,
        timeRestriction = TimeRestriction.NIGHT, activeWindowStart = 0, activeWindowEnd = 10,
        dialCode = "*100*0#"
    ),
)

// -----------------------------------------------------------------------
// MTN — Gaga Weekend (data + voice combo, Fri–Sun)
// -----------------------------------------------------------------------

internal val mtnGagaWeekend = listOf(
    BundleOffer(
        id = "mtn_gaga_wknd_4gb", network = "MTN", type = BundleType.COMBO,
        series = "Gaga Weekend", sizeMb = 4500, minutes = 20, price = 6000,
        validityDays = 3, timeRestriction = TimeRestriction.WEEKEND, dialCode = "*100*0#"
    ),
    BundleOffer(
        id = "mtn_gaga_wknd_6gb", network = "MTN", type = BundleType.COMBO,
        series = "Gaga Weekend", sizeMb = 6000, minutes = 20, price = 8000,
        validityDays = 3, timeRestriction = TimeRestriction.WEEKEND, dialCode = "*100*0#"
    ),
    BundleOffer(
        id = "mtn_gaga_wknd_8gb", network = "MTN", type = BundleType.COMBO,
        series = "Gaga Weekend", sizeMb = 8000, minutes = 20, price = 10000,
        validityDays = 3, timeRestriction = TimeRestriction.WEEKEND, dialCode = "*100*0#"
    ),
)

// -----------------------------------------------------------------------
// MTN — Gaga4Dayzzz (data + voice combo, weekday)
// -----------------------------------------------------------------------

internal val mtnGagaWeekday = listOf(
    BundleOffer(
        id = "mtn_gaga_wkdy_5gb", network = "MTN", type = BundleType.COMBO,
        series = "Gaga4Dayzzz", sizeMb = 5000, minutes = 20, price = 7000,
        validityDays = 1, timeRestriction = TimeRestriction.WEEKDAY,
        dialCode = "*100*0#", needsVerification = true
    ),
)

// -----------------------------------------------------------------------
// MTN — Gaga4Pulse (TikTok data)
// -----------------------------------------------------------------------

internal val mtnGagaPulse = listOf(
    BundleOffer(
        id = "mtn_pulse_28gb", network = "MTN", type = BundleType.DATA,
        series = "Gaga4Pulse", sizeMb = 2800, price = 3000, validityDays = 3,
        appRestriction = "TikTok", dialCode = "*100*0#", needsVerification = true
    ),
    BundleOffer(
        id = "mtn_pulse_35gb", network = "MTN", type = BundleType.DATA,
        series = "Gaga4Pulse", sizeMb = 3500, price = 4000, validityDays = 3,
        appRestriction = "TikTok", dialCode = "*100*0#", needsVerification = true
    ),
    BundleOffer(
        id = "mtn_pulse_45gb", network = "MTN", type = BundleType.DATA,
        series = "Gaga4Pulse", sizeMb = 4500, price = 5000, validityDays = 3,
        appRestriction = "TikTok", dialCode = "*100*0#", needsVerification = true
    ),
)

// -----------------------------------------------------------------------
// MTN — Voice bundles (verified from *100*21# USSD screenshots)
// -----------------------------------------------------------------------

internal val mtnVoice = listOf(
    // Daily Voice
    BundleOffer(
        id = "mtn_voice_daily_9min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 9, price = 550, validityDays = 1,
        isOnNet = false, dialCode = "*100*21*1#"
    ),
    BundleOffer(
        id = "mtn_voice_daily_15min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 15, price = 750, validityDays = 1,
        isOnNet = false, dialCode = "*100*21*1#"
    ),
    BundleOffer(
        id = "mtn_voice_daily_40min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 40, price = 1100, validityDays = 1,
        isOnNet = false, dialCode = "*100*21*1#"
    ),
    BundleOffer(
        id = "mtn_voice_daily_70min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 70, price = 2000, validityDays = 1,
        isOnNet = false, dialCode = "*100*21*1#"
    ),
    BundleOffer(
        id = "mtn_voice_daily_140min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 140, price = 2000, validityDays = 1,
        isOnNet = true, dialCode = "*100*21*1#"
    ),
    BundleOffer(
        id = "mtn_voice_night_30min", network = "MTN", type = BundleType.VOICE,
        series = "Night Voice", minutes = 30, price = 300, validityDays = 1,
        timeRestriction = TimeRestriction.NIGHT, activeWindowStart = 23, activeWindowEnd = 7,
        dialCode = "*100*21*1#"
    ),
    // Legacy daily — may appear in older SMS history
    BundleOffer(
        id = "mtn_voice_legacy_6min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 6, price = 500, validityDays = 1,
        needsVerification = true
    ),
    BundleOffer(
        id = "mtn_voice_legacy_10min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 10, price = 700, validityDays = 1,
        needsVerification = true
    ),
    BundleOffer(
        id = "mtn_voice_legacy_25min", network = "MTN", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 25, price = 1000, validityDays = 1,
        needsVerification = true
    ),
    // Weekly Voice
    BundleOffer(
        id = "mtn_voice_weekly_80min", network = "MTN", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 80, price = 2000, validityDays = 7,
        dialCode = "*100*21*2#"
    ),
    BundleOffer(
        id = "mtn_voice_weekly_200min", network = "MTN", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 200, price = 3500, validityDays = 7,
        dialCode = "*100*21*2#"
    ),
    BundleOffer(
        id = "mtn_voice_weekly_400min", network = "MTN", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 400, price = 5000, validityDays = 7,
        dialCode = "*100*21*2#"
    ),
    BundleOffer(
        id = "mtn_voice_weekly_1000min", network = "MTN", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 1000, price = 10000, validityDays = 7,
        dialCode = "*100*21*2#"
    ),
    // Monthly Voice
    BundleOffer(
        id = "mtn_voice_monthly_125min", network = "MTN", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 125, price = 5000, validityDays = 30,
        dialCode = "*100*21*3#"
    ),
    BundleOffer(
        id = "mtn_voice_monthly_600min", network = "MTN", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 600, price = 10000, validityDays = 30,
        dialCode = "*100*21*3#"
    ),
    BundleOffer(
        id = "mtn_voice_monthly_1300min", network = "MTN", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 1300, price = 20000, validityDays = 30,
        dialCode = "*100*21*3#"
    ),
    BundleOffer(
        id = "mtn_voice_monthly_2400min", network = "MTN", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 2400, price = 35000, validityDays = 30,
        dialCode = "*100*21*3#"
    ),
    BundleOffer(
        id = "mtn_voice_monthly_4500min", network = "MTN", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 4500, price = 50000, validityDays = 30,
        dialCode = "*100*21*3#"
    ),
    // Freedom Voice — All Networks
    BundleOffer(
        id = "mtn_voice_freedom_90min", network = "MTN", type = BundleType.VOICE,
        series = "Freedom", minutes = 90, price = 5000, validityDays = 30,
        isOnNet = false, dialCode = "*160#"
    ),
    BundleOffer(
        id = "mtn_voice_freedom_200min", network = "MTN", type = BundleType.VOICE,
        series = "Freedom", minutes = 200, price = 10000, validityDays = 30,
        isOnNet = false, dialCode = "*160#"
    ),
    BundleOffer(
        id = "mtn_voice_freedom_1300min", network = "MTN", type = BundleType.VOICE,
        series = "Freedom", minutes = 1300, price = 30000, validityDays = 30,
        isOnNet = false, dialCode = "*160#"
    ),
    BundleOffer(
        id = "mtn_voice_freedom_2500min", network = "MTN", type = BundleType.VOICE,
        series = "Freedom", minutes = 2500, price = 50000, validityDays = 30,
        isOnNet = false, dialCode = "*160#"
    ),
    BundleOffer(
        id = "mtn_voice_freedom_4500min", network = "MTN", type = BundleType.VOICE,
        series = "Freedom", minutes = 4500, price = 75000, validityDays = 30,
        isOnNet = false, dialCode = "*160#"
    ),
)

// -----------------------------------------------------------------------
// MTN — Daily Combo (voice + data + SMS)
// -----------------------------------------------------------------------

internal val mtnDailyCombo = listOf(
    BundleOffer(
        id = "mtn_combo_daily_70min_5mb", network = "MTN", type = BundleType.COMBO,
        series = "Daily Combo", minutes = 70, sizeMb = 5, price = 1100, validityDays = 1,
        dialCode = "*100*21*1#"
    ),
    BundleOffer(
        id = "mtn_combo_daily_20min_5mb", network = "MTN", type = BundleType.COMBO,
        series = "Daily Combo", minutes = 20, sizeMb = 5, price = 550, validityDays = 1,
        dialCode = "*100*21*1#"
    ),
)

// -----------------------------------------------------------------------
// MTN — FreedomVoiceSuper Combo (MTN-MTN + All-Net mins + data)
// -----------------------------------------------------------------------

internal val mtnFreedomVoiceSuper = listOf(
    BundleOffer(
        id = "mtn_combo_fvs_70min_1gb_7d", network = "MTN", type = BundleType.COMBO,
        series = "FreedomVoiceSuper", minutes = 70, sizeMb = 1000, price = 5000, validityDays = 7,
        dialCode = "*160#"
    ),
    BundleOffer(
        id = "mtn_combo_fvs_600min_5gb_30d", network = "MTN", type = BundleType.COMBO,
        series = "FreedomVoiceSuper", minutes = 600, sizeMb = 5000, price = 25000, validityDays = 30,
        dialCode = "*160#"
    ),
    BundleOffer(
        id = "mtn_combo_fvs_1400min_14gb_30d", network = "MTN", type = BundleType.COMBO,
        series = "FreedomVoiceSuper", minutes = 1400, sizeMb = 14000, price = 50000, validityDays = 30,
        dialCode = "*160#"
    ),
    BundleOffer(
        id = "mtn_combo_fvs_1200min_20gb", network = "MTN", type = BundleType.COMBO,
        series = "FreedomVoiceSuper", minutes = 1200, sizeMb = 20000, price = 70000, validityDays = -1,
        dialCode = "*160#"
    ),
)
