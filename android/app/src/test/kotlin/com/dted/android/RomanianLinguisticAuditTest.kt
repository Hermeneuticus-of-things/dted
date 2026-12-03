package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.Normalizer

/**
 * Suită extinsă de audit și regresie lingvistică românească pentru LocalDictionary (Părțile II, VI, VII):
 * - Zero poluare EN/FR când limba activă este RO;
 * - Zero modificări false pe toate cele 20 de perechi contextuale/omonime din Secțiunea 3.2;
 * - Protecție integrală pentru toți cei 14 termeni specializați (Secțiunea 3.6) și nume proprii;
 * - Verificare directă a dicționarului extins LibreOffice Hunspell (`assets/dict_ro.txt`: 172k cuvinte, NFC, 0 cedile, flexiuni);
 * - Praguri de acceptare Secțiunea 8.3: 0 false pozitive, precizie autocorectare >= 99,5%, sugestii Top-3 >= 90%.
 */
class RomanianLinguisticAuditTest {

    @Test
    fun romanianSuggestionsDoNotPolluteWithEnglishOrFrenchWords() {
        val roHello = LocalDictionary.suggest("hel", KeyboardState.Language.RO)
        assertFalse("Nu trebuie să apară 'hello' în modul RO: $roHello", roHello.any { it.equals("hello", ignoreCase = true) })

        val roBonjour = LocalDictionary.suggest("bonj", KeyboardState.Language.RO)
        assertFalse("Nu trebuie să apară 'bonjour' în modul RO: $roBonjour", roBonjour.any { it.equals("bonjour", ignoreCase = true) })

        val roKeyboard = LocalDictionary.suggest("keyb", KeyboardState.Language.RO)
        assertFalse("Nu trebuie să apară 'keyboard' în modul RO: $roKeyboard", roKeyboard.any { it.equals("keyboard", ignoreCase = true) })
    }

    @Test
    fun allTwentyContextualConfusablePairsAreNeverAutoMutated() {
        val protectedForms = listOf(
            "sa", "s-a", "sau", "s-au", "ia", "i-a", "la", "l-a",
            "neam", "ne-am", "mai", "m-ai", "măi", "nai", "n-ai",
            "cea", "ce-a", "cel", "ce-l", "niciun", "nicio",
            "odată", "odata", "demult", "întruna", "intruna", "într-una", "intr-una",
            "fata", "fața", "fată", "peste", "pește", "masa", "masă",
            "copii", "copiii", "fi", "fii", "aceeași", "aceeasi", "aceiași", "aceiasi",
            "noștri", "nostri", "cara", "cară", "rau", "rău", "sara", "sară",
        )
        var falsePositives = 0
        for (word in protectedForms) {
            val corr = LocalDictionary.bestAutoCorrection(word, KeyboardState.Language.RO)
            if (corr != null) falsePositives++
            assertNull("Forma contextuală '$word' NU trebuie modificată automat (a devenit '$corr')", corr)
        }
        assertEquals("Numărul de false pozitive pe setul protejat trebuie să fie 0", 0, falsePositives)
    }

    @Test
    fun allFourteenSpecializedDomainTermsAndProperNounsAreProtected() {
        val specializedTerms = listOf(
            "hermeneutică", "epistemologie", "fenomenologie", "transcendental", "ireductibilitate",
            "jurisprudență", "criptografie", "confidențialitate", "infrastructură",
            "amortizare", "disponibilitate", "ontologie", "morfologie", "semantică",
        )
        val properAndTechTerms = listOf(
            "Brâncuși", "Eminescu", "Cluj-Napoca", "Timișoara", "ANAF", "ONNX", "NPU", "WER",
            "Snapdragon", "heideggerian", "metodologic", "fenomenologic",
        )
        for (term in specializedTerms) {
            assertEquals("Termenul '$term' trebuie clasificat VALID", LocalDictionary.WordClass.VALID, LocalDictionary.classifyWord(term, KeyboardState.Language.RO))
            assertNull("Termenul '$term' NU trebuie modificat automat", LocalDictionary.bestAutoCorrection(term, KeyboardState.Language.RO))
        }
        for (term in properAndTechTerms) {
            assertNull("Termenul protejat '$term' NU trebuie modificat automat", LocalDictionary.bestAutoCorrection(term, KeyboardState.Language.RO))
        }
    }

