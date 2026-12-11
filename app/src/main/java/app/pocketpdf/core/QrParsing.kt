package app.pocketpdf.core

import java.net.URLDecoder

enum class QrKind { Url, Upi, Wifi, Phone, Email, Geo, Sms, Text }

data class QrInfo(
    val kind: QrKind,
    val title: String,
    val fields: List<Pair<String, String>>,
    /** Something the phone can open (browser, UPI app, dialler, maps…). */
    val canOpen: Boolean,
)

/** Turns the raw text of a QR or barcode into something readable. Pure, so it is unit-tested. */
object QrParsing {

    fun describe(raw: String): QrInfo {
        val text = raw.trim()
        val lower = text.lowercase()
        return when {
            lower.startsWith("upi://") -> upi(text)
            lower.startsWith("http://") || lower.startsWith("https://") ->
                QrInfo(QrKind.Url, "Web link", listOf("Address" to text), true)
            lower.startsWith("wifi:") -> wifi(text)
            lower.startsWith("tel:") ->
                QrInfo(QrKind.Phone, "Phone number", listOf("Number" to text.substring(4)), true)
            lower.startsWith("mailto:") ->
                QrInfo(QrKind.Email, "Email", listOf("Address" to text.substring(7).substringBefore('?')), true)
            lower.startsWith("geo:") ->
                QrInfo(QrKind.Geo, "Location", listOf("Coordinates" to text.substring(4)), true)
            lower.startsWith("smsto:") || lower.startsWith("sms:") ->
                QrInfo(QrKind.Sms, "Text message", listOf("To" to text.substringAfter(':').substringBefore(':')), true)
            else -> QrInfo(QrKind.Text, "Text", listOf("Content" to text), false)
        }
    }

    private fun upi(text: String): QrInfo {
        val params = queryOf(text)
        val fields = ArrayList<Pair<String, String>>()
        params["pn"]?.let { fields.add("Payee" to it) }
        params["pa"]?.let { fields.add("UPI ID" to it) }
        params["am"]?.let { fields.add("Amount" to "₹$it") }
        params["tn"]?.let { fields.add("Note" to it) }
        if (fields.isEmpty()) fields.add("Content" to text)
        return QrInfo(QrKind.Upi, "UPI payment", fields, true)
    }

    private fun wifi(text: String): QrInfo {
        val body = text.substring(5)
        val parts = splitUnescaped(body, ';')
        val map = HashMap<String, String>()
        for (p in parts) {
            val i = p.indexOf(':')
            if (i > 0) map[p.substring(0, i).uppercase()] = unescape(p.substring(i + 1))
        }
        val fields = ArrayList<Pair<String, String>>()
        map["S"]?.let { fields.add("Network" to it) }
        map["T"]?.let { fields.add("Security" to it) }
        map["P"]?.let { fields.add("Password" to it) }
        if (fields.isEmpty()) fields.add("Content" to text)
        return QrInfo(QrKind.Wifi, "Wi-Fi network", fields, false)
    }

    /** Query parameters of "scheme://host?a=b&c=d", decoded. */
    fun queryOf(text: String): Map<String, String> {
        val q = text.substringAfter('?', "")
        if (q.isEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in q.split('&')) {
            val i = pair.indexOf('=')
            if (i <= 0) continue
            val key = decode(pair.substring(0, i)).lowercase()
            out[key] = decode(pair.substring(i + 1))
        }
        return out
    }

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (e: Exception) {
        s
    }

    private fun splitUnescaped(s: String, sep: Char): List<String> {
        val out = ArrayList<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                cur.append(c).append(s[i + 1])
                i += 2
                continue
            }
            if (c == sep) {
                out.add(cur.toString())
                cur.setLength(0)
            } else {
                cur.append(c)
            }
            i++
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    private fun unescape(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) {
                sb.append(s[i + 1])
                i += 2
            } else {
                sb.append(s[i])
                i++
            }
        }
        return sb.toString()
    }
}
