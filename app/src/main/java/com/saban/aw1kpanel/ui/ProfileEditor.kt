package com.saban.aw1kpanel.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saban.aw1kpanel.R
import com.saban.aw1kpanel.data.LinkParser
import org.json.JSONObject

/** JSON metninde address / uuid / password değerlerini aynı uzunlukta • ile gösterir (metin değişmez). */
private val JsonSecretMask = VisualTransformation { text ->
    val src = text.text
    val out = StringBuilder(src)
    Regex("\"(address|uuid|password|pass)\"\\s*:\\s*\"([^\"]*)\"", RegexOption.IGNORE_CASE).findAll(src).forEach { m ->
        val g = m.groups[2] ?: return@forEach
        for (i in g.range) out.setCharAt(i, '•')
    }
    androidx.compose.ui.text.input.TransformedText(
        androidx.compose.ui.text.AnnotatedString(out.toString()),
        androidx.compose.ui.text.input.OffsetMapping.Identity,
    )
}

// ---- KediRay düğüm alanları -------------------------------------------------
// Adlar, seçenekler ve görünme koşulları LuCI panelindeki formla aynı (luci-app-kediray status.js FIELDS).

private enum class Kind { TEXT, CHIPS, LIST, SWITCH }
private typealias Form = Map<String, String>

private class Field(
    val key: String, val label: String, val group: Int, val kind: Kind = Kind.TEXT,
    val options: List<Pair<String, String>> = emptyList(), val hint: String? = null, val show: (Form) -> Boolean = { true },
)

private fun Form.proto() = this["protocol"].orEmpty()
private fun Form.net() = this["network"].orEmpty().ifEmpty { "tcp" }.let { if (it == "raw") "tcp" else it }
private fun Form.sec() = this["tls"].orEmpty().ifEmpty { "none" }
private val notSS: (Form) -> Boolean = { it.proto() != "shadowsocks" }
private val hasPath: (Form) -> Boolean = { notSS(it) && (it.net() in setOf("ws", "xhttp", "httpupgrade") || (it.net() == "tcp" && it["header_type"] == "http")) }
private val onTls: (Form) -> Boolean = { notSS(it) && it.sec() == "tls" }
private val onReality: (Form) -> Boolean = { notSS(it) && it.sec() == "reality" }
private fun same(vararg v: String) = v.map { it to it }

private val FIELDS = listOf(
    Field("remarks", "Ad", 0),
    Field("protocol", "Protokol", 0, Kind.CHIPS, listOf("vless" to "VLESS", "vmess" to "VMess", "trojan" to "Trojan", "shadowsocks" to "Shadowsocks")),
    Field("address", "Adres (IP ya da alan adı)", 0),
    Field("port", "Port", 0),
    Field("uuid", "UUID", 0) { it.proto() == "vless" || it.proto() == "vmess" },
    Field("password", "Parola", 0) { it.proto() == "trojan" || it.proto() == "shadowsocks" },
    Field(
        "method", "Şifreleme", 0, Kind.LIST,
        same("aes-128-gcm", "aes-256-gcm", "chacha20-poly1305", "chacha20-ietf-poly1305", "xchacha20-poly1305", "2022-blake3-aes-128-gcm", "2022-blake3-aes-256-gcm", "2022-blake3-chacha20-poly1305"),
    ) { it.proto() == "shadowsocks" },
    Field("flow", "Flow", 0, Kind.CHIPS, listOf("" to "Yok", "xtls-rprx-vision" to "xtls-rprx-vision")) { it.proto() == "vless" },
    Field("encryption", "Encryption", 0, hint = "Boş bırakılırsa \"none\" kullanılır.") { it.proto() == "vless" },
    Field("network", "Aktarım türü", 1, Kind.CHIPS, listOf("ws" to "WebSocket", "tcp" to "TCP", "grpc" to "gRPC", "xhttp" to "XHTTP", "httpupgrade" to "HTTPUpgrade"), show = notSS),
    Field("header_type", "TCP başlığı", 1, Kind.CHIPS, listOf("" to "Yok", "http" to "HTTP gizleme")) { notSS(it) && it.net() == "tcp" },
    Field("path", "Yol (path)", 1, show = hasPath),
    Field("host", "Host", 1, hint = "WebSocket / HTTP Host başlığı. Boş bırakılırsa gönderilmez.", show = hasPath),
    Field("service_name", "gRPC servis adı", 1) { notSS(it) && it.net() == "grpc" },
    Field("xhttp_mode", "XHTTP modu", 1, Kind.LIST, listOf("" to "Otomatik") + same("packet-up", "stream-up", "stream-one")) { notSS(it) && it.net() == "xhttp" },
    Field("tls", "Güvenlik türü", 2, Kind.CHIPS, listOf("none" to "Yok", "tls" to "TLS", "reality" to "REALITY"), show = notSS),
    Field("sni", "SNI", 2, hint = "TLS sunucu adı. Boş bırakılırsa gönderilmez.") { onTls(it) || onReality(it) },
    Field("fp", "Parmak izi (uTLS)", 2, Kind.LIST, listOf("" to "Yok") + same("chrome", "firefox", "safari", "ios", "android", "edge", "random", "randomized")) { onTls(it) || onReality(it) },
    Field("alpn", "ALPN", 2, show = onTls),
    Field("ech", "ECH anahtarı", 2, hint = "Abonelikten otomatik gelir.", show = onTls),
    Field("insecure", "Sertifikayı otomatik sabitle", 2, Kind.SWITCH, show = onTls),
    Field("pbk", "REALITY public key", 2, show = onReality),
    Field("sid", "REALITY short id", 2, show = onReality),
    Field("spx", "REALITY spiderX", 2, show = onReality),
)
private val GROUPS = listOf(
    Triple("Sunucu", "Ad, adres ve kimlik", R.drawable.ic_modem),
    Triple("Aktarım", "Sunucuya nasıl bağlanılacağı", R.drawable.ic_nav_network),
    Triple("Güvenlik", "TLS ve sertifika", R.drawable.ic_nav_band),
)
private val SECRET = setOf("address", "uuid", "password", "pass")

