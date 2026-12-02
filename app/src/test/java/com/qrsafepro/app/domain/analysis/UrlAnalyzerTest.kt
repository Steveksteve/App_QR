package com.qrsafepro.app.domain.analysis

import com.qrsafepro.app.domain.model.ContentKind
import com.qrsafepro.app.domain.model.Finding
import com.qrsafepro.app.domain.model.FindingType
import com.qrsafepro.app.domain.model.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Jeu d'URL saines et piégées. Chaque règle de détection a au moins un cas positif
 * et les sites officiels ne doivent jamais être signalés (faux positifs).
 */
class UrlAnalyzerTest {

    private fun types(url: String) = UrlAnalyzer.analyzeUrl(url).map { it.type }.toSet()
    private fun verdict(url: String) = Scoring.verdict(Scoring.score(UrlAnalyzer.analyzeUrl(url)))

    // --- Sites officiels : aucun signal d'imitation ---

    @Test
    fun officialSites_areSafe() {
        listOf(
            "https://www.paypal.com/fr/home",
            "https://www.ameli.fr/assure",
            "https://www.impots.gouv.fr/accueil",
            "https://www.laposte.fr/outils/suivre-vos-envois",
            "https://www.sncf-connect.com",
            "https://accounts.google.com/signin",
            "https://www.credit-agricole.fr",
        ).forEach { url ->
            assertEquals(url, Verdict.SAFE, verdict(url))
            assertFalse(url, FindingType.LOOKALIKE_DOMAIN in types(url))
            assertFalse(url, FindingType.BRAND_IN_DOMAIN in types(url))
        }
    }

    @Test
    fun unrelatedCommonWords_areNotFlaggedAsBrands() {
        // "finance" est à une lettre de "binance", "apply" de "apple" : ne pas signaler.
        assertNull(UrlAnalyzer.analyzeUrl("https://finance.yahoo.com").firstOrNull { it.type == FindingType.LOOKALIKE_DOMAIN })
        assertFalse(FindingType.LOOKALIKE_DOMAIN in types("https://apply.example.com"))
        assertFalse(FindingType.BRAND_IN_DOMAIN in types("https://orangejuice.com"))
    }

    // --- Imitations de marques ---

    @Test
    fun digitSubstitution_isLookalike() {
        val findings = UrlAnalyzer.analyzeUrl("https://paypa1.com/login")
        val lookalike = findings.first { it.type == FindingType.LOOKALIKE_DOMAIN }
        assertEquals("paypal", lookalike.detail)
    }

    @Test
    fun typoInLongBrand_isLookalike() {
        assertTrue(FindingType.LOOKALIKE_DOMAIN in types("https://www.micosoft.com"))
        assertTrue(FindingType.LOOKALIKE_DOMAIN in types("https://leboncoim.fr/annonce"))
    }

    @Test
    fun brandInsideScamDomain_isFlagged() {
        val found = types("https://ameli-remboursement.xyz/carte")
        assertTrue(FindingType.BRAND_IN_DOMAIN in found)
        assertTrue(FindingType.RISKY_TLD in found)
        assertTrue(verdict("https://ameli-remboursement.xyz/carte") != Verdict.SAFE)
    }

    @Test
    fun brandAsSubdomainOfOtherSite_isFlagged() {
        assertTrue(FindingType.BRAND_IN_DOMAIN in types("https://paypal.com.secure-verify.top/login"))
    }

    @Test
    fun disguisedTokenWithDigit_isLookalike() {
        // "amel1" ressemble à "ameli" une fois les chiffres remplacés par des lettres
        assertTrue(FindingType.LOOKALIKE_DOMAIN in types("https://amel1-remboursement.xyz"))
        assertEquals(Verdict.DANGEROUS, verdict("https://amel1-remboursement.xyz"))
    }

    @Test
    fun cyrillicLetters_areDetected() {
        // "р" et "а" sont cyrilliques : visuellement "paypal.com"
        val found = types("https://раypal.com")
        assertTrue(FindingType.MIXED_SCRIPTS in found || FindingType.LOOKALIKE_DOMAIN in found)
        assertEquals(Verdict.DANGEROUS, verdict("https://раypal.com"))
    }

