package com.qrsafepro.app.domain.analysis

import com.qrsafepro.app.domain.model.ContentKind
import com.qrsafepro.app.domain.model.Finding
import com.qrsafepro.app.domain.model.FindingType
import java.net.IDN
import java.util.Locale

/** Contenu d'un QR code ou d'une puce, une fois reconnu. */
sealed interface ScannedContent {
    data class Link(val url: String) : ScannedContent
    data class NotALink(val kind: ContentKind, val text: String) : ScannedContent
}

/** Morceaux utiles d'une URL, découpée à la main pour supporter les caractères Unicode. */
data class UrlParts(
    val scheme: String,
    val hasUserInfo: Boolean,
    /** Nom d'hôte en ASCII (punycode si besoin), en minuscules. */
    val asciiHost: String,
    /** Nom d'hôte tel qu'un humain le lit (Unicode). */
    val unicodeHost: String,
)

/**
 * Analyse locale d'un lien, sans réseau. Tout est en Kotlin pur (aucune API Android),
 * ce qui permet de tester chaque règle avec des tests unitaires JVM.
 */
object UrlAnalyzer {

    const val MAX_INPUT_LENGTH = 2048

    private val ipv4Regex = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    private val bareDomainRegex = Regex("""^[\p{L}\p{N}.-]+\.\p{L}{2,}([/?#].*)?$""")

    // Caractères qui ressemblent à des lettres latines (cyrillique, grec) et chiffres
    // souvent utilisés à la place de lettres ("paypa1", "g00gle").
    private val lookalikeChars: Map<Char, Char> = mapOf(
        'а' to 'a', 'е' to 'e', 'о' to 'o', 'р' to 'p', 'с' to 'c', 'у' to 'y', 'х' to 'x',
        'і' to 'i', 'ј' to 'j', 'ѕ' to 's', 'ԁ' to 'd', 'ӏ' to 'l', 'һ' to 'h', 'ԛ' to 'q',
        'ο' to 'o', 'α' to 'a', 'ε' to 'e', 'ι' to 'i', 'κ' to 'k', 'ν' to 'v', 'ρ' to 'p',
        '0' to 'o', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't', '@' to 'a', '!' to 'i',
    )

    /**
     * Reconnaît le contenu brut d'un code. Un domaine nu ("exemple.fr/promo") est
     * complété en https. Les autres formats (Wi-Fi, téléphone…) ne sont pas des liens.
     */
    fun classify(raw: String): ScannedContent {
        val text = raw.trim()
        val lower = text.lowercase(Locale.ROOT)
        return when {
            lower.startsWith("http://") || lower.startsWith("https://") ->
                ScannedContent.Link(text)
            lower.startsWith("wifi:") -> ScannedContent.NotALink(ContentKind.WIFI, text)
            lower.startsWith("tel:") -> ScannedContent.NotALink(ContentKind.PHONE, text)
            lower.startsWith("mailto:") || lower.startsWith("matmsg:") ->
                ScannedContent.NotALink(ContentKind.EMAIL, text)
            lower.startsWith("sms:") || lower.startsWith("smsto:") ->
                ScannedContent.NotALink(ContentKind.SMS, text)
            lower.startsWith("geo:") -> ScannedContent.NotALink(ContentKind.GEO, text)
            !text.contains(' ') && bareDomainRegex.matches(text) ->
                ScannedContent.Link("https://$text")
            else -> ScannedContent.NotALink(ContentKind.TEXT, text)
        }
    }

    /** Validation de la saisie manuelle. Renvoie l'URL normalisée, ou null si invalide. */
    fun normalizeManualInput(input: String): String? {
        val text = input.trim()
        if (text.isEmpty() || text.length > MAX_INPUT_LENGTH || text.any { it.isWhitespace() }) {
            return null
        }
        val link = classify(text) as? ScannedContent.Link ?: return null
        return link.url.takeIf { parse(it) != null }
    }

    /** Découpe une URL http(s). Renvoie null si elle n'a pas d'hôte exploitable. */
    fun parse(url: String): UrlParts? {
        val schemeEnd = url.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = url.substring(0, schemeEnd).lowercase(Locale.ROOT)
        val rest = url.substring(schemeEnd + 3)
        val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        val hasUserInfo = authority.contains('@')
        val hostPort = authority.substringAfterLast('@')
        val host = if (hostPort.startsWith("[")) {
            hostPort.substringBefore(']') + "]" // IPv6
        } else {
            hostPort.substringBefore(':')
        }.trimEnd('.').lowercase(Locale.ROOT)
        if (host.isEmpty()) return null

        val ascii = runCatching { IDN.toASCII(host, IDN.ALLOW_UNASSIGNED) }.getOrDefault(host)
            .lowercase(Locale.ROOT)
        val unicode = runCatching { IDN.toUnicode(ascii, IDN.ALLOW_UNASSIGNED) }.getOrDefault(host)
            .lowercase(Locale.ROOT)
        return UrlParts(scheme, hasUserInfo, ascii, unicode)
    }

    fun isIpAddress(host: String): Boolean =
        ipv4Regex.matches(host) ||
            host.startsWith("[") ||
            (host.isNotEmpty() && host.all { it.isDigit() }) || // "3232235777" = une IP en décimal
            host.startsWith("0x")

    /**
     * Domaine enregistré auprès d'un registre : "secure.paypal.com" -> "paypal.com",
     * "www.impots.gouv.fr" -> "impots.gouv.fr".
     */
    fun registrableDomain(host: String): String {
        if (isIpAddress(host)) return host
        val labels = host.split('.').filter { it.isNotEmpty() }
        if (labels.size <= 2) return labels.joinToString(".")
        val lastTwo = labels.takeLast(2).joinToString(".")
        return if (lastTwo in KnownLists.multiLevelSuffixes) {
            labels.takeLast(3).joinToString(".")
        } else {
            lastTwo
        }
    }

