// Copyright 2026, AsteriskNG contributors
// SPDX-License-Identifier: GPL-3.0

package engine.proxy

import app.AppState
import java.security.SecureRandom

private const val GeneratedUsername = "asterisk"
private const val GeneratedPasswordLength = 20

// Avoid look-alike characters so users can type the password cleanly into another app.
private const val PasswordAlphabet = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"

/** Xray only enforces authentication when both username and password are non-blank. */
internal fun hasLocalProxyCredentials(username: String, password: String): Boolean =
    username.isNotBlank() && password.isNotBlank()

internal val AppState.isLocalProxyProtected: Boolean
    get() = hasLocalProxyCredentials(localProxyUsername, localProxyPassword)

/** Generates a random local proxy password on new installs without overwriting existing credentials. */
internal fun AppState.withLocalProxyCredentials(): AppState {
    if (isLocalProxyProtected) return this
    return copy(
        localProxyUsername = localProxyUsername.trim().ifEmpty { GeneratedUsername },
        localProxyPassword = generateLocalProxyPassword(),
    )
}

internal fun generateLocalProxyPassword(): String {
    val random = SecureRandom()
    return String(CharArray(GeneratedPasswordLength) { PasswordAlphabet[random.nextInt(PasswordAlphabet.length)] })
}
