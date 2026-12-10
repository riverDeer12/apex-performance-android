package software.rdd.apexperformance.core.util

import androidx.annotation.StringRes
import software.rdd.apexperformance.ApexApp
import software.rdd.apexperformance.R

// Texts and language of the app for code outside composables. Logic takes a
// StringProvider (AppStrings by default), so unit tests can pass their own
// without an Android Context.
interface StringProvider {
    // "hr", "en", "it" or "de": the language the app's texts are shown in.
    val languageCode: String

    fun string(@StringRes id: Int, vararg args: Any): String

    // Translation of a value from the API (e.g. an error code), or the value itself.
    fun forKey(key: String): String
}

object AppStrings : StringProvider {
    override val languageCode: String
        get() = ApexApp.appContext.getString(R.string.app_language_code)

    override fun string(@StringRes id: Int, vararg args: Any): String =
        ApexApp.appContext.getString(id, *args)

    override fun forKey(key: String): String = localizedKey(key, ApexApp.appContext)
}
