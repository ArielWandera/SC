package com.sentecheck.v2.data.bundle

// -----------------------------------------------------------------------
// Airtel — Regular Data (verified from *175# USSD screenshots)
// -----------------------------------------------------------------------

internal val airtelRegularData = listOf(
    // Daily
    BundleOffer(
        id = "airtel_data_30mb_1d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 30, price = 250, validityDays = 1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_70mb_1d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 70, price = 500, validityDays = 1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_300mb_1d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 300, price = 1000, validityDays = 1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_1gb_2d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 1000, price = 2000, validityDays = 2,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_1500mb_1d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 1500, price = 3000, validityDays = 1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_2600mb_3d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 2600, price = 5000, validityDays = 3,
        dialCode = "*175#"
    ),
    // Weekly
    BundleOffer(
        id = "airtel_data_1500mb_7d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 1500, price = 5000, validityDays = 7,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_5500mb_7d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 5500, price = 15000, validityDays = 7,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_11gb_7d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 11000, price = 25000, validityDays = 7,
        dialCode = "*175#"
    ),
    // Monthly
    BundleOffer(
        id = "airtel_data_3250mb_30d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 3250, price = 10000, validityDays = 30,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_12gb_30d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 12000, price = 30000, validityDays = 30,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_22gb_30d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 22000, price = 50000, validityDays = 30,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_48gb_30d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 48000, price = 100000, validityDays = 30,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_data_75gb_30d", network = "AIRTEL", type = BundleType.DATA,
        series = "Regular", sizeMb = 75000, price = 150000, validityDays = 30,
        dialCode = "*175#"
    ),
)

// -----------------------------------------------------------------------
// Airtel — Chillax Data (No Expiry, verified from *175# USSD screenshots)
// -----------------------------------------------------------------------

internal val airtelChillaxData = listOf(
    BundleOffer(
        id = "airtel_chillax_100mb", network = "AIRTEL", type = BundleType.DATA,
        series = "Chillax", sizeMb = 100, price = 1000, validityDays = -1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_1300mb", network = "AIRTEL", type = BundleType.DATA,
        series = "Chillax", sizeMb = 1300, price = 5000, validityDays = -1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_2gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Chillax", sizeMb = 2000, price = 7500, validityDays = -1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_5gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Chillax", sizeMb = 5000, price = 16000, validityDays = -1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_8gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Chillax", sizeMb = 8000, price = 25000, validityDays = -1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_17gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Chillax", sizeMb = 17000, price = 50000, validityDays = -1,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_40gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Chillax", sizeMb = 40000, price = 100000, validityDays = -1,
        dialCode = "*175#"
    ),
)

// -----------------------------------------------------------------------
// Airtel — Night Data Bundles (midnight–10am)
// -----------------------------------------------------------------------

internal val airtelNight = listOf(
    BundleOffer(
        id = "airtel_night_1gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Night Bundle", sizeMb = 1000, price = 2000, validityDays = 1,
        timeRestriction = TimeRestriction.NIGHT, activeWindowStart = 0, activeWindowEnd = 6,
        dialCode = "*175*2*6#", needsVerification = true
    ),
    BundleOffer(
        id = "airtel_night_2gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Night Bundle", sizeMb = 2000, price = 2000, validityDays = 1,
        timeRestriction = TimeRestriction.NIGHT, activeWindowStart = 0, activeWindowEnd = 10,
        dialCode = "*175*2*6#"
    ),
    BundleOffer(
        id = "airtel_night_5gb", network = "AIRTEL", type = BundleType.DATA,
        series = "Night Bundle", sizeMb = 5000, price = 4000, validityDays = 1,
        timeRestriction = TimeRestriction.NIGHT, activeWindowStart = 0, activeWindowEnd = 10,
        dialCode = "*175*2*6#", needsVerification = true
    ),
)

// -----------------------------------------------------------------------
// Airtel — Freaky Friday/Weekend (data + voice combo, Thu–Mon)
// -----------------------------------------------------------------------

