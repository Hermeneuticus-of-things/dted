package com.dted.android

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Audit reproductibil al motorului GlideTypingEngine pe un corpus românesc diversificat:
 * cuvinte scurte, lungi, litere repetate, diacritice, perechi geometrice apropiate.
 * Măsoară acuratețea Top-1, Top-3 și timpul mediu de recunoaștere per cuvânt.
 */
class GlideTypingAuditTest {

    private fun qwertyCenters(): Map<Char, GlideTypingEngine.Point> {
        val map = mutableMapOf<Char, GlideTypingEngine.Point>()
        val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        val offsets = listOf(0f, 50f, 150f)
        for ((rIdx, row) in rows.withIndex()) {
            for ((cIdx, ch) in row.withIndex()) {
                map[ch] = GlideTypingEngine.Point(offsets[rIdx] + cIdx * 100f + 50f, rIdx * 120f + 60f)
            }
        }
        return map
    }

    private fun synthesizePath(word: String, centers: Map<Char, GlideTypingEngine.Point>): List<GlideTypingEngine.Point> {
        val norm = LocalDictionary.stripDiacritics(word)
        val pts = mutableListOf<GlideTypingEngine.Point>()
        for (i in norm.indices) {
            val p1 = centers[norm[i]] ?: continue
            pts.add(p1)
            if (i + 1 < norm.length) {
                val p2 = centers[norm[i + 1]] ?: continue
                // 3 puncte intermediare realiste între taste
                for (step in 1..3) {
                    val t = step / 4f
                    pts.add(GlideTypingEngine.Point(p1.x + (p2.x - p1.x) * t, p1.y + (p2.y - p1.y) * t))
                }
            }
        }
        return pts
    }

    @Test
    fun auditGlideTypingTop1Top3AndLatencyOnRomanianCorpus() {
        val centers = qwertyCenters()
        val corpus = listOf(
            "salut", "bună", "ziua", "mulțumesc", "frumos", "pentru", "pentru", "română",
            "tastatură", "dictare", "aplicație", "telefon", "mesaj", "proiect", "sistem",
            "copiii", "copii", "fata", "fața", "peste", "pește", "hermeneutică", "epistemologie",
            "fenomenologie", "transcendental", "ireductibilitate", "dicționar", "gramatică",
            "punctuație", "confidențialitate",
        ).distinct()

        var top1 = 0
        var top3 = 0
        val t0 = System.nanoTime()
        for (word in corpus) {
            val path = synthesizePath(word, centers)
            val res = GlideTypingEngine.recognize(path, centers, KeyboardState.Language.RO, limit = 3)
            val normW = LocalDictionary.stripDiacritics(word)
            if (res.firstOrNull()?.let { LocalDictionary.stripDiacritics(it) == normW } == true) top1++
            if (res.any { LocalDictionary.stripDiacritics(it) == normW }) top3++
        }
        val elapsedMs = (System.nanoTime() - t0) / 1_000_000.0
        val avgMs = elapsedMs / corpus.size
        val top1Pct = 100.0 * top1 / corpus.size
        val top3Pct = 100.0 * top3 / corpus.size
        println("GLIDE AUDIT RO (${corpus.size} cuvinte): Top-1=${"%.1f".format(top1Pct)}% ($top1/${corpus.size}), Top-3=${"%.1f".format(top3Pct)}% ($top3/${corpus.size}), avg=${"%.2f".format(avgMs)} ms/cuvânt")

        assertTrue("Top-3 Glide pe corpusul RO trebuie >= 80%, obținut $top3Pct%", top3Pct >= 80.0)
        assertTrue("Timpul mediu per cuvânt trebuie < 25 ms, obținut $avgMs ms", avgMs < 25.0)
    }
}
