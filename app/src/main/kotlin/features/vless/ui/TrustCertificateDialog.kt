// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package features.vless.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import features.proxy.server.usecase.CertificateCheck
import features.proxy.server.usecase.TlsCertFingerprintInfo
import features.proxy.server.usecase.compareWithSaved

/**
 * Pure-AMOLED confirmation dialog that displays the full SHA-256 certificate fingerprint
 * before pinning it, warning loudly if it differs from an already-saved pin.
 */
@Composable
internal fun TrustCertificateDialog(
    info: TlsCertFingerprintInfo,
    savedPins: String?,
    onTrust: (TlsCertFingerprintInfo) -> Unit,
    onDismiss: () -> Unit,
) {
    val check = info.compareWithSaved(savedPins)
    val title = when (check) {
        CertificateCheck.Changed -> "Certificate Changed"
        CertificateCheck.AlreadyValid -> "Certificate Already Valid"
        CertificateCheck.SameAsSaved -> "Fingerprint Matches Saved Pin"
        CertificateCheck.New -> "Trust Certificate?"
    }
    val message = when (check) {
        CertificateCheck.Changed ->
            "The server returned a different certificate than your saved pin. Only trust it if the server certificate was rotated."
        CertificateCheck.AlreadyValid ->
            "Android already trusts this certificate for ${info.sni}. Pinning is optional."
        CertificateCheck.SameAsSaved ->
            "The certificate matches the SHA-256 fingerprint already saved for this node."
        CertificateCheck.New ->
            "Verify this full SHA-256 fingerprint with your server administrator before trusting it."
    }
    val colors = LocalVlessColors.current
    val accentColor = when (check) {
        CertificateCheck.Changed -> colors.errorRed
        CertificateCheck.AlreadyValid,
        CertificateCheck.SameAsSaved -> colors.connectedEmerald
        CertificateCheck.New -> colors.latencyAmber
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainer,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurfaceVariant,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = if (check == CertificateCheck.Changed) accentColor else colors.onSurface,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${info.host}:${info.port} (SNI ${info.sni})",
                        style = VlessMonoStyle.copy(fontSize = 10.5.sp),
                        color = colors.onSurfaceVariant,
                    )
                    Text(
                        text = info.sha256Hex.chunked(2).joinToString(":"),
                        style = VlessMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                        color = colors.onSurface,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(onClick = { onTrust(info) }) {
                Text(
                    text = if (check == CertificateCheck.Changed) "Replace Pin" else "Trust & Pin",
                    color = accentColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
    )
}