/** Düz alanlar: anahtar -> metin. Tür bilgisi kaydederken özgün JSON'dan korunur. */
private fun toForm(json: String): Pair<JSONObject, Map<String, String>>? = try {
    val o = JSONObject(json)
    val m = linkedMapOf<String, String>()
    o.keys().forEach { k ->
        val v = o.get(k)
        if (v is String || v is Number || v is Boolean) m[k] = v.toString()
    }
    o to m
} catch (e: Exception) {
    null
}

private fun toJson(base: JSONObject, form: Map<String, String>): String {
    val out = JSONObject(base.toString())
    form.forEach { (k, v) ->
        val old = base.opt(k)
        val value: Any = when (old) {
            is Int -> v.trim().toIntOrNull() ?: v
            is Long -> v.trim().toLongOrNull() ?: v
            is Double -> v.trim().toDoubleOrNull() ?: v
            is Boolean -> v.trim().lowercase().let { if (it == "true") true else if (it == "false") false else v }
            else -> v
        }
        out.put(k, value)
    }
    return out.toString(2)
}

/** Kaydı engelleyen eksikler (modemdeki denetimle aynı kurallar): alan -> ileti. */
private fun kediErrors(f: Form): Map<String, String> = buildMap {
    if (f["address"].isNullOrBlank()) put("address", "Adres boş")
    if ((f["port"]?.trim()?.toIntOrNull() ?: 0) !in 1..65535) put("port", "1-65535 arası bir sayı olmalı")
    if (f.proto() in setOf("vless", "vmess") && f["uuid"].isNullOrBlank()) put("uuid", "UUID boş")
    if (f.proto() in setOf("trojan", "shadowsocks") && f["password"].isNullOrBlank()) put("password", "Parola boş")
    if (f.proto() == "shadowsocks" && f["method"].isNullOrBlank()) put("method", "Şifreleme yöntemi seç")
    if (f.proto() == "vless" && !f["flow"].isNullOrEmpty() && f.net() != "tcp") put("flow", "Vision yalnızca TCP aktarımıyla çalışır")
}

