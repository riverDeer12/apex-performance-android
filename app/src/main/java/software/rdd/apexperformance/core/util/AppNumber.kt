package software.rdd.apexperformance.core.util

import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale

// Numbers in the app's language, the same on every screen: "72,5" in Croatian,
// Italian and German, "72.5" in English. AppLanguage.wrap sets the default
// locale to the app's language (the device's when "System" is picked).
object AppNumber {
    fun text(
        value: Double,
        maxFractionDigits: Int = 0,
        minFractionDigits: Int = 0,
        grouping: Boolean = false,
        locale: Locale = Locale.getDefault()
    ): String =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = minFractionDigits
            maximumFractionDigits = maxFractionDigits
            isGroupingUsed = grouping
            roundingMode = RoundingMode.HALF_UP
        }.format(value)
}