internal val airtelFreakyWeekend = listOf(
    BundleOffer(
        id = "airtel_freaky_3gb", network = "AIRTEL", type = BundleType.COMBO,
        series = "Freaky Friday", sizeMb = 3000, minutes = 15, price = 4500,
        validityDays = 4, timeRestriction = TimeRestriction.WEEKEND,
        dialCode = "*149*10#", needsVerification = true
    ),
    BundleOffer(
        id = "airtel_freaky_55gb", network = "AIRTEL", type = BundleType.COMBO,
        series = "Freaky Friday", sizeMb = 5500, minutes = 30, price = 6500,
        validityDays = 4, timeRestriction = TimeRestriction.WEEKEND,
        dialCode = "*149*10#", needsVerification = true
    ),
    BundleOffer(
        id = "airtel_freaky_65gb", network = "AIRTEL", type = BundleType.COMBO,
        series = "Freaky Friday", sizeMb = 6500, minutes = 30, price = 7500,
        validityDays = 4, timeRestriction = TimeRestriction.WEEKEND,
        dialCode = "*149*10#", needsVerification = true
    ),
)

// -----------------------------------------------------------------------
// Airtel — Mega 4 Dayz (data + voice combo, 4 days)
// -----------------------------------------------------------------------

internal val airtelMega4Dayz = listOf(
    BundleOffer(
        id = "airtel_mega4d_5gb_20min", network = "AIRTEL", type = BundleType.COMBO,
        series = "Mega 4 Dayz", sizeMb = 5000, minutes = 20, price = 7000, validityDays = 4,
        dialCode = "*175#", needsVerification = true
    ),
    BundleOffer(
        id = "airtel_mega4d_8gb_20min", network = "AIRTEL", type = BundleType.COMBO,
        series = "Mega 4 Dayz", sizeMb = 8000, minutes = 20, price = 10000, validityDays = 4,
        dialCode = "*175#", needsVerification = true
    ),
)

// -----------------------------------------------------------------------
// Airtel — Data + Voice Combo (verified from *175# USSD screenshots)
// -----------------------------------------------------------------------

internal val airtelCombo = listOf(
    BundleOffer(
        id = "airtel_combo_2gb_75min_7d", network = "AIRTEL", type = BundleType.COMBO,
        series = "Airtel Combo", sizeMb = 2000, minutes = 75, price = 7500, validityDays = 7,
        isOnNet = true, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_combo_3gb_100min_7d", network = "AIRTEL", type = BundleType.COMBO,
        series = "Airtel Combo", sizeMb = 3000, minutes = 100, price = 10000, validityDays = 7,
        isOnNet = true, dialCode = "*175#"
    ),
    // 3GB+150Min(Airtel)+50Min(AllNetworks) — using total minutes (200)
    BundleOffer(
        id = "airtel_combo_3gb_200min_30d", network = "AIRTEL", type = BundleType.COMBO,
        series = "Airtel Combo", sizeMb = 3000, minutes = 200, price = 15000, validityDays = 30,
        dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_combo_5gb_450min_30d", network = "AIRTEL", type = BundleType.COMBO,
        series = "Airtel Combo", sizeMb = 5000, minutes = 450, price = 25000, validityDays = 30,
        isOnNet = true, dialCode = "*175#"
    ),
    // 10GB+400Min(Airtel)+100Min(AllNetworks) — using total minutes (500)
    BundleOffer(
        id = "airtel_combo_10gb_500min_30d", network = "AIRTEL", type = BundleType.COMBO,
        series = "Airtel Combo", sizeMb = 10000, minutes = 500, price = 30000, validityDays = 30,
        dialCode = "*175#"
    ),
    // 20GB+800Min(Airtel)+200Min(AllNetworks) — using total minutes (1000)
    BundleOffer(
        id = "airtel_combo_20gb_1000min_30d", network = "AIRTEL", type = BundleType.COMBO,
        series = "Airtel Combo", sizeMb = 20000, minutes = 1000, price = 50000, validityDays = 30,
        dialCode = "*175#"
    ),
)

// -----------------------------------------------------------------------
// Airtel — Voice bundles (verified from *175# USSD screenshots)
// -----------------------------------------------------------------------

