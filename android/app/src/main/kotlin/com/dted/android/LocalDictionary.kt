package com.dted.android

import android.content.Context
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.min

/**
 * Dicționar 100% local pentru Română, Franceză și Engleză + vocabular personal învățat local
 * (inclusiv import din manuscrise .txt/.md). Oferă predicții (top 3), autocorectare (dist. <= 2)
 * și detecție automată de limbă fără rețea și fără telemetrie.
 */
object LocalDictionary {

    private const val PREFS = "dted_dictionary"
    private const val KEY_LEARNED = "learned_words"

    private val RO_BASE = listOf(
        "și", "să", "în", "că", "este", "pentru", "care", "dar", "sau", "fost", "sunt", "mai", "poate",
        "foarte", "bine", "acum", "aici", "acolo", "când", "unde", "cum", "ceva", "nimic", "toate", "mult",
        "trebuie", "vreau", "știu", "văd", "spun", "fac", "merg", "vin", "cred", "pare", "lucru", "timp",
        "ziua", "bună", "salut", "mulțumesc", "te", "rog", "frumos", "scrie", "text", "mesaj", "telefon",
        "aplicație", "tastatură", "dictare", "română", "românește", "corect", "rapid", "local", "privat",
        "carte", "capitol", "pagină", "cuvânt", "propoziție", "idee", "exemplu", "problemă", "soluție",
        "întrebare", "răspuns", "mâine", "astăzi", "ieri", "seară", "dimineață", "noapte", "prieten",
        "familie", "casă", "muncă", "proiect", "sistem", "ecran", "setări", "limbă", "engleză", "franceză",
        "încerc", "verific", "funcționează", "perfect", "sigur", "desigur", "imediat", "înapoi", "înainte",
        "împreună", "fiecare", "altceva", "oricum", "pentru", "despre", "asupra", "dintre", "până", "după",
        "între", "fără", "prin", "către", "doar", "încă", "deja", "chiar", "numai", "atunci", "astfel",
        "dacă", "decât", "fiindcă", "deoarece", "totuși", "însă", "așadar", "măcar", "aproape", "departe",
    )

    private val FR_BASE = listOf(
        "bonjour", "merci", "beaucoup", "oui", "non", "pour", "avec", "dans", "mais", "comme", "très",
        "bien", "aussi", "tout", "tous", "être", "avoir", "faire", "dire", "aller", "voir", "savoir",
        "pouvoir", "vouloir", "venir", "falloir", "devoir", "croire", "trouver", "donner", "prendre",
        "parler", "aimer", "passer", "mettre", "demander", "tenir", "sembler", "laisser", "rester",
        "français", "clavier", "message", "téléphone", "application", "texte", "dictée", "rapide",
        "demain", "aujourd'hui", "hier", "matin", "soir", "nuit", "temps", "jour", "année", "monde",
        "maison", "travail", "projet", "livre", "chapitre", "phrase", "question", "réponse", "problème",
        "solution", "exemple", "maintenant", "toujours", "jamais", "encore", "déjà", "alors", "donc",
        "parce", "quand", "comment", "pourquoi", "où", "qui", "quoi", "quel", "cette", "notre", "votre",
    )

    private val EN_BASE = listOf(
        "hello", "thanks", "please", "yes", "the", "and", "for", "that", "with", "this", "from", "have",
        "will", "would", "there", "their", "what", "about", "which", "when", "make", "like", "time",
        "just", "know", "take", "people", "into", "year", "your", "good", "some", "could", "them",
        "other", "than", "then", "look", "only", "come", "over", "think", "also", "back", "after",
        "work", "first", "well", "even", "want", "because", "these", "give", "most", "very", "keyboard",
        "message", "phone", "local", "private", "voice", "dictation", "english", "romanian", "french",
        "today", "tomorrow", "morning", "evening", "project", "book", "chapter", "sentence", "problem",
        "solution", "working", "great", "perfect", "ready", "settings", "language", "screen", "fast",
    )

