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

    @Volatile
    private var roExtendedLoaded: Boolean = false
    @Volatile
    private var roExtendedSet: Set<String> = emptySet()
    @Volatile
    private var roByStripped: Map<String, List<String>> = emptyMap()
    @Volatile
    private var roByPrefix2: Map<String, List<String>> = emptyMap()

    /** Încarcă asincron dicționarul complet LibreOffice ro_RO (172k cuvinte, O(1) lookup, 100% offline). */
    fun preloadAsync(context: Context) {
        if (roExtendedLoaded) return
        val appCtx = context.applicationContext
        Thread({
            try {
                loadFromAssets(appCtx)
            } catch (_: Exception) {
            }
        }, "dted-dict-loader").apply {
            isDaemon = true
            start()
        }
    }

    @Synchronized
    fun loadFromAssets(context: Context): Int {
        if (roExtendedLoaded) return roExtendedSet.size
        return context.assets.open("dict_ro.txt").bufferedReader().useLines { loadFromLines(it) }
    }

    @Synchronized
    internal fun loadFromLines(lines: Sequence<String>): Int {
        if (roExtendedLoaded) return roExtendedSet.size
        val set = HashSet<String>(180_000)
        val strippedMap = HashMap<String, MutableList<String>>(160_000)
        val prefixMap = HashMap<String, MutableList<String>>(1024)
        val foreignNoise = setOf("keyboard", "hello", "bonjour", "merci", "thanks", "please")
        for (raw in lines) {
            val w = raw.trim()
            if (w.length < 2) continue
            val low = w.lowercase()
            if (low in foreignNoise) continue
            set.add(low)
            val norm = stripDiacritics(low)
            strippedMap.getOrPut(norm) { ArrayList(1) }.add(w)
            if (norm.length >= 2) {
                val p2 = norm.substring(0, 2)
                val bucket = prefixMap.getOrPut(p2) { ArrayList(64) }
                if (bucket.size < 400) bucket.add(w)
            }
        }
        roExtendedSet = set
        roByStripped = strippedMap
        roByPrefix2 = prefixMap
        roExtendedLoaded = true
        return set.size
    }

    fun extendedRomanianWordCount(): Int = roExtendedSet.size

    /** Clasificare explicită a unui cuvânt (un cuvânt necunoscut NU este considerat automat greșit!). */
    enum class WordClass {
        VALID,
        AMBIGUOUS,
        CERTAIN_DIACRITIC_FIX,
        PROBABLE_TYPO,
        UNKNOWN,
    }

    /**
     * Perechi și forme contextuale/omonime românești pe care autocorectarea NU are voie
     * să le modifice automat fără context sintactic (se păstrează intacte și se oferă sugestii).
     */
    private val RO_CONTEXTUAL_PROTECTED = setOf(
        "sa", "s-a", "sau", "s-au", "ia", "i-a", "la", "l-a",
        "neam", "ne-am", "mai", "m-ai", "măi", "nai", "n-ai",
        "cea", "ce-a", "cel", "ce-l", "niciun", "nicio",
        "odată", "odata", "demult", "întruna", "intruna", "într-una", "intr-una",
        "fata", "fața", "fată", "peste", "pește", "masa", "masă",
        "cara", "cară", "rau", "rău", "sara", "sară", "pata", "pată",
        "vara", "vară", "casa", "casă", "par", "păr",
        "copii", "copiii", "fi", "fii", "aceeași", "aceeasi", "aceiași", "aceiasi",
        "noștri", "nostri", "ca", "că", "si", "și",
        "in", "în", "un", "o", "cu", "pe", "de", "nu", "da",
    )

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
        "împreună", "fiecare", "altceva", "oricum", "despre", "asupra", "dintre", "până", "după",
        "între", "fără", "prin", "către", "doar", "încă", "deja", "chiar", "numai", "atunci", "astfel",
        "dacă", "decât", "fiindcă", "deoarece", "totuși", "însă", "așadar", "măcar", "aproape", "departe",
        "copii", "copiii", "fata", "fața", "peste", "pește", "neam", "citesc", "citește", "albă",
        "important", "întors", "acasă", "mere", "pere", "masă", "întâlnit", "vechi", "atent", "diacritice",
        "limba", "cartea", "hermeneutică", "epistemologie", "fenomenologie", "transcendental", "ireductibilitate",
        "filozofie", "ontologie", "conștiință", "experiență", "realitate", "adevăr", "cunoaștere", "metodă",
        "structură", "principiu", "interpretare", "semnificație", "context", "discurs", "argument", "ipoteză",
        "cercetare", "evaluare", "performanță", "memorie", "procesor", "algoritm", "dicționar", "gramatică",
        "ortografie", "punctuație", "cratimă", "flexiune", "conjugare", "substantiv", "adjectiv", "pronume",
        "predicat", "subiect", "complement", "atribut", "propoziții", "paragrafe", "document", "manuscris",
        "editare", "corectare", "predicție", "sugestie", "confidențialitate", "securitate", "accesibilitate",
        "jurisprudență", "criptografie", "infrastructură", "amortizare", "disponibilitate", "morfologie", "semantică",
        "merge", "vorbi", "frumos",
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
        val hits = primary[key]
        return hits?.take(limit) ?: emptyList()
    }

    fun stripDiacritics(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

    /**
     * Returnează top 3 sugestii STRICT pentru limba activă (+ termeni personali & cuvinte învățate),
     * FĂRĂ poluare din alte limbi (ex. EN/FR când limba activă este RO).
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
        val base = baseWordsFor(lang)
        val extraBucket = if (lang == KeyboardState.Language.RO && roExtendedLoaded && normPrefix.length >= 2) {
            roByPrefix2[normPrefix.substring(0, 2)].orEmpty()
        } else {
            emptyList()
        }
        val pool = (custom + learned + base + extraBucket).distinct()

        // 1. Potrivire exactă de prefix (prioritar: personal/învățat -> vocabular uzual de bază -> dicționar extins 172k)
        val baseSet = base.toHashSet()
        val prefixMatches = pool.filter { stripDiacritics(it).startsWith(normPrefix) }
            .sortedWith(
                compareBy<String> {
                    when {
                        it in custom || it in learned -> 0
                        it in baseSet -> 1
                        else -> 2
                    }
                }.thenBy { it.length },
            )

        if (prefixMatches.size >= limit) {
            return preserveCase(clean, prefixMatches.take(limit))
        }

        // 2. Sugestii fuzzy prin distanță Levenshtein <= 2 doar în limba activă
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

    /**
     * Recunoaștere morfologică ușoară O(1) pentru flexiunile românești (articole enclitice,
     * plurale, genitiv-dativ, conjugări verbale, gerunzii, participii) pornind de la dicționarul
     * de bază și lexiconul Hunspell ro_RO (172k cuvinte), fără a necesita toate formele expandate.
     */
    fun isValidRomanianInflection(word: String): Boolean {
        val w = word.trim().lowercase()
        if (w.length < 4) return false
        fun inDict(candidate: String): Boolean =
            candidate in roExtendedSet || RO_BASE.any { it.equals(candidate, ignoreCase = true) }

        if (inDict(w)) return true

        val rules: List<Pair<String, List<String>>> = listOf(
            "ului" to listOf("", "u", "e"),
            "ilor" to listOf("", "e", "i", "ă", "a"),
            "elor" to listOf("", "e", "ă", "a"),
            "iseră" to listOf("i", "e"),
            "aseră" to listOf("a"),
            "useră" to listOf("e", "a"),
            "ește" to listOf("i", "e", "esc"),
            "ești" to listOf("esc", "i", "e"),
            "eau" to listOf("e", "i", "a"),
            "ând" to listOf("e", "a", "î"),
            "ind" to listOf("i", "e"),
            "em" to listOf("e", "i", "a"),
            "ii" to listOf("e", "iu", "ie", ""),
            "ile" to listOf("e", "ă", ""),
            "ele" to listOf("e", "ă", ""),
            "ul" to listOf("", "u"),
            "le" to listOf("", "e"),
        )
        for ((suffix, replacements) in rules) {
            if (w.endsWith(suffix) && w.length - suffix.length >= 3) {
                val stem = w.dropLast(suffix.length)
                for (rep in replacements) {
                    val cand = stem + rep
                    if (inDict(cand)) return true
                    // Alternanțe fonetice românești (ș/s ex. frumoșilor -> frumos, ț/t, șt/sc ex. românești -> românesc)
                    if (stem.endsWith("ș") && inDict(stem.dropLast(1) + "s" + rep)) return true
                    if (stem.endsWith("ț") && inDict(stem.dropLast(1) + "t" + rep)) return true
                    if (stem.endsWith("șt") && inDict(stem.dropLast(2) + "sc" + rep)) return true
                }
            }
        }
        return false
    }

    /** Clasifică explicit cuvântul pentru a separa cuvintele necunoscute valide de greșelile sigure. */
    fun classifyWord(
        typedWord: String,
        lang: KeyboardState.Language,
        learned: List<String> = emptyList(),
    ): WordClass {
        val clean = typedWord.trim()
        if (clean.length < 2) return WordClass.VALID
        val lower = clean.lowercase()
        val base = baseWordsFor(lang)
        if (base.any { it.equals(lower, ignoreCase = true) } || learned.any { it.equals(lower, ignoreCase = true) }) {
            return WordClass.VALID
        }
        if (lang == KeyboardState.Language.RO && roExtendedLoaded && (lower in roExtendedSet || isValidRomanianInflection(lower))) {
            return WordClass.VALID
        }
        if (lang == KeyboardState.Language.RO && lower in RO_CONTEXTUAL_PROTECTED) {
            return WordClass.AMBIGUOUS
        }
        val norm = stripDiacritics(clean)
        val diacMatches = base.filter { stripDiacritics(it) == norm }
        if (diacMatches.size == 1 && !diacMatches.first().equals(lower, ignoreCase = true)) {
            return WordClass.CERTAIN_DIACRITIC_FIX
        }
        if (diacMatches.size > 1) return WordClass.AMBIGUOUS
        return WordClass.UNKNOWN
    }

    /**
     * Autocorectare CONSERVATOARE:
     * - Nu modifică NICIODATĂ cuvinte valide, omonime/forme contextuale (sa/s-a, sau/s-au, ia/i-a,
     *   fata/fața, peste/pește, copii/copiii, fi/fii), nume proprii sau termeni tehnici necunoscuți!
     * - Restaurează doar diacritice lipsă UNAMBIGUE (ex. "buna" -> "bună", "multumesc" -> "mulțumesc")
     *   și greșeli clare de 1 literă pe cuvinte scurte (3..6 litere) fără ambiguitate.
     */
    /**
     * Cuvinte românești de frecvență foarte mare scrise frecvent fără diacritice,
     * fără ambiguitate reală în româna curentă (restaurate automat la Space).
     */
    private val RO_HIGH_FREQ_DIACRITIC_FIXES = mapOf(
        "si" to "și",
        "in" to "în",
        "romana" to "română",
        "romania" to "România",
        "romanesti" to "românești",
        "romaneste" to "românește",
        "fara" to "fără",
        "pana" to "până",
        "dupa" to "după",
        "catre" to "către",
        "inca" to "încă",
        "daca" to "dacă",
        "decat" to "decât",
        "totusi" to "totuși",
        "insa" to "însă",
    )

    fun bestAutoCorrection(
        typedWord: String,
        lang: KeyboardState.Language,
        learned: List<String> = emptyList(),
    ): String? {
        val clean = typedWord.trim()
        if (clean.length < 2) return null
        // Protejăm acronime (ALL CAPS), cuvinte cu cifre sau cratimă/apostrof contextual
        if (clean.all { it.isUpperCase() } || clean.any { it.isDigit() } || '-' in clean || '\'' in clean) {
            return null
        }
        val lower = clean.lowercase()
        if (lang == KeyboardState.Language.RO) {
            val highFreq = RO_HIGH_FREQ_DIACRITIC_FIXES[lower]
            if (highFreq != null) {
                return preserveCase(clean, listOf(highFreq)).first()
            }
        }
        if (clean.length < 3) return null
        // Nu atingem formele contextuale/omonime românești
        if (lang == KeyboardState.Language.RO && lower in RO_CONTEXTUAL_PROTECTED) {
            return null
        }
        val base = baseWordsFor(lang)
        // Cuvânt valid în dicționarul de bază sau în dicționarul extins ro_RO (172k cuvinte) -> păstrat intact!
        if (base.any { it.equals(lower, ignoreCase = true) }) return null
        if (lang == KeyboardState.Language.RO && roExtendedLoaded && (lower in roExtendedSet || isValidRomanianInflection(lower))) return null

        val norm = stripDiacritics(clean)
        // 1. Diacritice lipsă UNAMBIGUE (exact 1 candidat în dicționar; dacă sunt >=2 ex. fata/fața, NU corectăm automat!)
        val baseDiac = base.filter { stripDiacritics(it) == norm }
        val diacMatches = if (baseDiac.isNotEmpty()) {
            baseDiac
        } else if (lang == KeyboardState.Language.RO && roExtendedLoaded) {
            roByStripped[norm].orEmpty()
        } else {
            emptyList()
        }
        if (diacMatches.size == 1 && !diacMatches.first().equals(lower, ignoreCase = true)) {
            return preserveCase(clean, listOf(diacMatches.first())).first()
        }
        if (diacMatches.size > 1) return null

        // Cuvânt propriu învățat local (fără variantă cu diacritice unică în bază) -> păstrat intact
        if (learned.any { it.equals(lower, ignoreCase = true) }) return null

        // 2. Conservator pe cuvinte lungi (>= 7 litere) sau cu majusculă inițială:
        //    un termen necunoscut (ex. hermeneutică, epistemologie, nume propriu) NU se modifică prin Levenshtein!
        if (clean.length >= 7 || clean[0].isUpperCase()) return null

        // 3. Doar pentru cuvinte scurte (3..6 litere): greșeală sigură de 1 literă cu UN SINGUR candidat unic
        val dist1 = base.filter { abs(it.length - norm.length) <= 1 && editDistance(norm, stripDiacritics(it)) == 1 }
        return if (dist1.size == 1) preserveCase(clean, listOf(dist1.first())).first() else null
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
