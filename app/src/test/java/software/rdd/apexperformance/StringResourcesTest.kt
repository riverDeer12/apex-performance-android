package software.rdd.apexperformance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import software.rdd.apexperformance.core.util.resourceName
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

// The four languages of the app (English by default, Croatian, Italian, German)
// have the same texts with the same placeholders.
class StringResourcesTest {

    private class Entry(val text: String, val quantities: Set<String>)

    // Unit tests run in the module folder; the project folder works too.
    private val resDir: File = listOf(File("src/main/res"), File("app/src/main/res")).first { it.isDirectory }

    // Keys of texts that aren't translated (e.g. app_name); a language may still repeat them.
    private val untranslatable = mutableSetOf<String>()

    private fun load(folder: String): Map<String, Entry> {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File(resDir, "$folder/strings.xml"))
        val nodes = document.documentElement.childNodes
        val entries = mutableMapOf<String, Entry>()
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as? Element ?: continue
            if (element.tagName !in setOf("string", "plurals", "string-array")) continue
            if (element.getAttribute("translatable") == "false") {
                untranslatable += element.getAttribute("name")
                continue
            }
            val items = element.getElementsByTagName("item")
            val quantities = (0 until items.length).mapNotNull { (items.item(it) as Element).getAttribute("quantity").ifEmpty { null } }.toSet()
            entries[element.getAttribute("name")] = Entry(element.textContent, quantities)
        }
        return entries
    }

    private val base = load("values")
    private val translations = listOf("values-hr", "values-it", "values-de")
        .associateWith { folder -> load(folder) - untranslatable }

    private val placeholder = Regex("""%(\d+[$])?[-#+ 0,(]*\d*(\.\d+)?[sdfx]""")

    private fun placeholders(text: String): Set<String> = placeholder.findAll(text).map { it.value }.toSet()

    @Test
    fun everyLanguageHasExactlyTheSameKeys() {
        assertTrue(base.size > 100)
        for ((folder, strings) in translations) {
            assertEquals("missing in $folder", emptySet<String>(), base.keys - strings.keys)
            assertEquals("only in $folder", emptySet<String>(), strings.keys - base.keys)
        }
    }

    @Test
    fun translationsKeepThePlaceholders() {
        for ((folder, strings) in translations) {
            for ((key, entry) in base) {
                val translated = strings[key] ?: continue
                assertEquals("$folder/$key", placeholders(entry.text), placeholders(translated.text))
            }
        }
    }

    @Test
    fun noTextIsEmptyAndPluralsHaveOther() {
        for ((folder, strings) in translations + ("values" to base)) {
            for ((key, entry) in strings) {
                assertTrue("$folder/$key is empty", entry.text.isNotBlank())
                if (entry.quantities.isNotEmpty()) assertTrue("$folder/$key has no other", "other" in entry.quantities)
            }
        }
    }

    // API values (error codes, request types) are looked up by resourceName(),
    // so a key that isn't already in that form could never be found.
    // Error codes the API answers with (ErrorCodes on the API), so none is shown as a bare number.
    @Test
    fun apiErrorCodesHaveTexts() {
        for (code in listOf("1201", "1306")) assertTrue(code, base.containsKey(resourceName(code)))
    }

    @Test
    fun everyKeyIsInTheFormApiValuesAreLookedUpIn() {
        for (key in base.keys) assertEquals(key, resourceName(key))
    }
}
