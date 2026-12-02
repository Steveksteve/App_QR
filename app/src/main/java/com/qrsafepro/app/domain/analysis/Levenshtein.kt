package com.qrsafepro.app.domain.analysis

/**
 * Distance de Levenshtein : nombre minimal de lettres à ajouter, supprimer ou remplacer
 * pour passer de [a] à [b]. Ex. "paypa1" -> "paypal" = 1.
 * Version sur deux lignes pour rester en O(n) mémoire.
 */
fun levenshtein(a: String, b: String): Int {
    if (a == b) return 0
    if (a.isEmpty()) return b.length
    if (b.isEmpty()) return a.length

    var previous = IntArray(b.length + 1) { it }
    var current = IntArray(b.length + 1)
    for (i in 1..a.length) {
        current[0] = i
        for (j in 1..b.length) {
            val cost = if (a[i - 1] == b[j - 1]) 0 else 1
            current[j] = minOf(
                previous[j] + 1,        // suppression
                current[j - 1] + 1,     // insertion
                previous[j - 1] + cost  // remplacement
            )
        }
        val tmp = previous
        previous = current
        current = tmp
    }
    return previous[b.length]
}
