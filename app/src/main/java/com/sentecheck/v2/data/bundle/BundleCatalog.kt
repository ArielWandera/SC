package com.sentecheck.v2.data.bundle

object BundleCatalog {

    const val DISCLAIMER =
        "Bundle prices are sourced from publicly available information and may not reflect " +
        "recent changes or current promotions. Always verify before purchasing — dial " +
        "*100*0# (MTN) or *175# (Airtel), or check their official apps."

    val all: List<BundleOffer> by lazy { buildList {
        // MTN
        addAll(mtnRegularData)
        addAll(mtnGagaNite)
        addAll(mtnGagaWeekend)
        addAll(mtnGagaWeekday)
        addAll(mtnGagaPulse)
        addAll(mtnVoice)
        addAll(mtnDailyCombo)
        addAll(mtnFreedomVoiceSuper)
        // Airtel
        addAll(airtelRegularData)
        addAll(airtelChillaxData)
        addAll(airtelNight)
        addAll(airtelFreakyWeekend)
        addAll(airtelMega4Dayz)
        addAll(airtelCombo)
        addAll(airtelVoice)
        addAll(airtelChillaxVoice)
    } }
}
