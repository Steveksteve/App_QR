package com.qrsafepro.app.data.repository

import com.qrsafepro.app.data.local.ScanDao
import com.qrsafepro.app.data.local.ScanEntity
import com.qrsafepro.app.domain.model.AnalysisReport
import com.qrsafepro.app.domain.model.ContentKind
import com.qrsafepro.app.domain.model.ScanRecord
import com.qrsafepro.app.domain.model.ScanSource
import com.qrsafepro.app.domain.model.Verdict
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

/**
 * Point d'entrée unique de l'UI et du worker pour les scans : analyse, enregistre,
 * relit l'historique. Les ViewModels ne parlent jamais directement à Room ou au réseau.
 */
class ScanRepository(
    private val dao: ScanDao,
    private val engine: AnalysisEngine,
    private val now: () -> Long = System::currentTimeMillis,
) {

    fun observeHistory(): Flow<List<ScanRecord>> =
        dao.observeAll().map { list -> list.map { it.toRecord() } }

    fun observeScan(id: Long): Flow<ScanRecord?> =
        dao.observeById(id).map { it?.toRecord() }

    /** Analyse un contenu scanné et l'ajoute à l'historique. Renvoie l'id du scan. */
    suspend fun analyzeAndSave(content: String, source: ScanSource): Long {
        val report = engine.analyze(content)
        val time = now()
        val entity = ScanEntity(
            content = content.trim(),
            kind = report.kind.name,
            source = source.name,
            finalUrl = report.finalUrl,
            redirectChain = FindingsCodec.encodeChain(report.redirectChain),
            findings = FindingsCodec.encode(report.findings),
            score = report.score,
            verdict = report.verdict.name,
            checkedOnline = report.checkedOnline,
            scannedAt = time,
            lastCheckedAt = time,
        )
        return dao.insert(entity)
    }

    /**
     * Refait l'analyse d'un scan existant. Renvoie true si le lien vient de devenir
     * dangereux (il ne l'était pas avant), ce qui déclenche une alerte.
     */
    suspend fun recheck(id: Long): Boolean {
        val old = dao.getById(id) ?: return false
        val report = engine.analyze(old.content)
        val escalated = old.verdict != Verdict.DANGEROUS.name && report.verdict == Verdict.DANGEROUS
        dao.update(old.applyReport(report, escalated))
        return escalated
    }

    /** Revérifie les liens récents (worker hebdomadaire). Renvoie le nombre devenus dangereux. */
    suspend fun recheckRecentLinks(): Int {
        val since = now() - TimeUnit.DAYS.toMillis(RECHECK_WINDOW_DAYS)
        return dao.getRecheckCandidates(since).count { recheck(it.id) }
    }

    suspend fun delete(id: Long) = dao.deleteById(id)

    suspend fun deleteAll() = dao.deleteAll()

    suspend fun dismissAlerts() = dao.clearAlerts()

    private fun ScanEntity.applyReport(report: AnalysisReport, escalated: Boolean) = copy(
        finalUrl = report.finalUrl,
        redirectChain = FindingsCodec.encodeChain(report.redirectChain),
        findings = FindingsCodec.encode(report.findings),
        score = report.score,
        verdict = report.verdict.name,
        checkedOnline = report.checkedOnline,
        lastCheckedAt = now(),
        becameDangerousAt = if (escalated) now() else becameDangerousAt,
    )

    private fun ScanEntity.toRecord() = ScanRecord(
        id = id,
        content = content,
        kind = enumOrDefault(kind, ContentKind.TEXT),
        source = enumOrDefault(source, ScanSource.QR),
        finalUrl = finalUrl,
        redirectChain = FindingsCodec.decodeChain(redirectChain),
        findings = FindingsCodec.decode(findings),
        score = score,
        verdict = enumOrDefault(verdict, Verdict.SUSPICIOUS),
        checkedOnline = checkedOnline,
        scannedAt = scannedAt,
        lastCheckedAt = lastCheckedAt,
        becameDangerousAt = becameDangerousAt,
    )

    private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
        runCatching { enumValueOf<T>(name) }.getOrDefault(default)

    private companion object {
        const val RECHECK_WINDOW_DAYS = 90L
    }
}
