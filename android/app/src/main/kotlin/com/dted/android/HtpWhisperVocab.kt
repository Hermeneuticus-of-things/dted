package com.dted.android

import android.util.Base64
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Detokenizer UTF-8 exact pentru vocabularul Whisper v3 (51.866 tokeni, inclusiv toate diacriticele românești).
 */
class HtpWhisperVocab(vocabFile: File) {
    private val tokens: Array<ByteArray>

    init {
        val arr = JSONArray(vocabFile.readText())
        tokens = Array(arr.length()) { Base64.decode(arr.getString(it), Base64.DEFAULT) }
    }

    fun decode(ids: IntArray): String {
        val bytes = ByteArrayOutputStream()
        for (id in ids) {
            if (id in tokens.indices) {
                bytes.write(tokens[id])
            }
        }
        return bytes.toString(Charsets.UTF_8.name())
    }
}