    @Test
    fun unambiguousDiacriticsPrecisionAndTop3SuggestionCriteriaPass() {
        val unambiguousDiacriticCases = mapOf(
            "buna" to "bună",
            "si" to "și",
            "in" to "în",
            "romana" to "română",
            "fara" to "fără",
            "dupa" to "după",
            "pana" to "până",
            "daca" to "dacă",
            "multumesc" to "mulțumesc",
            "romaneste" to "românește",
            "aplicatie" to "aplicație",
            "tastatura" to "tastatură",
            "dimineata" to "dimineață",
            "intrebare" to "întrebare",
            "raspuns" to "răspuns",
            "astazi" to "astăzi",
            "impreuna" to "împreună",
            "propozitie" to "propoziție",
            "dictionar" to "dicționar",
            "confidentialitate" to "confidențialitate",
            "infrastructura" to "infrastructură",
            "jurisprudenta" to "jurisprudență",
        )
        var correct = 0
        for ((input, expected) in unambiguousDiacriticCases) {
            val got = LocalDictionary.bestAutoCorrection(input, KeyboardState.Language.RO)
            assertEquals("Restaurare diacritică pentru '$input'", expected, got)
            if (got == expected) correct++
        }
        val precision = correct.toDouble() / unambiguousDiacriticCases.size
        assertTrue("Precizia autocorectării ($precision) trebuie să fie >= 99,5%", precision >= 0.995)

        // Verificăm sugestia potrivită în Top-3 pe prefixe/greșeli controlate (țintă >= 90%)
        val top3Cases = mapOf(
            "multum" to "mulțumesc",
            "aplica" to "aplicație",
            "tasta" to "tastatură",
            "herme" to "hermeneutică",
            "epist" to "epistemologie",
            "fenom" to "fenomenologie",
            "juris" to "jurisprudență",
            "cript" to "criptografie",
            "infra" to "infrastructură",
            "confi" to "confidențialitate",
        )
        var hits = 0
        for ((prefix, expected) in top3Cases) {
            val top3 = LocalDictionary.suggest(prefix, KeyboardState.Language.RO, limit = 3)
            if (top3.any { it.equals(expected, ignoreCase = true) }) hits++
        }
        val top3Rate = hits.toDouble() / top3Cases.size
        assertTrue("Rata Top-3 ($top3Rate) trebuie să fie >= 90%", top3Rate >= 0.90)
    }

    @Test
    fun bundledHunspellRomanianDictionaryHasValidUnicodeNfcZeroCedillasAndInflections() {
        val candidates = listOf(
            File("src/main/assets/dict_ro.txt"),
            File("app/src/main/assets/dict_ro.txt"),
            File("android/app/src/main/assets/dict_ro.txt"),
        )
        val dictFile = candidates.firstOrNull { it.isFile }
        assertTrue("dict_ro.txt trebuie să existe în assets/", dictFile != null)
        val words = HashSet<String>(180_000)
        var cedillas = 0
        var nonNfc = 0
        dictFile!!.bufferedReader(Charsets.UTF_8).useLines { lines ->
            for (raw in lines) {
                val w = raw.trim()
                if (w.isEmpty()) continue
                if ('\u015F' in w || '\u0163' in w || '\u015E' in w || '\u0162' in w) cedillas++
                if (!Normalizer.isNormalized(w, Normalizer.Form.NFC)) nonNfc++
                words.add(w.lowercase())
            }
        }
        assertTrue("Dicționarul RO trebuie să conțină >= 150.000 cuvinte (găsite: ${words.size})", words.size >= 150_000)
        assertEquals("Dicționarul RO nu trebuie să conțină nicio cedilă (ş/ţ)", 0, cedillas)
        assertEquals("Dicționarul RO trebuie să fie 100% normalizat Unicode NFC", 0, nonNfc)

        // Încărcăm lexiconul în LocalDictionary și verificăm recunoașterea morfologică (flexiuni)
        dictFile.bufferedReader(Charsets.UTF_8).useLines { LocalDictionary.loadFromLines(it) }
        val inflectionProbe = listOf(
            "cărțile", "cărților", "oamenilor", "copiilor", "frumoasă", "frumoșilor",
            "mergem", "mergeau", "mergând", "scriind", "scrisă", "vorbește", "vorbiseră",
            "învățăm", "învățaseră", "cunoașterii", "adevărului", "românești",
        )
        val found = inflectionProbe.count { LocalDictionary.isValidRomanianInflection(it) }
        assertTrue("Acoperire flexionară slabă: $found / ${inflectionProbe.size}", found >= inflectionProbe.size - 1)
    }
}
