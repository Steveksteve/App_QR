package com.qrsafepro.app.ui.components

import android.content.Context
import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.qrsafepro.app.R
import com.qrsafepro.app.domain.model.ContentKind
import com.qrsafepro.app.domain.model.Finding
import com.qrsafepro.app.domain.model.FindingType
import com.qrsafepro.app.domain.model.Severity
import com.qrsafepro.app.domain.model.Verdict
import com.qrsafepro.app.ui.theme.LocalVerdictColors

/** Couleur principale et couleur de fond d'un verdict. */
@Composable
fun verdictColors(verdict: Verdict): Pair<Color, Color> {
    val colors = LocalVerdictColors.current
    return when (verdict) {
        Verdict.SAFE -> colors.safe to colors.safeContainer
        Verdict.SUSPICIOUS -> colors.suspicious to colors.suspiciousContainer
        Verdict.DANGEROUS -> colors.dangerous to colors.dangerousContainer
        Verdict.NOT_A_LINK -> colors.neutral to colors.neutralContainer
    }
}

@Composable
fun severityColor(severity: Severity): Color {
    val colors = LocalVerdictColors.current
    return when (severity) {
        Severity.OK -> colors.safe
        Severity.INFO -> colors.neutral
        Severity.WARNING -> colors.suspicious
        Severity.DANGER -> colors.dangerous
    }
}

fun verdictIcon(verdict: Verdict): ImageVector = when (verdict) {
    Verdict.SAFE -> Icons.Filled.CheckCircle
    Verdict.SUSPICIOUS -> Icons.Filled.Warning
    Verdict.DANGEROUS -> Icons.Filled.Dangerous
    Verdict.NOT_A_LINK -> Icons.Filled.Info
}

@Composable
fun verdictLabel(verdict: Verdict): String = stringResource(
    when (verdict) {
        Verdict.SAFE -> R.string.verdict_safe
        Verdict.SUSPICIOUS -> R.string.verdict_suspicious
        Verdict.DANGEROUS -> R.string.verdict_dangerous
        Verdict.NOT_A_LINK -> R.string.verdict_not_a_link
    }
)

@Composable
fun contentKindLabel(kind: ContentKind): String = stringResource(
    when (kind) {
        ContentKind.LINK -> R.string.kind_link
        ContentKind.WIFI -> R.string.kind_wifi
        ContentKind.PHONE -> R.string.kind_phone
        ContentKind.EMAIL -> R.string.kind_email
        ContentKind.SMS -> R.string.kind_sms
        ContentKind.GEO -> R.string.kind_geo
        ContentKind.TEXT -> R.string.kind_text
    }
)

/** Phrase expliquant un constat à l'utilisateur, dans sa langue. */
@Composable
fun findingText(finding: Finding): String {
    val context = LocalContext.current
    return findingText(context, finding)
}

fun findingText(context: Context, finding: Finding): String {
    val res = context.resources
    val detail = finding.detail.orEmpty()
    val number = detail.toIntOrNull() ?: 0
    return when (finding.type) {
        FindingType.NOT_HTTPS -> res.getString(R.string.finding_not_https)
        FindingType.HTTPS_OK -> res.getString(R.string.finding_https_ok)
        FindingType.IP_ADDRESS_HOST -> res.getString(R.string.finding_ip_host, detail)
        FindingType.USERINFO_TRICK -> res.getString(R.string.finding_userinfo)
        FindingType.SHORTENER -> res.getString(R.string.finding_shortener, detail)
        FindingType.LOOKALIKE_DOMAIN -> res.getString(R.string.finding_lookalike, detail)
        FindingType.BRAND_IN_DOMAIN -> res.getString(R.string.finding_brand, detail)
        FindingType.MIXED_SCRIPTS -> res.getString(R.string.finding_mixed_scripts)
        FindingType.PUNYCODE -> res.getString(R.string.finding_punycode)
        FindingType.RISKY_TLD -> res.getString(R.string.finding_risky_tld, detail)
        FindingType.FREE_HOSTING -> res.getString(R.string.finding_free_hosting, detail)
        FindingType.MANY_SUBDOMAINS -> res.getString(R.string.finding_many_subdomains)
        FindingType.REDIRECTS -> res.getQuantityString(R.plurals.finding_redirects, number, number)
        FindingType.MANY_REDIRECTS -> res.getQuantityString(R.plurals.finding_many_redirects, number, number)
        FindingType.DOMAIN_CHANGED -> res.getString(R.string.finding_domain_changed, detail)
        FindingType.UNREACHABLE -> res.getString(R.string.finding_unreachable)
        FindingType.NEW_DOMAIN -> res.getQuantityString(R.plurals.finding_new_domain, number, number)
        FindingType.ESTABLISHED_DOMAIN -> {
            val years = number / 365
            if (years >= 1) {
                res.getQuantityString(R.plurals.finding_established_years, years, years)
            } else {
                res.getQuantityString(R.plurals.finding_established_days, number, number)
            }
        }
        FindingType.SAFE_BROWSING_MATCH -> res.getString(R.string.finding_safe_browsing_match, threatLabel(context, detail))
        FindingType.SAFE_BROWSING_CLEAN -> res.getString(R.string.finding_safe_browsing_clean)
        FindingType.OFFLINE -> res.getString(R.string.finding_offline)
        FindingType.SAFE_BROWSING_DISABLED -> res.getString(R.string.finding_safe_browsing_disabled)
        FindingType.ONLINE_CHECK_FAILED -> res.getString(R.string.finding_check_failed, detail)
    }
}

private fun threatLabel(context: Context, threatType: String): String = context.getString(
    when (threatType) {
        "MALWARE", "POTENTIALLY_HARMFUL_APPLICATION" -> R.string.threat_malware
        "SOCIAL_ENGINEERING" -> R.string.threat_phishing
        "UNWANTED_SOFTWARE" -> R.string.threat_unwanted
        else -> R.string.threat_other
    }
)

/** Une ligne « Pourquoi ce verdict » : pastille de couleur + icône + phrase. */
@Composable
fun FindingRow(finding: Finding, modifier: Modifier = Modifier) {
    val color = severityColor(finding.type.severity)
    Row(
        modifier = modifier.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .background(color.copy(alpha = 0.15f), CircleShape)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = severityIcon(finding.type.severity),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(text = findingText(finding), style = MaterialTheme.typography.bodyMedium)
    }
}

private fun severityIcon(severity: Severity): ImageVector = when (severity) {
    Severity.OK -> Icons.Filled.CheckCircle
    Severity.INFO -> Icons.Filled.Info
    Severity.WARNING -> Icons.Filled.Warning
    Severity.DANGER -> Icons.Filled.Dangerous
}

fun formatDateTime(context: Context, millis: Long): String =
    DateUtils.formatDateTime(
        context,
        millis,
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
    )
