package com.qrsafepro.app.data.repository

import com.qrsafepro.app.domain.model.Finding
import com.qrsafepro.app.domain.model.FindingType

/**
 * Sérialise les constats en texte pour Room : une ligne par constat, "TYPE<tab>détail".
 * Un type inconnu (version future de l'app) est ignoré au lieu de faire planter la lecture.
 */
object FindingsCodec {
    private const val SEPARATOR = '\t'

    fun encode(findings: List<Finding>): String =
        findings.joinToString("\n") { finding ->
            val detail = finding.detail.orEmpty().replace('\n', ' ').replace(SEPARATOR, ' ')
            "${finding.type.name}$SEPARATOR$detail"
        }

    fun decode(text: String): List<Finding> =
        text.lineSequence()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val typeName = line.substringBefore(SEPARATOR)
                val detail = line.substringAfter(SEPARATOR, "").ifEmpty { null }
                runCatching { FindingType.valueOf(typeName) }.getOrNull()?.let { Finding(it, detail) }
            }
            .toList()

    fun encodeChain(chain: List<String>): String = chain.joinToString("\n")

    fun decodeChain(text: String): List<String> = text.lines().filter { it.isNotBlank() }
}
