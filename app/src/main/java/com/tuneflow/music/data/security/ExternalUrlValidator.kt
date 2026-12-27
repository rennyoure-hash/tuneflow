package com.tuneflow.music.data.security

import java.net.IDN
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Validation for URLs received from search input, Android share intents and persisted tracks.
 * URLs must use HTTPS, must not contain credentials, and must resolve only to public IP space.
 */
object ExternalUrlValidator {

    const val MAX_URL_LENGTH = 2_048
    const val MAX_SHARED_QUERY_LENGTH = 256

    private val sharedUrlPattern = Regex("(?i)https://[^\\s<>\\\"']+")

    fun validateHttpsUrlSyntax(input: String): Result<String> = runCatching {
        require(input.none(Char::isISOControl)) { "URL mengandung karakter kontrol" }
        val value = input.trim()
        require(value.isNotEmpty()) { "URL kosong" }
        require(value.length <= MAX_URL_LENGTH) { "URL terlalu panjang" }

        val uri = URI(value)
        require(uri.isAbsolute && uri.scheme.equals("https", ignoreCase = true)) {
            "Hanya URL HTTPS yang diizinkan"
        }
        require(uri.rawUserInfo == null) { "URL dengan kredensial tidak diizinkan" }
        require(uri.port == -1 || uri.port == 443) { "Port URL tidak diizinkan" }

        val rawHost = uri.host?.trimEnd('.')?.lowercase()
            ?: throw IllegalArgumentException("Host URL tidak valid")
        val host = IDN.toASCII(rawHost, IDN.USE_STD3_ASCII_RULES).lowercase()
        require(host.contains('.')) { "Host URL tidak valid" }
        require(!host.endsWith(".localhost") && host != "localhost") {
            "Alamat lokal tidak diizinkan"
        }
        require(!host.endsWith(".local") && !host.endsWith(".internal") &&
            !host.endsWith(".lan") && !host.endsWith(".home")) {
            "Domain jaringan lokal tidak diizinkan"
        }
        require(!host.contains(':') && !host.all { it.isDigit() || it == '.' }) {
            "Alamat IP langsung tidak diizinkan"
        }

        value
    }

    /**
     * Performs DNS checks on an IO dispatcher before passing a remote URL to yt-dlp.
     * Rejecting any non-public answer helps prevent localhost/private-network requests.
     */
    fun validatePublicHttpsUrl(input: String): Result<String> {
        val syntax = validateHttpsUrlSyntax(input)
        return syntax.mapCatching { safeUrl ->
            val host = URI(safeUrl).host
                ?: throw IllegalArgumentException("Host URL tidak valid")
            val addresses = InetAddress.getAllByName(host)
            require(addresses.isNotEmpty() && addresses.all(::isPublicAddress)) {
                "URL mengarah ke alamat jaringan privat atau khusus"
            }
            safeUrl
        }
    }

    internal fun isPublicAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress ||
            address.isLinkLocalAddress || address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return false
        }

        val bytes = address.address.map { it.toInt() and 0xFF }
        return when (address) {
            is Inet4Address -> {
                val first = bytes[0]
                val second = bytes[1]
                val third = bytes[2]
                when {
                    first == 0 || first == 10 || first == 127 -> false
                    first == 100 && second in 64..127 -> false // Shared address space.
                    first == 169 && second == 254 -> false
                    first == 172 && second in 16..31 -> false
                    first == 192 && second == 0 -> false // IETF protocol assignments.
                    first == 192 && second == 88 && third == 99 -> false
                    first == 192 && second == 168 -> false
                    first == 198 && (second == 18 || second == 19 || second == 51) -> false
                    first == 203 && second == 0 -> false // Documentation range.
                    first >= 224 -> false
                    else -> true
                }
            }
            is Inet6Address -> {
                val first = bytes[0]
                val second = bytes[1]
                // Only global-unicast 2000::/3 is accepted. Reject transition,
                // documentation and protocol-assignment ranges that may encode
                // or route to non-public IPv4 destinations.
                val isGlobalUnicast = first in 0x20..0x3F
                val isTeredo = first == 0x20 && second == 0x01 &&
                    bytes[2] == 0x00 && bytes[3] <= 0x01
                val isSixToFour = first == 0x20 && second == 0x02
                val isDocumentation = first == 0x20 && second == 0x01 &&
                    bytes[2] == 0x0D && bytes[3] == 0xB8
                val isOrchid = first == 0x20 && second == 0x01 &&
                    bytes[2] == 0x00 && bytes[3] in 0x10..0x2F
                isGlobalUnicast && !isTeredo && !isSixToFour &&
                    !isDocumentation && !isOrchid
            }
            else -> true
        }
    }

    /**
     * Accept a plain search phrase or extract one HTTPS link from a share payload.
     * Never forwards arbitrary ACTION_SEND text directly to yt-dlp.
     */
    fun sanitizeSharedInput(input: String): String? {
        if (input.any(Char::isISOControl)) return null
        val value = input.trim()
        if (value.isEmpty() || value.length > MAX_URL_LENGTH) {
            return null
        }

        val match = sharedUrlPattern.find(value)
        if (match != null) {
            val candidate = match.value.trimEnd('.', ',', ';', ')', ']', '}')
            return validateHttpsUrlSyntax(candidate).getOrNull()
        }

        if (value.contains("://") || value.length > MAX_SHARED_QUERY_LENGTH) return null
        return value
    }

    /**
     * Sanitize Android share input and resolve public-address checks before it reaches
     * the ViewModel/search pipeline. DNS work is deliberately kept off the UI thread.
     */
    suspend fun sanitizeSharedInputForSearch(input: String): String? = withContext(Dispatchers.IO) {
        val safeInput = sanitizeSharedInput(input) ?: return@withContext null
        if (safeInput.startsWith("https://", ignoreCase = true)) {
            validatePublicHttpsUrl(safeInput).getOrNull()
        } else {
            safeInput
        }
    }
}
