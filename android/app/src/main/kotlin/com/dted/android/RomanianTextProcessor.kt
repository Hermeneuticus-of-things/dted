package com.dted.android

import java.text.Normalizer

/**
 * Procesare de text în limba română (paritate cu D&Ted Desktop):
 * - normalizare diacritice (ş/ţ -> ș/ț, NFC);
 * - comenzi vocale românești (punct, virgulă, paragraf nou, ghilimele etc.);
 * - comandă vocală izolată de anulare („șterge ultima propoziție”, „șterge asta”);
 * - curățare repetări (3+ apariții consecutive);
 * - post-corecție majuscule pentru lista de termeni a utilizatorului.
 */
object RomanianTextProcessor {

    private val VOICE_COMMANDS: List<Pair<String, String>> = listOf(
        "paragraf nou" to "\n\n",
        "rând nou" to "\n",
        "rand nou" to "\n",
        "linie nouă" to "\n",
        "semnul întrebării" to "?",
        "semnul intrebării" to "?",
        "semn de întrebare" to "?",
        "semn de intrebare" to "?",
        "semnul exclamării" to "!",
        "semn de exclamare" to "!",
        "punct și virgulă" to ";",
        "punct si virgula" to ";",
        "două puncte" to ":",
        "doua puncte" to ":",
        "deschide ghilimele" to "„",
        "închide ghilimele" to "”",
        "deschide paranteză" to "(",
        "închide paranteză" to ")",
        "linie de dialog" to "—",
        "linie de pauză" to "–",
        "virgulă" to ",",
        "virgula" to ",",
        "punct" to ".",
        "procent" to "%",
        "slash" to "/",
    )

    private val UNDO_COMMANDS: Set<String> = setOf(
        "șterge ultima propoziție",
        "sterge ultima propozitie",
        "șterge ultima frază",
        "sterge ultima fraza",
        "anulează ultima propoziție",
        "anuleaza ultima propozitie",
        "anulează ultima frază",
        "anuleaza ultima fraza",
        "șterge asta",
        "sterge asta",
    )

    private val REPEAT_REGEX = Regex(
        """\b([\p{L}\d]+(?:[.-][\p{L}\d]+)*)(?:[ ,;]+\1\b){2,}""",
        RegexOption.IGNORE_CASE,
    )

    // Detectează bucle de halucinație multi-cuvânt (2..5 tokeni repetați de 3+ ori consecutiv, cu suport Unicode RO ă/â/î/ș/ț)
    private val PHRASE_REPEAT_REGEX = Regex(
        """(?<![\p{L}\d])([\p{L}\d]+(?:[.-][\p{L}\d]+)*(?:\s+[\p{L}\d]+(?:[.-][\p{L}\d]+)*){0,4})(?:\s+\1){2,}(?![\p{L}\d])""",
        RegexOption.IGNORE_CASE,
    )

    fun normalizeDiacritics(input: String): String {
        if (input.isEmpty()) return input
        val nfc = Normalizer.normalize(input, Normalizer.Form.NFC)
        return nfc
            .replace('\u015F', '\u0219') // ş -> ș
            .replace('\u0163', '\u021B') // ţ -> ț
            .replace('\u015E', '\u0218') // Ş -> Ș
            .replace('\u0162', '\u021A') // Ţ -> Ț
    }

    fun isUndoCommand(input: String): Boolean {
        val cleaned = normalizeDiacritics(input)
            .replace(Regex("""[\s.,;:!?…„”"'()]+"""), " ")
            .trim()
            .lowercase()
        return cleaned in UNDO_COMMANDS
    }

    fun applyVoiceCommands(input: String): String {
        var result = normalizeDiacritics(input)
        for ((phrase, replacement) in VOICE_COMMANDS) {
            val lowerPattern = Regex("""(?<![\p{L}\d])${Regex.escape(phrase)}(?![\p{L}\d])""")
            result = lowerPattern.replace(result, replacement)
            val capPhrase = phrase.replaceFirstChar { it.uppercaseChar() }
            val startPattern = Regex("""(^|[.!?…]\s+)${Regex.escape(capPhrase)}(?![\p{L}\d])""")
            result = startPattern.replace(result) { m -> m.groupValues[1] + replacement }
        }
        result = result.replace(Regex("""\s+([.,;:!?%)”])"""), "$1")
        result = result.replace(Regex("""([„(])\s+"""), "$1")
        result = result.replace(Regex("""[ \t]*\n[ \t]*"""), "\n")
        return result.trim()
    }

