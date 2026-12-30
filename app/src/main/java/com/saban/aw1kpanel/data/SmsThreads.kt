package com.saban.aw1kpanel.data

import android.content.Context
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import org.json.JSONArray
import org.json.JSONObject

/**
 * Modemdeki araç SMS saatini saat dilimini atıp UTC'ymiş gibi verir (sms-tool_q, `timegm`): 12:45'te gelen mesaj
 * "12:45 UTC" görünür. SMS zamanları uygulamada hep bu biçimde tutulur; gerçek ana çevirmek için [toEpoch].
 */
object SmsTime {
    fun toEpoch(wall: Long): Long =
        LocalDateTime.ofEpochSecond(wall, 0, ZoneOffset.UTC).atZone(ZoneId.systemDefault()).toEpochSecond()

    fun now(): Long = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC)

    fun local(wall: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochSecond(wall), ZoneOffset.UTC)
}

/**
 * Uygulamadan gönderilen SMS (modem gönderileni saklamaz, telefonda tutulur).
 * [confirmed]: şebeke mesajı kabul etti (+CMGS). 0.78 ve öncesinin kayıtlarında bilinmez; 0.75 gitmeyeni de kaydediyordu.
 */
data class SentSms(val host: String, val number: String, val timestamp: Long, val text: String, val confirmed: Boolean = false)

class SentSmsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sms_sent", Context.MODE_PRIVATE)

    fun load(host: String): List<SentSms> = all().filter { it.host == host }

    fun add(m: SentSms) = synchronized(LOCK) { save(all() + m) }

    fun remove(host: String, match: (SentSms) -> Boolean) =
        synchronized(LOCK) { save(all().filterNot { it.host == host && match(it) }) }

    private fun all(): List<SentSms> = try {
        val a = JSONArray(prefs.getString("list", "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            SentSms(o.getString("host"), o.getString("number"), o.getLong("ts"), o.getString("text"), o.optBoolean("ok"))
        }
    } catch (e: Exception) {
        emptyList()
    }

    private fun save(list: List<SentSms>) {
        val a = JSONArray()
        list.takeLast(300).forEach {
            a.put(JSONObject().put("host", it.host).put("number", it.number).put("ts", it.timestamp).put("text", it.text).put("ok", it.confirmed))
        }
        prefs.edit().putString("list", a.toString()).apply()
    }

    private companion object { val LOCK = Any() }
}

/** Sohbetteki tek balon: gelen ([received]) ya da gönderilen ([sent]). */
data class SmsBubble(val timestamp: Long, val text: String, val received: SmsMessage? = null, val sent: SentSms? = null)

/** Aynı numarayla olan mesajlar; [items] eskiden yeniye. */
data class SmsThread(val key: String, val sender: String, val items: List<SmsBubble>) {
    val last: SmsBubble get() = items.last()
    val indexes: List<Int> get() = items.flatMap { it.received?.indexes.orEmpty() }

    /** Sohbeti açılınca okunmuş sayılacak gelen mesajlar. */
    val receivedKeys: List<String> get() = items.mapNotNull { it.received?.let(SmsThreads::messageKey) }

    fun unread(read: Set<String>): Int = receivedKeys.count { it !in read }
}

object SmsThreads {
    /** Şu an ekranda açık olan sohbet; servis onun için bildirim göstermez. */
    @Volatile var openKey: String? = null

    /** SIM'deki tek mesajın kimliği (sıra numarası yeniden kullanıldığı için saatle birlikte). */
    fun messageKey(m: SmsMessage): String = "${m.sender}|${m.timestamp}|${m.indexes.joinToString(",")}"

    /** "0532…" ile "90532…" aynı kişidir. */
    fun key(sender: String): String = if (SmsText.isNumber(sender)) SmsText.number(sender) else sender.trim()

    fun build(inbox: List<SmsMessage>, sent: List<SentSms>): List<SmsThread> {
        val got = inbox.map { key(it.sender) to SmsBubble(it.timestamp, it.text, received = it) }
        val out = sent.map { key(it.number) to SmsBubble(it.timestamp, it.text, sent = it) }
        return (got + out).groupBy({ it.first }, { it.second }).map { (k, v) ->
            SmsThread(k, v.firstNotNullOfOrNull { it.received?.sender } ?: k, v.sortedBy { it.timestamp })
        }.sortedByDescending { it.last.timestamp }
    }

    /** "905321112233" → "+90 532 111 22 33"; diğerleri olduğu gibi. */
    fun title(sender: String): String {
        val n = key(sender)
        return if (n.length == 12 && n.startsWith("90") && n.all { it.isDigit() }) {
            "+90 ${n.substring(2, 5)} ${n.substring(5, 8)} ${n.substring(8, 10)} ${n.substring(10)}"
        } else {
            sender.ifBlank { "Bilinmeyen" }
        }
    }
}

/** Uzun SMS'in parçalarını birleştirir. */
object SmsParts {
    private const val WINDOW = 600L // aynı mesajın parçaları arasında en çok 10 dk

    class Row(val index: Int, val sender: String, val timestamp: Long, val text: String, val ref: Int, val part: Int, val total: Int)

    fun merge(rows: List<Row>): List<SmsMessage> {
        val out = mutableListOf<MutableList<Row>>()
        val knowsParts = rows.any { it.total > 0 }
        for (r in rows.sortedBy { it.index }) {
            val g = out.firstOrNull { g ->
                val f = g.first()
                when {
                    f.sender != r.sender || f.total != r.total -> false
                    r.total > 1 -> f.ref == r.ref && g.none { it.part == r.part } && kotlin.math.abs(f.timestamp - r.timestamp) <= WINDOW
                    // Araç parça bilgisini hiç vermiyorsa eski yöntem: aynı gönderen ve saniye tek mesajdır.
                    else -> !knowsParts && f.timestamp == r.timestamp
                }
            }
            if (g != null) g.add(r) else out.add(mutableListOf(r))
        }
        return out.map { g ->
            val s = if (g.first().total > 1) g.sortedBy { it.part } else g
            SmsMessage(s.map { it.index }, s.first().sender, g.minOf { it.timestamp }, s.joinToString("") { it.text }, g.size >= g.first().total)
        }.sortedByDescending { it.timestamp }
    }
}
