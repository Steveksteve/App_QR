package com.qrsafepro.app.domain.analysis

/**
 * Une marque souvent imitée par les arnaques, avec ses domaines officiels.
 * [key] est le nom sans tiret ni accent, tel qu'on le cherche dans un domaine.
 * [distinctive] = false pour les noms qui sont aussi des mots courants ("orange", "apple") :
 * on ne les cherche alors qu'en mot entier, pour éviter les faux positifs.
 */
data class Brand(val key: String, val officialDomains: Set<String>, val distinctive: Boolean = true)

/** Listes de référence utilisées par [UrlAnalyzer]. Tout est en minuscules. */
object KnownLists {

    val brands: List<Brand> = listOf(
        // Services publics et administrations françaises
        Brand("ameli", setOf("ameli.fr")),
        Brand("impots", setOf("impots.gouv.fr")),
        Brand("antai", setOf("antai.gouv.fr")),
        Brand("franceconnect", setOf("franceconnect.gouv.fr")),
        Brand("moncompteformation", setOf("moncompteformation.gouv.fr")),
        Brand("francetravail", setOf("francetravail.fr")),
        Brand("caf", setOf("caf.fr")),
        Brand("servicepublic", setOf("service-public.fr")),
        // Livraison
        Brand("laposte", setOf("laposte.fr", "laposte.net")),
        Brand("colissimo", setOf("colissimo.fr", "laposte.fr")),
        Brand("chronopost", setOf("chronopost.fr")),
        Brand("mondialrelay", setOf("mondialrelay.fr", "mondialrelay.com")),
        Brand("dhl", setOf("dhl.com", "dhl.fr", "dhl.de")),
        Brand("ups", setOf("ups.com")),
        Brand("fedex", setOf("fedex.com")),
        // Banques et paiement
        Brand("paypal", setOf("paypal.com", "paypal.fr", "paypal.me")),
        Brand("creditagricole", setOf("credit-agricole.fr", "credit-agricole.com")),
        Brand("bnpparibas", setOf("bnpparibas.fr", "bnpparibas.com", "mabanque.bnpparibas")),
        Brand("societegenerale", setOf("societegenerale.fr", "societegenerale.com", "sg.fr")),
        Brand("labanquepostale", setOf("labanquepostale.fr")),
        Brand("lcl", setOf("lcl.fr")),
        Brand("boursorama", setOf("boursorama.com", "boursobank.com")),
        Brand("revolut", setOf("revolut.com")),
        Brand("lydia", setOf("lydia-app.com", "lydia.me"), distinctive = false),
        Brand("binance", setOf("binance.com")),
        Brand("coinbase", setOf("coinbase.com")),
        // Énergie et télécoms
        Brand("edf", setOf("edf.fr", "edf.com")),
        Brand("engie", setOf("engie.fr", "engie.com"), distinctive = false),
        Brand("totalenergies", setOf("totalenergies.fr", "totalenergies.com")),
        Brand("orange", setOf("orange.fr", "orange.com"), distinctive = false),
        Brand("sfr", setOf("sfr.fr")),
        Brand("bouygues", setOf("bouyguestelecom.fr", "bouygues.com")),
        // Commerce
        Brand("amazon", setOf("amazon.fr", "amazon.com", "amazon.de", "amazon.co.uk")),
        Brand("leboncoin", setOf("leboncoin.fr")),
        Brand("vinted", setOf("vinted.fr", "vinted.com")),
        Brand("ebay", setOf("ebay.fr", "ebay.com")),
        Brand("cdiscount", setOf("cdiscount.com")),
        Brand("fnac", setOf("fnac.com")),
        Brand("darty", setOf("darty.com")),
        // Tech et réseaux sociaux
        Brand("google", setOf("google.com", "google.fr", "goo.gl", "youtube.com")),
        Brand("apple", setOf("apple.com", "icloud.com"), distinctive = false),
        Brand("icloud", setOf("icloud.com", "apple.com")),
        Brand("microsoft", setOf("microsoft.com", "live.com", "office.com", "outlook.com")),
        Brand("outlook", setOf("outlook.com", "live.com", "microsoft.com")),
        Brand("netflix", setOf("netflix.com")),
        Brand("spotify", setOf("spotify.com")),
        Brand("facebook", setOf("facebook.com", "fb.com", "fb.me")),
        Brand("instagram", setOf("instagram.com")),
        Brand("whatsapp", setOf("whatsapp.com", "wa.me")),
        Brand("snapchat", setOf("snapchat.com")),
        Brand("tiktok", setOf("tiktok.com")),
        Brand("linkedin", setOf("linkedin.com", "lnkd.in")),
        Brand("steam", setOf("steampowered.com", "steamcommunity.com"), distinctive = false),
        Brand("docusign", setOf("docusign.com", "docusign.net")),
        Brand("dropbox", setOf("dropbox.com")),
        // Transport
        Brand("sncf", setOf("sncf-connect.com", "sncf.com", "sncf.fr")),
        Brand("ratp", setOf("ratp.fr")),
        Brand("tesla", setOf("tesla.com")),
    )

    /** Réducteurs de liens : ils cachent la vraie destination. */
    val shorteners: Set<String> = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd", "v.gd", "buff.ly",
        "cutt.ly", "rebrand.ly", "shorturl.at", "rb.gy", "tiny.cc", "s.id", "t.ly",
        "lnkd.in", "qrco.de", "bl.ink", "x.gd", "shorturl.gg", "urlz.fr", "tinu.be",
    )

    /** Extensions très utilisées par les arnaques (gratuites ou presque, peu contrôlées). */
    val riskyTlds: Set<String> = setOf(
        "xyz", "top", "click", "link", "work", "zip", "mov", "country", "gq", "tk", "ml",
        "cf", "ga", "buzz", "rest", "cam", "icu", "monster", "cfd", "sbs", "lol", "quest",
        "bond", "support", "help",
    )

    /** Hébergeurs gratuits : n'importe qui peut y créer un site en quelques minutes. */
    val freeHostingSuffixes: Set<String> = setOf(
        "github.io", "netlify.app", "vercel.app", "web.app", "firebaseapp.com", "pages.dev",
        "herokuapp.com", "blogspot.com", "weebly.com", "wixsite.com", "glitch.me",
        "000webhostapp.com", "ngrok.io", "ngrok-free.app", "workers.dev", "repl.co",
    )

    /**
     * Suffixes à deux niveaux : pour "impots.gouv.fr", le domaine enregistré est
     * "impots.gouv.fr" et pas "gouv.fr". Liste volontairement courte (pas la Public
     * Suffix List complète) : elle couvre les cas courants en France et en Europe.
     */
    val multiLevelSuffixes: Set<String> = setOf(
        "gouv.fr", "asso.fr", "co.uk", "org.uk", "ac.uk", "gov.uk", "com.au", "net.au",
        "co.jp", "com.br", "co.in", "co.za", "com.cn", "com.tr", "com.mx", "co.nz",
    ) + freeHostingSuffixes
}