@Composable
internal fun ProfileEditor(
    initial: ProfileEditorState,
    saving: Boolean,
    saveError: String?,
    onSave: (String) -> Unit,
    onClose: () -> Unit,
) {
    val kedi = initial.kind == "kediray"
    var tab by remember { mutableStateOf(0) }
    var jsonText by remember { mutableStateOf(initial.json) }
    var error by remember { mutableStateOf<String?>(null) }
    var link by remember { mutableStateOf("") }
    var linkOpen by remember { mutableStateOf(initial.id == null) }
    var hideJson by remember { mutableStateOf(true) }
    var shown by remember { mutableStateOf(setOf<String>()) }
    var tried by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }

    var base by remember { mutableStateOf(toForm(initial.json)?.first ?: JSONObject()) }
    var form by remember { mutableStateOf(toForm(initial.json)?.second ?: emptyMap()) }
    // Okunan hâl: hangi alanların baştan görünür olduğunu bilmek için.
    var loaded by remember { mutableStateOf(form) }
    val rawNode = kedi && !form["raw"].isNullOrEmpty()
    val structured = kedi && !rawNode

    fun set(k: String, v: String) { form = LinkedHashMap(form).also { it[k] = v } }

    /** Seçim değişince gizlenen alanlar boşaltılır (ör. TCP'ye geçince path); baştan gizli olanlara dokunulmaz. */
    fun formJson(): String {
        if (!structured) return toJson(base, form)
        val out = LinkedHashMap(form)
        FIELDS.forEach { if (!it.show(form) && it.show(loaded) && it.key in out) out[it.key] = "" }
        return toJson(base, out)
    }

    fun switchTo(t: Int) {
        if (t == tab) return
        if (t == 1) {
            jsonText = formJson()
        } else {
            val parsed = toForm(jsonText)
            if (parsed == null) { error = "JSON geçersiz, önce düzelt"; return }
            base = parsed.first; form = parsed.second; loaded = form
        }
        error = null
        tab = t
    }

    val errors = if (structured && tab == 0) kediErrors(form) else emptyMap()
    val dirty = if (tab == 0) form != toForm(initial.json)?.second else jsonText != initial.json

    EditorFrame(
        title = when {
            kedi -> if (initial.id == null) "Yeni sunucu" else "Sunucuyu düzenle"
            else -> if (initial.id == null) "Yeni profil" else "Profili düzenle"
        },
        subtitle = (form["remarks"] ?: form["name"]).orEmpty().ifEmpty { if (kedi) "KediRay" else "" },
        saveLabel = "Kaydet", saveEnabled = dirty || initial.id == null, saving = saving, savingLabel = "Kaydediliyor…",
        error = error ?: (if (tried && errors.isNotEmpty()) "Kırmızı alanları düzelt" else saveError),
        onSave = {
            tried = true
            if (errors.isEmpty()) {
                val out = if (tab == 0) formJson() else jsonText
                if (toForm(out) == null) error = "JSON geçersiz" else { error = null; onSave(out) }
            }
        },
        onClose = { if (dirty) discard = true else onClose() },
    ) {
        // Linkten doldur
        SectionCard {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { linkOpen = !linkOpen },
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                IconTile(R.drawable.ic_link)
                Spacer(Modifier.size(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Linkten doldur", style = MaterialTheme.typography.titleMedium)
                    Text("vless, vmess, trojan, ss", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(painterResource(R.drawable.ic_chevron), if (linkOpen) "Kapat" else "Aç", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp).rotate(if (linkOpen) 90f else 0f))
            }
            if (linkOpen) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    link, { link = it }, placeholder = { Text("Linki buraya yapıştır", maxLines = 1) }, singleLine = true,
                    shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    enabled = link.isNotBlank(),
                    onClick = {
                        val parsed = LinkParser.parse(link)
                        val p = if (kedi) parsed?.let { LinkParser.toKedi(it) } else parsed
                        if (p == null) {
                            error = "Link tanınamadı"
                        } else {
                            if (!kedi) initial.id?.let { p.put("id", it) }   // profil kimliği korunur
                            jsonText = p.toString(2)
                            toForm(jsonText)?.let { base = it.first; form = it.second; loaded = it.second }
                            link = ""
                            linkOpen = false
                            error = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) { Text("Alanları doldur") }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KToggle("Alanlar", tab == 0, { switchTo(0) }, modifier = Modifier.weight(1f))
            KToggle("JSON", tab == 1, { switchTo(1) }, modifier = Modifier.weight(1f))
        }

        if (tab == 1) {
            SectionCard {
                KSwitchRow("Gizli değerleri gizle", "Adres, UUID ve parola", hideJson, { hideJson = it })
                Spacer(Modifier.height(8.dp))
                CodeField(jsonText, { jsonText = it }, hideJson)
            }
        } else if (structured) {
            GROUPS.forEachIndexed { g, (title, desc, icon) ->
                val fields = FIELDS.filter { it.group == g && it.show(form) }
                if (fields.isNotEmpty()) SectionCard {
                    KHeader(title, desc, icon = icon)
                    fields.forEach { f ->
                        Spacer(Modifier.height(14.dp))
                        FieldInput(f, form, errors[f.key].takeIf { tried }, f.key in shown, { shown = if (f.key in shown) shown - f.key else shown + f.key }) { set(f.key, it) }
                    }
                }
            }
            // Formda yeri olmayan ama dolu alanlar kaybolmasın, görünsün.
            val known = FIELDS.associateBy { it.key }
            val rest = form.keys.filter { k ->
                k != "enabled" && k != "sub" && known[k].let { f -> f == null || (!f.show(form) && !f.show(loaded) && !loaded[k].isNullOrEmpty()) }
            }
            if (rest.isNotEmpty()) SectionCard {
                KHeader("Diğer alanlar", "Seçili türde kullanılmayabilir", icon = R.drawable.ic_nav_settings)
                rest.forEach { k ->
                    Spacer(Modifier.height(14.dp))
                    FieldInput(Field(k, known[k]?.label ?: k, 3), form, null, k in shown, { shown = if (k in shown) shown - k else shown + k }) { set(k, it) }
                }
            }
        } else if (rawNode) {
            SectionCard {
                KHeader("Sunucu", "Bu sunucu hazır JSON ile eklenmiş", icon = R.drawable.ic_modem)
                Spacer(Modifier.height(14.dp))
                FieldInput(FIELDS.first(), form, null, true, {}) { set("remarks", it) }
                Spacer(Modifier.height(6.dp))
                KSwitchRow("Gizli değerleri gizle", "Adres, UUID ve parola", hideJson, { hideJson = it })
                Spacer(Modifier.height(8.dp))
                CodeField(form["raw"].orEmpty(), { set("raw", it) }, hideJson)
            }
        } else {
            SectionCard {
                KHeader("Profil", "İç içe alanlar JSON sekmesinde", icon = R.drawable.ic_modem)
                form.keys.toList().filter { it != "id" }.forEach { k ->
                    Spacer(Modifier.height(14.dp))
                    FieldInput(Field(k, k, 0), form, null, k in shown, { shown = if (k in shown) shown - k else shown + k }) { set(k, it) }
                }
            }
        }
    }
    if (discard) DiscardDialog(onDiscard = { discard = false; onClose() }, onKeep = { discard = false })
}

@Composable
private fun CodeField(value: String, onChange: (String) -> Unit, hide: Boolean) = OutlinedTextField(
    value, onChange,
    visualTransformation = if (hide) JsonSecretMask else VisualTransformation.None,
    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 13.sp),
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
)

