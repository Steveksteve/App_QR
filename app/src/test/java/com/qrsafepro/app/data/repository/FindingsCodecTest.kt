package com.qrsafepro.app.data.repository

import com.qrsafepro.app.domain.model.Finding
import com.qrsafepro.app.domain.model.FindingType
import org.junit.Assert.assertEquals
import org.junit.Test

class FindingsCodecTest {

    @Test
    fun encodeThenDecode_returnsSameFindings() {
        val findings = listOf(
            Finding(FindingType.LOOKALIKE_DOMAIN, "paypal"),
            Finding(FindingType.NOT_HTTPS),
            Finding(FindingType.NEW_DOMAIN, "3"),
        )
        assertEquals(findings, FindingsCodec.decode(FindingsCodec.encode(findings)))
    }

    @Test
    fun separatorsInDetail_doNotBreakDecoding() {
        val findings = listOf(Finding(FindingType.DOMAIN_CHANGED, "evil\tsite\nnext"))
        val decoded = FindingsCodec.decode(FindingsCodec.encode(findings))
        assertEquals(1, decoded.size)
        assertEquals("evil site next", decoded.first().detail)
    }

    @Test
    fun unknownType_isIgnored() {
        val decoded = FindingsCodec.decode("REMOVED_RULE\tx\nHTTPS_OK\t")
        assertEquals(listOf(Finding(FindingType.HTTPS_OK)), decoded)
    }

    @Test
    fun redirectChain_roundTrip() {
        val chain = listOf("https://bit.ly/a", "https://exemple.fr/b")
        assertEquals(chain, FindingsCodec.decodeChain(FindingsCodec.encodeChain(chain)))
        assertEquals(emptyList<String>(), FindingsCodec.decodeChain(""))
    }
}
