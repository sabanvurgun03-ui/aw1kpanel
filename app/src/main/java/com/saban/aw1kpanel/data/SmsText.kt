package com.saban.aw1kpanel.data

/**
 * Gönderilecek SMS'i modemdeki sms_tool_q'nun doğru kodlayabildiği biçime getirir (QModem kaynağından doğrulandı):
 * numara yalnız rakam ve ülke koduyla başlamalı, metin GSM 7 bit ve en çok 160 karakter olmalı.
 */
object SmsText {
    const val MAX = 160
    private val NUMBER = Regex("^\\+?[0-9]{3,15}$")
    private const val EXTENDED = "[]{}\\^~|" // GSM'de iki karakterlik yer tutar
    private val MAP = mapOf(
        'ç' to "c", 'ğ' to "g", 'ı' to "i", 'ö' to "o", 'ş' to "s", 'ü' to "u", 'â' to "a", 'î' to "i", 'û' to "u",
        'Ç' to "C", 'Ğ' to "G", 'İ' to "I", 'Ö' to "O", 'Ş' to "S", 'Ü' to "U", 'Â' to "A", 'Î' to "I", 'Û' to "U",
        '’' to "'", '‘' to "'", '`' to "'", '“' to "\"", '”' to "\"", '–' to "-", '—' to "-", '…' to "...",
        '€' to "EUR", '₺' to "TL", '\u00a0' to " ", '\t' to " ", '\r' to "",
    )

    fun isNumber(s: String) = NUMBER.matches(s.replace(" ", ""))

    /** "+90 532…", "0090532…", "0532…" ve "532…" → "90532…"; kısa numaralar (5555) aynen kalır. */
    fun number(s: String): String {
        val raw = s.replace(" ", "")
        val n = raw.removePrefix("+").let { if (it.length > 11) it.removePrefix("00") else it }
        return when {
            raw.startsWith("+") -> n
            n.length == 11 && n.startsWith("0") -> "9$n"
            n.length == 10 && n.startsWith("5") -> "90$n"
            else -> n
        }
    }

    fun plain(s: String): String = buildString {
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            i += Character.charCount(cp)
            val c = if (cp < 0x10000) cp.toChar() else null
            when {
                c != null && MAP.containsKey(c) -> append(MAP.getValue(c))
                cp == 10 || cp in 32..126 -> append(cp.toChar())
                cp == 0x200D || cp == 0xFE0F -> Unit // emoji birleştiricileri
                else -> append('?')
            }
        }
    }.trim()

    fun length(plain: String): Int = plain.length + plain.count { it in EXTENDED }
}
