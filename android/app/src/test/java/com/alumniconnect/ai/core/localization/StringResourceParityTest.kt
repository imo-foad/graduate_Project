package com.alumniconnect.ai.core.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * يضمن أن كل مفتاح نصي موجود في الإنجليزية موجود في العربية والعكس.
 *
 * ليه اختبار ملفات بدل اختبار موارد على الجهاز؟ لأن TestDebugUnitTest بيشتغل
 * على JVM بدون Android، والتحقق من الملفات مباشرة بيكشف أي ترجمة ناقصة قبل
 * ما توصل للمراجعة، وده أرخص وأسرع من اختبار instrumentation.
 */
class StringResourceParityTest {

    private val englishKeys = keysOf("values/strings.xml")
    private val arabicKeys = keysOf("values-ar/strings.xml")

    @Test
    fun englishResourceExists() {
        assertTrue("English strings must exist", englishKeys.isNotEmpty())
    }

    @Test
    fun arabicResourceExists() {
        assertTrue("Arabic strings must exist", arabicKeys.isNotEmpty())
    }

    @Test
    fun bothLanguagesDeclareTheSameKeys() {
        assertEquals(
            "Arabic and English resources must declare identical keys",
            englishKeys,
            arabicKeys
        )
    }

    @Test
    fun noResourceIsEmpty() {
        emptyValues("values/strings.xml").let {
            assertTrue("Empty English strings: $it", it.isEmpty())
        }
        emptyValues("values-ar/strings.xml").let {
            assertTrue("Empty Arabic strings: $it", it.isEmpty())
        }
    }

    @Test
    fun arabicIsActuallyLocalized() {
        val values = valuesOf("values-ar/strings.xml")
        // اسم العلامة التجارية لا يُترجم بالضرورة، لكن نصوص الأخطاء والتنقل لازم تختلف.
        val mustDiffer = listOf("error_no_internet", "nav_feed", "error_unauthorized")

        mustDiffer.forEach { key ->
            val arabic = values[key]
            assertTrue("Arabic value missing for $key", arabic != null)
            assertTrue("Arabic value for $key is still English", arabic!!.any { it.code > 0x5FF })
        }
    }

    private fun keysOf(relativePath: String): Set<String> = valuesOf(relativePath).keys

    private fun emptyValues(relativePath: String): List<String> =
        valuesOf(relativePath).filterValues { it.isBlank() }.keys.toList()

    private fun valuesOf(relativePath: String): Map<String, String> {
        val file = resourceFile(relativePath)
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        val values = LinkedHashMap<String, String>(nodes.length)
        for (index in 0 until nodes.length) {
            val element = nodes.item(index) as Element
            values[element.getAttribute("name")] = element.textContent
        }
        return values
    }

    private fun resourceFile(relativePath: String): File {
        val candidates = listOf(
            File("src/main/res/$relativePath"),
            File("app/src/main/res/$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: fail("Resource file not found: $relativePath (working dir: ${File(".").absolutePath})")
                .let { File(relativePath) }
    }
}