    /** Applique toutes les règles locales à un lien http(s). */
    fun analyzeUrl(url: String): List<Finding> {
        val parts = parse(url) ?: return emptyList()
        val findings = mutableListOf<Finding>()

        findings += schemeFinding(parts.scheme)
        if (parts.hasUserInfo) findings += Finding(FindingType.USERINFO_TRICK)

        val host = parts.asciiHost
        if (isIpAddress(host)) {
            findings += Finding(FindingType.IP_ADDRESS_HOST, host)
            return findings // les règles suivantes portent sur un nom de domaine
        }

        val registrable = registrableDomain(host)
        if (registrable in KnownLists.shorteners || host in KnownLists.shorteners) {
            findings += Finding(FindingType.SHORTENER, registrable)
        }

        val tld = host.substringAfterLast('.')
        if (tld in KnownLists.riskyTlds) findings += Finding(FindingType.RISKY_TLD, ".$tld")

        KnownLists.freeHostingSuffixes.firstOrNull { host.endsWith(".$it") }?.let {
            findings += Finding(FindingType.FREE_HOSTING, it)
        }

        val subdomainCount = host.split('.').size - registrable.split('.').size
        if (subdomainCount >= 3) findings += Finding(FindingType.MANY_SUBDOMAINS)

        val scriptFinding = scriptFinding(parts.unicodeHost)
        if (scriptFinding != null) findings += scriptFinding

        brandFinding(parts.unicodeHost, registrable)?.let { findings += it }
        return findings
    }

    /** HTTPS ou pas : séparé pour pouvoir l'appliquer à la destination finale. */
    fun schemeFinding(scheme: String): Finding =
        if (scheme == "https") Finding(FindingType.HTTPS_OK) else Finding(FindingType.NOT_HTTPS)

    /** Lettres de plusieurs alphabets mélangées dans un même mot = imitation quasi certaine. */
    private fun scriptFinding(unicodeHost: String): Finding? {
        val hasNonAscii = unicodeHost.any { it.code > 127 }
        if (!hasNonAscii) return null
        val mixed = unicodeHost.split('.', '-').any { label ->
            label.filter { it.isLetter() }
                .map { Character.UnicodeScript.of(it.code) }
                .toSet()
                .size > 1
        }
        return if (mixed) Finding(FindingType.MIXED_SCRIPTS) else Finding(FindingType.PUNYCODE)
    }

    /**
     * Cherche une marque connue dans le domaine alors que ce n'est pas un de ses domaines
     * officiels. Deux cas : la marque est écrite telle quelle ("ameli-remboursement.xyz")
     * ou imitée ("paypa1.com", "amaz0n.fr", lettres cyrilliques).
     */
    private fun brandFinding(unicodeHost: String, asciiRegistrable: String): Finding? {
        // Un domaine officiel de n'importe quelle marque connue n'est jamais signalé.
        val isOfficial = KnownLists.brands.any { brand ->
            brand.officialDomains.any { domain ->
                asciiRegistrable == domain || unicodeHost == domain || unicodeHost.endsWith(".$domain")
            }
        }
        if (isOfficial) return null

        val unicodeLabels = unicodeHost.split('.')
        val mainLabelIndex = unicodeLabels.size - asciiRegistrable.split('.').size
        val mainLabel = (unicodeLabels.getOrNull(mainLabelIndex) ?: asciiRegistrable.substringBefore('.'))
            .replace("-", "")
        val tokens = unicodeHost.split('.', '-').filter { it.isNotEmpty() }

        // 1. La marque apparaît telle quelle ("ameli-remboursement.xyz", "paypal.com.secure.top")
        KnownLists.brands.firstOrNull { brand ->
            tokens.any { it == brand.key } ||
                mainLabel == brand.key ||
                (brand.distinctive && brand.key.length >= 6 && mainLabel.contains(brand.key))
        }?.let { return Finding(FindingType.BRAND_IN_DOMAIN, it.key) }

        // 2. La marque est imitée : lettres déguisées ("paypa1", "аmazon" en cyrillique)
        //    ou une à deux lettres changées dans le nom principal ("micosoft").
        KnownLists.brands.firstOrNull { brand ->
            tokens.any { brand.key in lookalikeVariants(it) } || isTypoOf(mainLabel, brand.key)
        }?.let { return Finding(FindingType.LOOKALIKE_DOMAIN, it.key) }

        return null
    }

    /**
     * Versions "lisibles" d'un mot déguisé. Le chiffre 1 peut imiter un l ("paypa1") ou
     * un i ("amel1") : on essaie les deux.
     */
    fun lookalikeVariants(token: String): Set<String> {
        val base = token.map { lookalikeChars[it] ?: it }.joinToString("")
            .replace("rn", "m")
            .replace("vv", "w")
        return setOf(base.replace('1', 'l'), base.replace('1', 'i'))
    }

    /** Fautes de frappe volontaires, plus tolérantes pour les noms longs. */
    private fun isTypoOf(label: String, key: String): Boolean {
        if (label == key) return false
        return lookalikeVariants(label).any { normalized ->
            when {
                key.length >= 8 -> levenshtein(normalized, key) in 1..2
                // 6-7 lettres : une seule faute, et même première lettre ("finance" n'imite pas "binance")
                key.length >= 6 -> normalized.firstOrNull() == key.first() && levenshtein(normalized, key) == 1
                else -> false // noms courts : trop de faux positifs ("apply" vs "apple")
            }
        }
    }
}