    fun cleanRepetitions(input: String): String {
        var current = input
        var prev: String
        do {
            prev = current
            current = REPEAT_REGEX.replace(current) { it.groupValues[1] }
            current = PHRASE_REPEAT_REGEX.replace(current) { it.groupValues[1] }
        } while (current != prev)
        return current
    }

    /**
     * Returnează true dacă segmentul brut produs de ASR este o buclă degenerată de halucinație
     * (peste 55% din text a fost format din repetiții identice consecutive) — util ca să NU
     * otrăvim `initial_prompt` sau editorul cu zgomot.
     */
    fun isDegenerateRepetitionLoop(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.length < 24) return false
        val cleaned = cleanRepetitions(trimmed)
        return cleaned.length.toDouble() / trimmed.length.toDouble() < 0.45
    }

    fun applyCustomTerms(input: String, termsCsv: String): String {
        if (input.isBlank() || termsCsv.isBlank()) return input
        val terms = termsCsv.split(',', ';', '\n')
            .map { it.trim().trimStart('!') }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedByDescending { it.length }
        var result = input
        for (term in terms) {
            val regex = Regex(
                """(?<![\p{L}\d])${Regex.escape(term)}(?![\p{L}\d])""",
                RegexOption.IGNORE_CASE,
            )
            result = regex.replace(result, Regex.escapeReplacement(term))
        }
        return result
    }

    private val NON_LATIN_SCRIPT_RE = Regex("[\\u0400-\\u04FF\\u0370-\\u03FF\\u4E00-\\u9FFF\\u0600-\\u06FF]")

    private val WHISPER_YOUTUBE_HALLUCINATIONS: Set<String> = setOf(
        "sa va multumesc pentru vizionare",
        "sa va multumim pentru vizionare",
        "va multumesc pentru vizionare",
        "va multumim pentru vizionare",
        "multumesc pentru vizionare",
        "multumim pentru vizionare",
        "multumesc ca ati urmarit",
        "va multumesc pentru atentie",
        "va multumim pentru atentie",
        "abonati va la canal",
        "nu uitati sa va abonati",
        "nu uitati sa va abonati la canal",
        "nu uitati sa va abonati la canalul meu",
        "va rog sa va abonati",
        "va rog sa va abonati la canal",
        "subtitrare realizata de",
        "subtitrari realizate de",
        "thank you for watching",
        "thanks for watching",
        "please subscribe",
    )

    /** Respinge halucinațiile în alfabet chirilic / rusă / asiatic când utilizatorul dictează în RO/EN. */
    fun containsForeignNonLatinScript(text: String): Boolean = NON_LATIN_SCRIPT_RE.containsMatchIn(text)

    /**
     * Detectează frazele-fantomă clasice de YouTube pe care Whisper le inventează pe liniște/click-uri,
     * DOAR atunci când întregul segment este format din astfel de fraze (nu când utilizatorul vorbește despre ele).
     */
    fun isKnownWhisperHallucination(text: String): Boolean {
        val norm = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (norm.isEmpty()) return true
        if (norm in WHISPER_YOUTUBE_HALLUCINATIONS) return true
        // Caz în care Whisper repetă de 2-4 ori aceeași frază de vizionare într-un singur segment
        var remainder = norm
        for (h in WHISPER_YOUTUBE_HALLUCINATIONS) {
            remainder = remainder.replace(h, " ")
        }
        return remainder.trim().isEmpty()
    }

    // Corecții fonetice conservatoare pentru termeni tehnici englezești dictați frecvent în română (Romglish)
    private val TECH_PHONETIC_FIXES: List<Pair<Regex, String>> = listOf(
        Regex("""(?<![\p{L}\d])(?:rude\s+cozurile|rutcozurile|rut\s+cozurile)(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "root cause-urile",
        Regex("""(?<![\p{L}\d])(?:rude\s+coz|rutcoz|rut\s+coz)(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "root cause",
        Regex("""(?<![\p{L}\d])(?:cris\s+ux|cvix)(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "UI/UX",
        Regex("""(?<![\p{L}\d])githab(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "GitHub",
        Regex("""(?<![\p{L}\d])androit(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "Android",
        Regex("""(?<![\p{L}\d])bencimarc(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "benchmark",
        Regex("""(?<![\p{L}\d])bechand(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "backend",
        Regex("""(?<![\p{L}\d])dispareta\s+statura(?![\p{L}\d])""", RegexOption.IGNORE_CASE) to "dispare tastatura",
    )

    fun normalizeCommonTechPhonetics(input: String): String {
        if (input.isBlank()) return input
        var result = input
        for ((pattern, replacement) in TECH_PHONETIC_FIXES) {
            result = pattern.replace(result, replacement)
        }
        return result
    }

    fun processDictatedChunk(input: String, termsCsv: String = ""): String {
        if (containsForeignNonLatinScript(input)) return ""
        if (isKnownWhisperHallucination(input)) return ""
        if (isDegenerateRepetitionLoop(input)) return ""
        val step1 = normalizeDiacritics(input)
        val step2 = normalizeCommonTechPhonetics(step1)
        val step3 = applyCustomTerms(step2, termsCsv)
        val step4 = applyVoiceCommands(step3)
        return cleanRepetitions(step4)
    }

    /** Șterge ultima frază (de la ultimul . ! ? … până la final). */
    fun removeLastSentence(text: String): String {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return ""
        val lastEnd = trimmed.dropLast(1).indexOfLast { it in ".!?…\n" }
        return if (lastEnd < 0) "" else trimmed.substring(0, lastEnd + 1)
    }

    /**
     * Lipește curat un segment nou dictat după textul anterior:
     * 1) Elimină 1–3 cuvinte duplicate de la graniță (rezultate din overlap-ul audio de 0,5 s).
     * 2) Când textul anterior NU se termină cu punctuație de final de propoziție (. ! ? : … \n),
     *    coboară majuscula falsă de la începutul segmentului nou dacă primul cuvânt este un cuvânt
     *    comun românesc (ex. „un candidat care” + „Era finanțat” -> „era finanțat”).
     */
    fun mergeWithPreviousSegment(previousText: String, nextChunk: String): String {
        var next = nextChunk.trim()
        if (next.isEmpty()) return ""
        val prev = previousText.trimEnd()
        if (prev.isEmpty()) return next

        // 1. Deduplicare overlap 1..3 cuvinte la graniță
        val prevWords = prev.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val nextWords = next.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val maxOverlap = minOf(3, prevWords.size, nextWords.size)
        var overlapCount = 0
        fun normWord(w: String): String =
            Normalizer.normalize(w.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
                .replace(Regex("[^a-z0-9]"), "")
        for (k in maxOverlap downTo 1) {
            var allMatch = true
            for (i in 0 until k) {
                val pw = normWord(prevWords[prevWords.size - k + i])
                val nw = normWord(nextWords[i])
                if (pw.isEmpty() || pw != nw) {
                    allMatch = false
                    break
                }
            }
            if (allMatch) {
                overlapCount = k
                break
            }
        }
        if (overlapCount > 0) {
            next = nextWords.drop(overlapCount).joinToString(" ").trim()
            if (next.isEmpty()) return ""
        }

        // 2. Corectare majusculă falsă la mijlocul propoziției (când segmentul anterior nu s-a încheiat cu . ! ? : \n)
        val lastChar = prev.last()
        val isSentenceEnd = lastChar in ".!?…:\n"
        if (!isSentenceEnd && next.first().isUpperCase()) {
            val firstToken = next.takeWhile { it.isLetter() || it == '-' }
            val isAcronym = firstToken.length >= 2 && firstToken.all { it.isUpperCase() }
            if (!isAcronym && firstToken.length >= 2) {
                val lowerFirst = firstToken.lowercase()
                val isCommonMidSentenceWord = lowerFirst in setOf(
                    "era", "erau", "este", "sunt", "fost", "fi", "fie", "fiind",
                    "deci", "dacă", "sau", "dar", "și", "însă", "totuși", "așadar",
                    "pentru", "care", "când", "unde", "cum", "apoi", "atunci", "astfel",
                    "deoarece", "fiindcă", "într-o", "într-un", "pe", "la", "cu", "din", "în", "să", "că", "nu",
                    "mai", "foarte", "bine", "acum", "aici", "acolo", "ceva", "nimic", "toate", "mult",
                    "trebuie", "vreau", "știu", "văd", "spun", "fac", "merg", "vin", "cred", "pare",
                    "despre", "asupra", "dintre", "până", "după", "între", "fără", "prin", "către",
                    "doar", "încă", "deja", "chiar", "numai", "decât", "măcar", "aproape", "departe",
                    "un", "una", "unor", "unei", "cel", "cea", "cei", "cele", "acest", "aceasta", "aceste", "acești",
                )
                if (isCommonMidSentenceWord) {
                    next = next.replaceFirstChar { it.lowercaseChar() }
                }
            }
        }
        return next
    }
}
