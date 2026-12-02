package com.dted.android

import kotlin.math.hypot

/**
 * Motor propriu 100% LOCAL de Glide Typing (Gesture Typing) fără dependențe externe.
 * Eșantionează traseul degetului în N puncte uniforme și compară geometria cu traseul ideal
 * al cuvintelor din [LocalDictionary] pe layout-ul curent (QWERTY / AZERTY / QWERTZ / Colemak / Dvorak).
 */
object GlideTypingEngine {

    data class Point(val x: Float, val y: Float)

    private const val SAMPLE_POINTS = 24

    fun recognize(
        rawPath: List<Point>,
        keyCenters: Map<Char, Point>,
        lang: KeyboardState.Language,
        learned: List<String> = emptyList(),
        limit: Int = 3,
    ): List<String> {
        if (rawPath.size < 4 || keyCenters.isEmpty()) return emptyList()
        val firstChar = nearestKey(rawPath.first(), keyCenters) ?: return emptyList()
        val lastChar = nearestKey(rawPath.last(), keyCenters) ?: return emptyList()
        val resampledUser = resample(rawPath, SAMPLE_POINTS)

        val candidates = (learned + LocalDictionary.baseWordsFor(lang)).distinct()
            .filter { word ->
                val norm = LocalDictionary.stripDiacritics(word)
                if (norm.length < 2) return@filter false
                val startPt = keyCenters[norm.first()] ?: return@filter false
                val endPt = keyCenters[norm.last()] ?: return@filter false
                val dStart = hypot((startPt.x - rawPath.first().x).toDouble(), (startPt.y - rawPath.first().y).toDouble())
                val dEnd = hypot((endPt.x - rawPath.last().x).toDouble(), (endPt.y - rawPath.last().y).toDouble())
                val keySpan = estimateKeyWidth(keyCenters)
                (norm.first() == firstChar || dStart <= keySpan * 1.45) &&
                    (norm.last() == lastChar || dEnd <= keySpan * 1.45)
            }

        if (candidates.isEmpty()) return emptyList()

        return candidates.mapNotNull { word ->
            val norm = LocalDictionary.stripDiacritics(word)
            val idealPts = norm.mapNotNull { keyCenters[it] }
            if (idealPts.size < 2) return@mapNotNull null
            val resampledIdeal = resample(idealPts, SAMPLE_POINTS)
            val dist = pathDistance(resampledUser, resampledIdeal)
            word to dist
        }
            .sortedBy { it.second }
            .take(limit)
            .map { it.first }
    }

    private fun nearestKey(p: Point, centers: Map<Char, Point>): Char? =
        centers.minByOrNull { (_, c) -> hypot((c.x - p.x).toDouble(), (c.y - p.y).toDouble()) }?.key

    private fun estimateKeyWidth(centers: Map<Char, Point>): Float {
        val pts = centers.values.toList()
        if (pts.size < 2) return 100f
        var minDist = Float.MAX_VALUE
        for (i in pts.indices) {
            for (j in i + 1 until pts.size) {
                val d = hypot((pts[i].x - pts[j].x).toDouble(), (pts[i].y - pts[j].y).toDouble()).toFloat()
                if (d > 10f && d < minDist) minDist = d
            }
        }
        return if (minDist < Float.MAX_VALUE) minDist else 100f
    }

    internal fun resample(points: List<Point>, n: Int): List<Point> {
        if (points.size <= 1) return List(n) { points.firstOrNull() ?: Point(0f, 0f) }
        var totalLen = 0.0
        for (i in 1 until points.size) {
            totalLen += hypot((points[i].x - points[i - 1].x).toDouble(), (points[i].y - points[i - 1].y).toDouble())
        }
        if (totalLen < 1e-4) return List(n) { points.first() }
        val step = totalLen / (n - 1)
        val out = mutableListOf(points.first())
        var acc = 0.0
        var prev = points.first()
        var idx = 1
        while (idx < points.size && out.size < n) {
            val curr = points[idx]
            val seg = hypot((curr.x - prev.x).toDouble(), (curr.y - prev.y).toDouble())
            if (acc + seg >= step && seg > 1e-4) {
                val t = ((step - acc) / seg).toFloat()
                val nx = prev.x + t * (curr.x - prev.x)
                val ny = prev.y + t * (curr.y - prev.y)
                val np = Point(nx, ny)
                out.add(np)
                prev = np
                acc = 0.0
            } else {
                acc += seg
                prev = curr
                idx++
            }
        }
        while (out.size < n) out.add(points.last())
        return out
    }

    private fun pathDistance(a: List<Point>, b: List<Point>): Double {
        var sum = 0.0
        val count = minOf(a.size, b.size)
        for (i in 0 until count) {
            sum += hypot((a[i].x - b[i].x).toDouble(), (a[i].y - b[i].y).toDouble())
        }
        return sum / count.coerceAtLeast(1)
    }
}
