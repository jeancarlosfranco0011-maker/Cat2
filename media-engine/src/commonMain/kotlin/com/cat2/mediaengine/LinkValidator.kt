package com.cat2.mediaengine

/**
 * Política de red. [Strict] es la de producción: solo https y nunca direcciones locales o internas.
 * [Permissive] existe únicamente para las pruebas con un servidor local.
 */
data class NetworkPolicy(
    val allowInsecure: Boolean = false,
    val allowPrivateHosts: Boolean = false,
) {
    companion object {
        val Strict = NetworkPolicy()
        val Permissive = NetworkPolicy(allowInsecure = true, allowPrivateHosts = true)
    }
}

/** Valida los enlaces antes de procesarlos. Lógica pura: no hace consultas de red. */
object LinkValidator {
    const val MAX_LENGTH = 2048

    /** Comprobaciones mínimas que valen también para direcciones sin esquema (p. ej. archive.org/details/...). */
    fun checkBasic(input: String): Cat2Error? {
        if (input.length > MAX_LENGTH) return invalid("El enlace es demasiado largo.")
        if (input.any { it.isWhitespace() || it.code < 32 || it.code == 127 }) {
            return invalid("El enlace contiene espacios o caracteres no válidos.")
        }
        return null
    }

    /** Devuelve null si el enlace es aceptable, o el error que se debe mostrar. */
    fun check(url: String, policy: NetworkPolicy = NetworkPolicy.Strict): Cat2Error? {
        checkBasic(url)?.let { return it }
        val separator = url.indexOf("://")
        if (separator <= 0) return invalid("El enlace debe empezar por https://")
        val scheme = url.substring(0, separator).lowercase()
        if (scheme != "https" && !(scheme == "http" && policy.allowInsecure)) {
            return invalid(if (scheme == "http") "Solo se admiten enlaces seguros (https://)." else "Tipo de enlace no admitido ($scheme://).")
        }
        val rest = url.substring(separator + 3)
        val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.isEmpty()) return invalid("El enlace no indica un servidor.")
        if (authority.contains('@')) return invalid("No se admiten enlaces con usuario o contraseña incluidos.")
        val hostAndPort = splitHostPort(authority) ?: return invalid("El servidor del enlace no es válido.")
        val host = hostAndPort.first
        val port = hostAndPort.second
        if (host.isEmpty()) return invalid("El servidor del enlace no es válido.")
        if (port != null && port !in 1..65535) return invalid("El puerto del enlace no es válido.")
        if (!policy.allowPrivateHosts) {
            if (port != null && port != 443 && port < 1024) return invalid("El enlace usa un puerto reservado que Cat2 no admite.")
            if (isPrivateHost(host)) {
                return invalid("El enlace apunta a una dirección de red local o interna, que Cat2 no consulta por seguridad.")
            }
        }
        return null
    }

    /** true para localhost, nombres internos y direcciones IP privadas, de bucle local, de enlace local o reservadas. */
    fun isPrivateHost(host: String): Boolean {
        val h = host.trimEnd('.').lowercase()
        if (h.isEmpty()) return true
        val internalSuffixes = listOf(".localhost", ".local", ".internal", ".lan", ".intranet", ".corp", ".home.arpa")
        if (h == "localhost" || internalSuffixes.any { h.endsWith(it) }) return true
        if (h.contains(':')) return isPrivateIpv6(h)
        // Nombre sin dominio ("router") o con formas numéricas raras ("2130706433", "0x7f.1", "127.1").
        if (!h.contains('.') || h.startsWith("0x")) return true
        if (h.all { it.isDigit() || it == '.' }) {
            val parts = parseIpv4(h) ?: return true
            return isPrivateIpv4(parts)
        }
        return false
    }

    private fun splitHostPort(authority: String): Pair<String, Int?>? {
        if (authority.startsWith("[")) {
            val end = authority.indexOf(']')
            if (end < 0) return null
            val host = authority.substring(1, end).lowercase()
            val tail = authority.substring(end + 1)
            if (tail.isEmpty()) return host to null
            if (!tail.startsWith(":")) return null
            val port = tail.substring(1).toIntOrNull() ?: return null
            return host to port
        }
        val index = authority.lastIndexOf(':')
        if (index < 0) return authority.lowercase() to null
        val port = authority.substring(index + 1).toIntOrNull() ?: return null
        return authority.substring(0, index).lowercase() to port
    }

    private fun parseIpv4(host: String): IntArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val numbers = IntArray(4)
        for (i in 0 until 4) {
            val text = parts[i]
            if (text.isEmpty() || text.length > 3 || !text.all { it.isDigit() }) return null
            val value = text.toInt()
            if (value > 255) return null
            numbers[i] = value
        }
        return numbers
    }

    private fun isPrivateIpv4(p: IntArray): Boolean {
        val a = p[0]
        val b = p[1]
        return a == 0 || a == 10 || a == 127 || a >= 224 ||
            (a == 100 && b in 64..127) ||
            (a == 169 && b == 254) ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 192 && b == 0 && p[2] == 0) ||
            (a == 198 && b in 18..19)
    }

    private fun isPrivateIpv6(h: String): Boolean =
        h == "::" || h == "::1" || h.startsWith("::ffff:") ||
            h.startsWith("fe8") || h.startsWith("fe9") || h.startsWith("fea") || h.startsWith("feb") ||
            h.startsWith("fc") || h.startsWith("fd") || h.startsWith("ff")

    private fun invalid(message: String): Cat2Error = ErrorHandler.of(ErrorCode.INVALID_LINK, message)
}