@Composable
private fun FieldInput(f: Field, form: Form, err: String?, visible: Boolean, onReveal: () -> Unit, onChange: (String) -> Unit) {
    val v = form[f.key].orEmpty()
    val note = err ?: f.hint
    when (f.kind) {
        Kind.SWITCH -> KSwitchRow(f.label, f.hint, v == "1", { onChange(if (it) "1" else "0") })
        Kind.CHIPS, Kind.LIST -> {
            val cur = when (f.key) { "network" -> form.net(); "tls" -> form.sec(); "xhttp_mode" -> if (v == "auto") "" else v; else -> v }
            val all = if (f.options.any { it.first == cur } || cur.isEmpty()) f.options else f.options + (cur to cur)
            Column {
                if (f.kind == Kind.CHIPS) {
                    FieldLabel(f.label)
                    Choices(all, cur, onChange)
                } else {
                    SelectField(f.label, all, cur, err != null, onChange)
                }
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = if (err != null) Bad else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
            }
        }
        Kind.TEXT -> {
            val secret = f.key.lowercase() in SECRET
            OutlinedTextField(
                v, onChange, label = { Text(f.label, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, isError = err != null,
                supportingText = note?.let { { Text(it) } },
                visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = when { f.key == "port" -> KeyboardType.Number; secret -> KeyboardType.Password; else -> KeyboardType.Text },
                    autoCorrectEnabled = f.key == "remarks",
                ),
                trailingIcon = if (secret) ({ TextButton(onClick = onReveal) { Text(if (visible) "Gizle" else "Göster") } }) else null,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/** Uzun seçenek listeleri: dokununca altında açılan seçim kutusu. */
@Composable
private fun SelectField(label: String, options: List<Pair<String, String>>, value: String, isError: Boolean, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            options.firstOrNull { it.first == value }?.second.orEmpty().ifEmpty { "Seç" }, {}, readOnly = true, singleLine = true, isError = isError,
            label = { Text(label) }, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
            trailingIcon = { Icon(painterResource(R.drawable.ic_chevron), null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp).rotate(if (open) 270f else 90f)) },
        )
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(16.dp)).clickable(onClickLabel = label) { open = !open })
    }
    if (open) {
        Spacer(Modifier.height(10.dp))
        Choices(options, value) { onPick(it); open = false }
    }
}