internal val airtelVoice = listOf(
    // Daily Voice — on-net (Airtel to Airtel)
    BundleOffer(
        id = "airtel_voice_daily_140min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 140, price = 2000, validityDays = 1,
        isOnNet = true, dialCode = "*175#"
    ),
    // Daily Voice — all networks
    BundleOffer(
        id = "airtel_voice_daily_70min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 70, price = 2000, validityDays = 1,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_daily_25min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 25, price = 1000, validityDays = 1,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_daily_6min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Daily Voice", minutes = 6, price = 500, validityDays = 1,
        isOnNet = false, dialCode = "*175#"
    ),
    // Daily Voice + 5MB + 5SMS combos
    BundleOffer(
        id = "airtel_combo_daily_60min_5mb", network = "AIRTEL", type = BundleType.COMBO,
        series = "Daily Voice", minutes = 60, sizeMb = 5, price = 1000, validityDays = 1,
        isOnNet = true, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_combo_daily_20min_5mb", network = "AIRTEL", type = BundleType.COMBO,
        series = "Daily Voice", minutes = 20, sizeMb = 5, price = 550, validityDays = 1,
        isOnNet = true, dialCode = "*175#"
    ),
    // Night Voice (11pm–7am)
    BundleOffer(
        id = "airtel_voice_night_30min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Night Voice", minutes = 30, price = 300, validityDays = 1,
        timeRestriction = TimeRestriction.NIGHT, activeWindowStart = 23, activeWindowEnd = 7,
        dialCode = "*175#"
    ),
    // Weekly Voice — on-net
    BundleOffer(
        id = "airtel_voice_weekly_400min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 400, price = 6000, validityDays = 7,
        isOnNet = true, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_weekly_200min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 200, price = 3500, validityDays = 7,
        isOnNet = true, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_weekly_50min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 50, price = 2000, validityDays = 7,
        isOnNet = true, dialCode = "*175#"
    ),
    // Weekly Voice — all networks
    BundleOffer(
        id = "airtel_voice_weekly_250min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 250, price = 10000, validityDays = 7,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_weekly_90min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 90, price = 5000, validityDays = 7,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_weekly_40min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 40, price = 2500, validityDays = 7,
        isOnNet = false, dialCode = "*175#"
    ),
    // 30-day on-net (appears in both weekly and monthly USSD menus)
    BundleOffer(
        id = "airtel_voice_600min_30d", network = "AIRTEL", type = BundleType.VOICE,
        series = "Weekly Voice", minutes = 600, price = 10000, validityDays = 30,
        isOnNet = true, dialCode = "*175#"
    ),
    // Monthly Voice — on-net
    BundleOffer(
        id = "airtel_voice_monthly_2000min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 2000, price = 30000, validityDays = 30,
        isOnNet = true, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_monthly_750min_14d", network = "AIRTEL", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 750, price = 10000, validityDays = 14,
        isOnNet = true, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_monthly_125min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 125, price = 5000, validityDays = 30,
        isOnNet = true, dialCode = "*175#"
    ),
    // Monthly Voice — all networks
    BundleOffer(
        id = "airtel_voice_monthly_800min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 800, price = 30000, validityDays = 30,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_monthly_400min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 400, price = 20000, validityDays = 30,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_voice_monthly_160min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Monthly Voice", minutes = 160, price = 10000, validityDays = 30,
        isOnNet = false, dialCode = "*175#"
    ),
)

// -----------------------------------------------------------------------
// Airtel — Chillax Voice (No Expiry, verified from *175# USSD screenshots)
// -----------------------------------------------------------------------

internal val airtelChillaxVoice = listOf(
    // On-net (Airtel to Airtel)
    BundleOffer(
        id = "airtel_chillax_voice_5000min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Chillax", minutes = 5000, price = 75000, validityDays = -1,
        isOnNet = true, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_voice_3000min", network = "AIRTEL", type = BundleType.VOICE,
        series = "Chillax", minutes = 3000, price = 50000, validityDays = -1,
        isOnNet = true, dialCode = "*175#"
    ),
    // All Networks
    BundleOffer(
        id = "airtel_chillax_voice_4500min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Chillax", minutes = 4500, price = 75000, validityDays = -1,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_voice_2500min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Chillax", minutes = 2500, price = 50000, validityDays = -1,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_voice_1300min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Chillax", minutes = 1300, price = 30000, validityDays = -1,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_voice_200min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Chillax", minutes = 200, price = 10000, validityDays = -1,
        isOnNet = false, dialCode = "*175#"
    ),
    BundleOffer(
        id = "airtel_chillax_voice_90min_all", network = "AIRTEL", type = BundleType.VOICE,
        series = "Chillax", minutes = 90, price = 5000, validityDays = -1,
        isOnNet = false, dialCode = "*175#"
    ),
)
