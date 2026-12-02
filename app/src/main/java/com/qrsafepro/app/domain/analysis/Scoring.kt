package com.qrsafepro.app.domain.analysis

import com.qrsafepro.app.domain.model.Finding
import com.qrsafepro.app.domain.model.Verdict

/** Transforme une liste de constats en score (0 à 100) puis en verdict. */
object Scoring {
    const val SUSPICIOUS_THRESHOLD = 30
    const val DANGEROUS_THRESHOLD = 60

    fun score(findings: List<Finding>): Int =
        findings.sumOf { it.type.weight }.coerceIn(0, 100)

    fun verdict(score: Int): Verdict = when {
        score >= DANGEROUS_THRESHOLD -> Verdict.DANGEROUS
        score >= SUSPICIOUS_THRESHOLD -> Verdict.SUSPICIOUS
        else -> Verdict.SAFE
    }
}
