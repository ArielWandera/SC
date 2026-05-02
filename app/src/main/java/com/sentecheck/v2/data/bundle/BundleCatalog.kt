package com.sentecheck.v2.data.bundle

object BundleCatalog {

    const val DISCLAIMER =
        "Bundle prices are sourced from publicly available information and may not reflect " +
        "recent changes or current promotions. Always verify before purchasing — dial " +
        "*100*0# (MTN) or *175# (Airtel), or check their official apps."

    val all: List<BundleOffer> = buildList {
        addAll(mtnRegularData)
        addAll(mtnGagaNite)
        addAll(mtnGagaWeekend)
        addAll(mtnGagaWeekday)
        addAll(mtnGagaPulse)
        addAll(mtnVoice)
        addAll(airtelRegularData)
        addAll(airtelNight)
        addAll(airtelFreakyWeekend)
        // TODO: Add Airtel Freaky Weekday bundles once prices are confirmed
        addAll(airtelVoice)
    }

    // -----------------------------------------------------------------------
    // MTN — Regular Data
    // -----------------------------------------------------------------------

    private val mtnRegularData = listOf(
        BundleOffer(
            id = "mtn_data_30mb_1d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 30, price = 250, validityDays = 1,
            dialCode = "*160*33#", needsVerification = true
        ),
        BundleOffer(
            id = "mtn_data_300mb_1d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 300, price = 2500, validityDays = 1,
            dialCode = "*160*33#"
        ),
        BundleOffer(
            id = "mtn_data_500mb_1d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 500, price = 2000, validityDays = 1,
            dialCode = "*160*33#"
        ),
        BundleOffer(
            id = "mtn_data_2gb_3d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 2000, price = 5000, validityDays = 3,
            dialCode = "*160*33#"
        ),
        BundleOffer(
            id = "mtn_data_4gb_14d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 4000, price = 25000, validityDays = 14,
            dialCode = "*160*33#", needsVerification = true
        ),
        BundleOffer(
            id = "mtn_data_10gb_30d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 10000, price = 50000, validityDays = 30,
            dialCode = "*160*33#", needsVerification = true
        ),
        BundleOffer(
            id = "mtn_data_20gb_30d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 20000, price = 45000, validityDays = 30,
            dialCode = "*160*33#", needsVerification = true
        ),
        BundleOffer(
            id = "mtn_data_25gb_30d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = 25000, price = 60000, validityDays = 30,
            dialCode = "*160*33#", needsVerification = true
        ),
        BundleOffer(
            id = "mtn_data_unlimited_30d", network = "MTN", type = BundleType.DATA,
            series = "Regular", sizeMb = null, price = 99000, validityDays = 30,
            dialCode = "*160*33#", needsVerification = true
        ),
    )

    // -----------------------------------------------------------------------
    // MTN — GagaNite (midnight–10am)
    // -----------------------------------------------------------------------

    private val mtnGagaNite = listOf(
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

    private val mtnGagaWeekend = listOf(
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

    private val mtnGagaWeekday = listOf(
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

    private val mtnGagaPulse = listOf(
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
    // MTN — Voice bundles (all-network)
    // -----------------------------------------------------------------------

    private val mtnVoice = listOf(
        BundleOffer(
            id = "mtn_voice_6min", network = "MTN", type = BundleType.VOICE,
            series = "Daily Voice", minutes = 6, price = 500, validityDays = 1,
            isOnNet = false, dialCode = "*100*21*1#"
        ),
        BundleOffer(
            id = "mtn_voice_10min", network = "MTN", type = BundleType.VOICE,
            series = "Daily Voice", minutes = 10, price = 700, validityDays = 1,
            isOnNet = false, dialCode = "*100*21*1#"
        ),
        BundleOffer(
            id = "mtn_voice_25min", network = "MTN", type = BundleType.VOICE,
            series = "Daily Voice", minutes = 25, price = 1000, validityDays = 1,
            isOnNet = false, dialCode = "*100*21*1#"
        ),
        BundleOffer(
            id = "mtn_voice_70min", network = "MTN", type = BundleType.VOICE,
            series = "Daily Voice", minutes = 70, price = 2000, validityDays = 1,
            isOnNet = false, dialCode = "*100*21*1#"
        ),
        BundleOffer(
            id = "mtn_voice_freedom_1250min", network = "MTN", type = BundleType.VOICE,
            series = "Freedom", minutes = 1250, price = 30000, validityDays = -1,
            isOnNet = false, dialCode = "*160#", needsVerification = true
        ),
    )

    // -----------------------------------------------------------------------
    // Airtel — Regular Data
    // -----------------------------------------------------------------------

    private val airtelRegularData = listOf(
        BundleOffer(
            id = "airtel_data_40mb_1d", network = "AIRTEL", type = BundleType.DATA,
            series = "Regular", sizeMb = 40, price = 500, validityDays = 1,
            dialCode = "*175#", needsVerification = true
        ),
        BundleOffer(
            id = "airtel_data_500mb_1d", network = "AIRTEL", type = BundleType.DATA,
            series = "Regular", sizeMb = 500, price = 2000, validityDays = 1,
            dialCode = "*175#"
        ),
        BundleOffer(
            id = "airtel_data_55gb_7d", network = "AIRTEL", type = BundleType.DATA,
            series = "Regular", sizeMb = 5500, price = 15000, validityDays = 7,
            dialCode = "*175#", needsVerification = true
        ),
        BundleOffer(
            id = "airtel_data_12gb_30d", network = "AIRTEL", type = BundleType.DATA,
            series = "Regular", sizeMb = 12000, price = 36400, validityDays = 30,
            dialCode = "*175#", needsVerification = true
        ),
    )

    // -----------------------------------------------------------------------
    // Airtel — Night Bundles (midnight–10am)
    // -----------------------------------------------------------------------

    private val airtelNight = listOf(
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
            dialCode = "*175*2*6#", needsVerification = true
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

    private val airtelFreakyWeekend = listOf(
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
    // Airtel — Voice (BOONA all-network)
    // -----------------------------------------------------------------------

    private val airtelVoice = listOf(
        BundleOffer(
            id = "airtel_boona_45min_7d", network = "AIRTEL", type = BundleType.VOICE,
            series = "BOONA", minutes = 45, price = 2000, validityDays = 7,
            isOnNet = false, dialCode = "*175#", needsVerification = true
        ),
        BundleOffer(
            id = "airtel_boona_225min_7d", network = "AIRTEL", type = BundleType.VOICE,
            series = "BOONA", minutes = 225, price = 6000, validityDays = 7,
            isOnNet = false, dialCode = "*175#", needsVerification = true
        ),
    )
}
