package com.qrsafepro.app.domain.model

/** Gravité d'un constat : sert à la couleur et à l'icône affichées à côté. */
enum class Severity { OK, INFO, WARNING, DANGER }

/**
 * Chaque règle de détection produit un [FindingType]. Le poids s'ajoute au score de risque
 * (plafonné à 100). Les noms sont stockés en base : ne pas les renommer sans migration.
 */
enum class FindingType(val weight: Int, val severity: Severity) {
    // Règles locales (fonctionnent hors ligne)
    NOT_HTTPS(15, Severity.WARNING),
    HTTPS_OK(0, Severity.OK),
    IP_ADDRESS_HOST(30, Severity.DANGER),
    USERINFO_TRICK(35, Severity.DANGER),
    SHORTENER(15, Severity.WARNING),
    LOOKALIKE_DOMAIN(45, Severity.DANGER),
    BRAND_IN_DOMAIN(30, Severity.DANGER),
    MIXED_SCRIPTS(40, Severity.DANGER),
    PUNYCODE(15, Severity.WARNING),
    RISKY_TLD(15, Severity.WARNING),
    FREE_HOSTING(10, Severity.WARNING),
    MANY_SUBDOMAINS(10, Severity.WARNING),

    // Vérifications en ligne
    REDIRECTS(5, Severity.INFO),
    MANY_REDIRECTS(15, Severity.WARNING),
    DOMAIN_CHANGED(0, Severity.INFO),
    UNREACHABLE(10, Severity.WARNING),
    NEW_DOMAIN(35, Severity.DANGER),
    ESTABLISHED_DOMAIN(0, Severity.OK),
    SAFE_BROWSING_MATCH(100, Severity.DANGER),
    SAFE_BROWSING_CLEAN(0, Severity.OK),

    // Informations sur l'analyse elle-même
    OFFLINE(0, Severity.INFO),
    SAFE_BROWSING_DISABLED(0, Severity.INFO),
    ONLINE_CHECK_FAILED(0, Severity.INFO),
}

/** Un constat de l'analyse. [detail] porte la donnée variable (marque, nombre de jours…). */
data class Finding(val type: FindingType, val detail: String? = null)

enum class Verdict { SAFE, SUSPICIOUS, DANGEROUS, NOT_A_LINK }

enum class ScanSource { QR, NFC, MANUAL }

/** Ce que contient un code quand ce n'est pas un lien web. */
enum class ContentKind { LINK, WIFI, PHONE, EMAIL, SMS, GEO, TEXT }

/** Résultat d'une analyse complète, avant enregistrement. */
data class AnalysisReport(
    val kind: ContentKind,
    val finalUrl: String?,
    val redirectChain: List<String>,
    val findings: List<Finding>,
    val score: Int,
    val verdict: Verdict,
    val checkedOnline: Boolean,
)

/** Un scan enregistré, tel que l'UI l'affiche. */
data class ScanRecord(
    val id: Long,
    val content: String,
    val kind: ContentKind,
    val source: ScanSource,
    val finalUrl: String?,
    val redirectChain: List<String>,
    val findings: List<Finding>,
    val score: Int,
    val verdict: Verdict,
    val checkedOnline: Boolean,
    val scannedAt: Long,
    val lastCheckedAt: Long,
    val becameDangerousAt: Long?,
) {
    val isLink: Boolean get() = kind == ContentKind.LINK

    /** Adresse à ouvrir : la destination finale si on l'a trouvée, sinon le lien scanné. */
    val urlToOpen: String get() = finalUrl ?: content
}