    fun baseWordsFor(lang: KeyboardState.Language): List<String> = when (lang) {
        KeyboardState.Language.RO -> RO_BASE
        KeyboardState.Language.FR -> FR_BASE
        KeyboardState.Language.EN -> EN_BASE
    }

    fun getLearnedWords(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LEARNED, "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').map { it.trim() }.filter { it.length >= 2 }
    }

    fun learnWord(context: Context, word: String) {
        if (DtedPrefs.isIncognito(context)) return
        val clean = word.trim()
        if (clean.length < 3 || clean.any { it.isDigit() }) return
        val set = getLearnedWords(context).toMutableSet()
        if (set.add(clean)) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LEARNED, set.take(2000).joinToString("\n"))
                .apply()
        }
    }

    /** Importă termeni/cuvinte dintr-un text de manuscris (.txt/.md) în dicționarul personal local. */
    fun importVocabularyFromText(context: Context, text: String): Int {
        val tokens = Regex("[\\p{L}-]{3,}").findAll(text)
            .map { it.value }
            .distinct()
            .take(1500)
            .toList()
        if (tokens.isEmpty()) return 0
        val existing = getLearnedWords(context).toMutableSet()
        val before = existing.size
        existing.addAll(tokens)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LEARNED, existing.take(3000).joinToString("\n"))
            .apply()
        return (existing.size - before).coerceAtLeast(tokens.size)
    }

    fun clearLearnedWords(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    /** Elimină definitiv un cuvânt învățat greșit din memoria locală. */
    fun forgetWord(context: Context, word: String): Boolean {
        val clean = word.trim()
        if (clean.isEmpty()) return false
        val existing = getLearnedWords(context).toMutableList()
        val removed = existing.removeAll { it.equals(clean, ignoreCase = true) }
        if (removed) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LEARNED, existing.joinToString("\n"))
                .apply()
        }
        return removed
    }

    private val NEXT_WORD_RO = mapOf(
        "bună" to listOf("ziua", "seara", "dimineața"),
        "buna" to listOf("ziua", "seara", "dimineața"),
        "mulțumesc" to listOf("frumos", "mult", "pentru"),
        "te" to listOf("rog", "sun", "aștept"),
        "vreau" to listOf("să", "un", "o"),
        "nu" to listOf("știu", "pot", "cred"),
        "ce" to listOf("faci", "mai", "este"),
        "la" to listOf("revedere", "mulți", "timp"),
        "cu" to listOf("plăcere", "drag", "bine"),
        "în" to listOf("regulă", "ordine", "curs"),
        "ne" to listOf("auzim", "vedem", "întâlnim"),
    )

    private val NEXT_WORD_FR = mapOf(
        "bonjour" to listOf("merci", "comment", "tout"),
        "merci" to listOf("beaucoup", "pour", "bien"),
        "je" to listOf("suis", "veux", "peux"),
        "à" to listOf("bientôt", "demain", "tout"),
        "très" to listOf("bien", "bon", "vite"),
    )

    private val NEXT_WORD_EN = mapOf(
        "thank" to listOf("you", "goodness", "all"),
        "good" to listOf("morning", "evening", "luck"),
        "how" to listOf("are", "much", "about"),
        "see" to listOf("you", "soon", "tomorrow"),
        "let" to listOf("me", "us", "it"),
    )

    /** Predicție locală pentru cuvântul următor (după spațiu). */
    fun predictNextWord(previousWord: String, lang: KeyboardState.Language, limit: Int = 3): List<String> {
        val key = previousWord.trim().lowercase()
        if (key.isEmpty()) return emptyList()
        val primary = when (lang) {
            KeyboardState.Language.RO -> NEXT_WORD_RO
            KeyboardState.Language.FR -> NEXT_WORD_FR
            KeyboardState.Language.EN -> NEXT_WORD_EN
        }
        val hits = primary[key] ?: NEXT_WORD_RO[key] ?: NEXT_WORD_EN[key] ?: NEXT_WORD_FR[key]
        return hits?.take(limit) ?: emptyList()
    }

    fun stripDiacritics(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    /**
     * Returnează top 3 sugestii (prefix match + autocorectare distanță <= 2) pentru cuvântul curent.
     */
    fun suggest(
        prefix: String,
        lang: KeyboardState.Language,
        learned: List<String> = emptyList(),
        customTermsCsv: String = "",
        limit: Int = 3,
    ): List<String> {
        val clean = prefix.trim()
        if (clean.isEmpty()) return emptyList()
        val normPrefix = stripDiacritics(clean)
        val custom = customTermsCsv.split(',', ';', '\n').map { it.trim() }.filter { it.length >= 2 }
        val pool = (custom + learned + baseWordsFor(lang) + RO_BASE + EN_BASE + FR_BASE).distinct()

        // 1. Potrivire exactă de prefix (prioritar limba curentă + termeni personali)
        val prefixMatches = pool.filter { stripDiacritics(it).startsWith(normPrefix) }
            .sortedWith(
                compareBy<String> { if (it in custom || it in learned) 0 else if (it in baseWordsFor(lang)) 1 else 2 }
                    .thenBy { it.length },
            )

        if (prefixMatches.size >= limit) {
            return preserveCase(clean, prefixMatches.take(limit))
        }

        // 2. Autocorectare prin distanță Levenshtein <= 2
        val fuzzy = if (normPrefix.length >= 3) {
            pool.asSequence()
                .filter { it !in prefixMatches && abs(it.length - normPrefix.length) <= 2 }
                .map { w -> w to editDistance(normPrefix, stripDiacritics(w)) }
                .filter { (_, d) -> d in 1..2 }
                .sortedBy { it.second }
                .map { it.first }
                .take(limit - prefixMatches.size)
                .toList()
        } else {
            emptyList()
        }

        return preserveCase(clean, (prefixMatches + fuzzy).distinct().take(limit))
    }

    /** Returnează autocorecția (dacă cuvântul tastat are greșeală clară de 1-2 litere) sau null. */
    fun bestAutoCorrection(
        typedWord: String,
        lang: KeyboardState.Language,
        learned: List<String> = emptyList(),
    ): String? {
        val clean = typedWord.trim()
        if (clean.length < 3) return null
        val base = baseWordsFor(lang)
        val pool = learned + base
        val lower = clean.lowercase()
        val norm = stripDiacritics(clean)
        // Dacă există exact cuvântul în dicționarul de bază, nu corectăm
        if (base.any { it.equals(lower, ignoreCase = true) }) return null
        // Diacritice lipsă față de dicționarul de bază (ex. "buna" -> "bună", "multumesc" -> "mulțumesc")
        base.firstOrNull { stripDiacritics(it) == norm && !it.equals(lower, ignoreCase = true) }?.let { match ->
            return preserveCase(clean, listOf(match)).first()
        }
        // Dacă e un cuvânt propriu învățat local (fără variantă cu diacritice în bază), nu îl stricăm
        if (learned.any { it.equals(lower, ignoreCase = true) }) return null
        // Distanță 1 (ex. "bnua" -> "bună")
        val best = pool.asSequence()
            .filter { abs(it.length - norm.length) <= 1 }
            .map { it to editDistance(norm, stripDiacritics(it)) }
            .filter { it.second == 1 }
            .minByOrNull { it.second }
            ?.first
        return best?.let { preserveCase(clean, listOf(it)).first() }
    }

    private fun preserveCase(input: String, words: List<String>): List<String> {
        val capFirst = input.firstOrNull()?.isUpperCase() == true
        val allCaps = input.length > 1 && input.all { !it.isLetter() || it.isUpperCase() }
        return words.map { w ->
            when {
                allCaps -> w.uppercase()
                capFirst -> w.replaceFirstChar { it.uppercase() }
                else -> w
            }
        }
    }

    internal fun editDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }
}