    // --- Règles techniques ---

    @Test
    fun http_isFlagged_https_isOk() {
        assertTrue(FindingType.NOT_HTTPS in types("http://example.com"))
        assertTrue(FindingType.HTTPS_OK in types("https://example.com"))
    }

    @Test
    fun ipAddressHost_isFlagged() {
        val found = types("http://192.168.10.4/paiement")
        assertTrue(FindingType.IP_ADDRESS_HOST in found)
        assertTrue(UrlAnalyzer.isIpAddress("3232235777")) // IP écrite en décimal
    }

    @Test
    fun userInfoTrick_isFlagged() {
        val found = types("https://www.ameli.fr@evil.example/login")
        assertTrue(FindingType.USERINFO_TRICK in found)
        // Le vrai hôte est evil.example, pas ameli.fr
        assertEquals("evil.example", UrlAnalyzer.parse("https://www.ameli.fr@evil.example/login")?.asciiHost)
    }

    @Test
    fun shortener_isFlagged() {
        val finding = UrlAnalyzer.analyzeUrl("https://bit.ly/3xK9q").first { it.type == FindingType.SHORTENER }
        assertEquals("bit.ly", finding.detail)
    }

    @Test
    fun freeHostingAndManySubdomains_areFlagged() {
        assertTrue(FindingType.FREE_HOSTING in types("https://login-verify.github.io"))
        assertTrue(FindingType.MANY_SUBDOMAINS in types("https://a.b.c.secure-login.com"))
    }

    // --- Classement du contenu et saisie manuelle ---

    @Test
    fun classify_recognisesNonLinks() {
        assertEquals(ContentKind.WIFI, (UrlAnalyzer.classify("WIFI:S:Maison;T:WPA;P:secret;;") as ScannedContent.NotALink).kind)
        assertEquals(ContentKind.PHONE, (UrlAnalyzer.classify("tel:+33612345678") as ScannedContent.NotALink).kind)
        assertEquals(ContentKind.TEXT, (UrlAnalyzer.classify("Bonjour tout le monde") as ScannedContent.NotALink).kind)
    }

    @Test
    fun classify_completesBareDomains() {
        assertEquals(ScannedContent.Link("https://exemple.fr/promo"), UrlAnalyzer.classify("exemple.fr/promo"))
    }

    @Test
    fun manualInput_validation() {
        assertNull(UrlAnalyzer.normalizeManualInput(""))
        assertNull(UrlAnalyzer.normalizeManualInput("pas une adresse"))
        assertNull(UrlAnalyzer.normalizeManualInput("bonjour"))
        assertEquals("https://exemple.fr", UrlAnalyzer.normalizeManualInput("  exemple.fr "))
        assertEquals("http://exemple.fr", UrlAnalyzer.normalizeManualInput("http://exemple.fr"))
    }

    @Test
    fun registrableDomain_handlesMultiLevelSuffixes() {
        assertEquals("impots.gouv.fr", UrlAnalyzer.registrableDomain("www.impots.gouv.fr"))
        assertEquals("paypal.com", UrlAnalyzer.registrableDomain("secure.paypal.com"))
        assertEquals("bbc.co.uk", UrlAnalyzer.registrableDomain("news.bbc.co.uk"))
    }

    // --- Score ---

    @Test
    fun scoring_isCappedAndThresholded() {
        assertEquals(Verdict.SAFE, Scoring.verdict(0))
        assertEquals(Verdict.SUSPICIOUS, Scoring.verdict(30))
        assertEquals(Verdict.DANGEROUS, Scoring.verdict(60))
        val many = List(10) { Finding(FindingType.LOOKALIKE_DOMAIN) }
        assertEquals(100, Scoring.score(many))
    }

    @Test
    fun levenshtein_basics() {
        assertEquals(0, levenshtein("paypal", "paypal"))
        assertEquals(1, levenshtein("paypa1", "paypal"))
        assertEquals(1, levenshtein("micosoft", "microsoft"))
        assertEquals(3, levenshtein("kitten", "sitting"))
    }
}
