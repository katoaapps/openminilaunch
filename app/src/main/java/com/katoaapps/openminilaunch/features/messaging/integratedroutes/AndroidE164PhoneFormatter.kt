package com.katoaapps.openminilaunch.features.messaging.integratedroutes

import android.telephony.PhoneNumberUtils

/** Android-backed formatter kept behind a narrow interface so domain tests remain JVM-only. */
internal object AndroidE164PhoneFormatter : E164PhoneFormatter {
    override fun format(rawAddress: String, defaultRegion: String): String? =
        PhoneNumberUtils.formatNumberToE164(rawAddress, defaultRegion)
}
