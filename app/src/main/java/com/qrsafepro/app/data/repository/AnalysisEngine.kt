package com.qrsafepro.app.data.repository

import com.qrsafepro.app.data.remote.LinkInspector
import com.qrsafepro.app.data.remote.NetworkMonitor
import com.qrsafepro.app.data.remote.RdapClient
import com.qrsafepro.app.data.remote.SafeBrowsingClient
import com.qrsafepro.app.domain.analysis.ScannedContent
import com.qrsafepro.app.domain.analysis.Scoring
import com.qrsafepro.app.domain.analysis.UrlAnalyzer
import com.qrsafepro.app.domain.model.AnalysisReport
import com.qrsafepro.app.domain.model.ContentKind
import com.qrsafepro.app.domain.model.Finding
import com.qrsafepro.app.domain.model.FindingType
import com.qrsafepro.app.domain.model.Verdict
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.util.concurrent.TimeUnit

/**
 * Enchaîne l'analyse complète d'un contenu scanné :
 * 1. règles locales (toujours, même hors ligne) ;
 * 2. si internet est dispo : redirections, puis Safe Browsing et RDAP en parallèle.
 * Une vérification en ligne qui échoue n'empêche jamais d'avoir un verdict.
 */
class AnalysisEngine(
    private val inspector: LinkInspector,
    private val safeBrowsing: SafeBrowsingClient,
    private val rdap: RdapClient,
    private val network: NetworkMonitor,
    private val now: () -> Long = System::currentTimeMillis,
) {

    suspend fun analyze(raw: String): AnalysisReport =
        when (val content = UrlAnalyzer.classify(raw)) {
            is ScannedContent.NotALink -> AnalysisReport(
                kind = content.kind,
                finalUrl = null,
                redirectChain = emptyList(),
                findings = emptyList(),
                score = 0,
                verdict = Verdict.NOT_A_LINK,
                checkedOnline = false,
            )
            is ScannedContent.Link -> analyzeLink(content.url)
        }

    private suspend fun analyzeLink(url: String): AnalysisReport {
        val localFindings = UrlAnalyzer.analyzeUrl(url)
        if (!network.isOnline()) {
            return report(url, listOf(url), localFindings + Finding(FindingType.OFFLINE), online = false)
        }

        val findings = mutableListOf<Finding>()
        val trace = inspector.trace(url)
        val chain = trace.chain
        val finalUrl = chain.last()

        if (!trace.reachable) findings += Finding(FindingType.UNREACHABLE)
        val redirectCount = chain.size - 1
        if (redirectCount > 3) {
            findings += Finding(FindingType.MANY_REDIRECTS, redirectCount.toString())
        } else if (redirectCount > 0) {
            findings += Finding(FindingType.REDIRECTS, redirectCount.toString())
        }

        // Le chiffrement compte sur la page d'arrivée : http://site.fr qui redirige
        // vers https://site.fr est normal.
        val originalNoScheme = localFindings.filterNot { it.type.isSchemeFinding() }
        findings += originalNoScheme
        val finalParts = UrlAnalyzer.parse(finalUrl)
        if (finalParts != null) findings += UrlAnalyzer.schemeFinding(finalParts.scheme)

        val originalDomain = UrlAnalyzer.parse(url)?.let { UrlAnalyzer.registrableDomain(it.asciiHost) }
        val finalDomain = finalParts?.let { UrlAnalyzer.registrableDomain(it.asciiHost) }
        if (finalDomain != null && finalDomain != originalDomain) {
            findings += Finding(FindingType.DOMAIN_CHANGED, finalDomain)
            findings += UrlAnalyzer.analyzeUrl(finalUrl).filterNot { it.type.isSchemeFinding() }
        }

        coroutineScope {
            val safeBrowsingResult = async { safeBrowsing.check(chain) }
            val rdapResult = async {
                finalDomain?.takeUnless { UrlAnalyzer.isIpAddress(it) }?.let { rdap.registrationDate(it) }
            }
            findings += safeBrowsingFinding(safeBrowsingResult.await())
            rdapResult.await()?.let { domainAgeFinding(it) }?.let { findings += it }
        }

        return report(finalUrl, chain, findings.distinct(), online = true)
    }

    private fun safeBrowsingFinding(result: SafeBrowsingClient.Result): Finding = when (result) {
        SafeBrowsingClient.Result.Clean -> Finding(FindingType.SAFE_BROWSING_CLEAN)
        SafeBrowsingClient.Result.Disabled -> Finding(FindingType.SAFE_BROWSING_DISABLED)
        SafeBrowsingClient.Result.Failed -> Finding(FindingType.ONLINE_CHECK_FAILED, "Google Safe Browsing")
        is SafeBrowsingClient.Result.Match -> Finding(FindingType.SAFE_BROWSING_MATCH, result.threatType)
    }

    private fun domainAgeFinding(result: RdapClient.Result): Finding? = when (result) {
        is RdapClient.Result.Registered -> {
            val days = TimeUnit.MILLISECONDS.toDays(now() - result.at.toEpochMilli()).coerceAtLeast(0)
            if (days < NEW_DOMAIN_DAYS) {
                Finding(FindingType.NEW_DOMAIN, days.toString())
            } else {
                Finding(FindingType.ESTABLISHED_DOMAIN, days.toString())
            }
        }
        RdapClient.Result.Unknown -> null
        RdapClient.Result.Failed -> Finding(FindingType.ONLINE_CHECK_FAILED, "RDAP")
    }

    private fun report(finalUrl: String, chain: List<String>, findings: List<Finding>, online: Boolean): AnalysisReport {
        val score = Scoring.score(findings)
        return AnalysisReport(
            kind = ContentKind.LINK,
            finalUrl = finalUrl,
            redirectChain = chain,
            findings = findings.sortedByDescending { it.type.severity.ordinal },
            score = score,
            verdict = Scoring.verdict(score),
            checkedOnline = online,
        )
    }

    private fun FindingType.isSchemeFinding() = this == FindingType.NOT_HTTPS || this == FindingType.HTTPS_OK

    private companion object {
        const val NEW_DOMAIN_DAYS = 30
    }
}
