package ru.sguardo.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

@Serializable
data class Subject(val name: String, val color: String)

@Serializable
data class LessonExtra(val subject: String = "", val who: String = "")

/** Локальные настройки телефона: тема, первый запуск, переключатели и то, чего нет в API (предметы, класс без учеников). */
class Prefs(context: Context, private val memory: Boolean = false) {
    private val sp = context.getSharedPreferences(if (memory) "sg_demo" else "sg", Context.MODE_PRIVATE)

    val theme = MutableStateFlow(sp.getString("theme", "system") ?: "system")
    /** обои чата: school, plain, mint, lilac, peach, sky, night или custom (своё фото) */
    val chatWall = MutableStateFlow(sp.getString("chatWall", "dawn") ?: "dawn")
    val chatWallVer = MutableStateFlow(0)
    val chatTheme = MutableStateFlow(sp.getString("chatTheme", "classic") ?: "classic")
    val bubbleRadius = MutableStateFlow(sp.getInt("bubbleRadius", 18))
    val textScale = MutableStateFlow(sp.getFloat("textScale", 1f))
    val animations = MutableStateFlow(sp.getBoolean("animations", true))
    /** «Функции для репетиторов» (классы, группы, предметы): null — не выбирали, тогда решаем по данным */
    val tutor = MutableStateFlow(if (sp.contains("tutor")) sp.getBoolean("tutor", true) else null)
    val onboarded = MutableStateFlow(sp.getBoolean("onboarded", false))
    val namesFromBook = MutableStateFlow(sp.getBoolean("book", true))
    val notifyMessages = MutableStateFlow(sp.getBoolean("n1", true))
    val notifyReminders = MutableStateFlow(sp.getBoolean("n2", true))
    val extraClasses = MutableStateFlow(sp.getStringSet("classes", emptySet())!!.toList().sorted())
    val extraGroups = MutableStateFlow(sp.getStringSet("groups", emptySet())!!.toList().sorted())
    val subjects = MutableStateFlow(
        sp.getString("subjects", null)?.let { runCatching { JsonCfg.decodeFromString(ListSerializer(Subject.serializer()), it) }.getOrNull() }
            ?: listOf(Subject("Математика", "#86C7A6"), Subject("Физика", "#9CC3D3"), Subject("Пробное занятие", "#E2C06A"), Subject("Консультация", "#E9A37E"))
    )
    val lessonExtra = MutableStateFlow(
        sp.getString("lessonExtra", null)?.let { runCatching { JsonCfg.decodeFromString(MapSerializer(String.serializer(), LessonExtra.serializer()), it) }.getOrNull() } ?: emptyMap()
    )
    val readNotifs = MutableStateFlow(sp.getStringSet("readNotifs", emptySet())!!.toSet())
    var fcmToken: String?
        get() = sp.getString("fcm", null)
        set(v) { sp.edit().putString("fcm", v).apply() }

    fun setTheme(v: String) { theme.value = v; sp.edit().putString("theme", v).apply() }
    fun setChatWall(v: String) { chatWall.value = v; sp.edit().putString("chatWall", v).apply() }
    fun bumpChatWall() { chatWallVer.value++ }
    fun setChatTheme(v: String) { chatTheme.value = v; sp.edit().putString("chatTheme", v).apply() }
    fun setBubbleRadius(v: Int) { bubbleRadius.value = v; sp.edit().putInt("bubbleRadius", v).apply() }
    fun setTextScale(v: Float) { textScale.value = v; sp.edit().putFloat("textScale", v).apply() }
    fun setAnimations(v: Boolean) { animations.value = v; sp.edit().putBoolean("animations", v).apply() }
    fun setTutor(v: Boolean) { tutor.value = v; sp.edit().putBoolean("tutor", v).apply() }
    /** согласие отправлять текст переписки в ИИ-сервисы перевода: null — не спрашивали */
    val aiConsent = MutableStateFlow(if (sp.contains("aiConsent")) sp.getBoolean("aiConsent", false) else null)
    fun setAiConsent(v: Boolean) { aiConsent.value = v; sp.edit().putBoolean("aiConsent", v).apply() }
    /** переводить исходящие на язык клиента (переключатель «RU → TR» над полем ввода) */
    val translateOut = MutableStateFlow(sp.getBoolean("translateOut", true))
    fun setTranslateOut(v: Boolean) { translateOut.value = v; sp.edit().putBoolean("translateOut", v).apply() }
    fun setOnboarded(v: Boolean) { onboarded.value = v; sp.edit().putBoolean("onboarded", v).apply() }
    fun setNamesFromBook(v: Boolean) { namesFromBook.value = v; sp.edit().putBoolean("book", v).apply() }
    fun setNotifyMessages(v: Boolean) { notifyMessages.value = v; sp.edit().putBoolean("n1", v).apply() }
    fun setNotifyReminders(v: Boolean) { notifyReminders.value = v; sp.edit().putBoolean("n2", v).apply() }
    fun setExtraClasses(v: List<String>) { extraClasses.value = v; sp.edit().putStringSet("classes", v.toSet()).apply() }
    fun setExtraGroups(v: List<String>) { extraGroups.value = v; sp.edit().putStringSet("groups", v.toSet()).apply() }
    fun setSubjects(v: List<Subject>) { subjects.value = v; sp.edit().putString("subjects", JsonCfg.encodeToString(ListSerializer(Subject.serializer()), v)).apply() }
    fun setLessonExtra(id: String, e: LessonExtra?) {
        val m = lessonExtra.value.toMutableMap(); if (e == null) m.remove(id) else m[id] = e
        lessonExtra.value = m
        sp.edit().putString("lessonExtra", JsonCfg.encodeToString(MapSerializer(String.serializer(), LessonExtra.serializer()), m)).apply()
    }
    fun markNotifsRead(ids: Collection<String>) {
        val s = (readNotifs.value + ids).toList().takeLast(400).toSet()
        readNotifs.value = s; sp.edit().putStringSet("readNotifs", s).apply()
    }
    fun clearAccountData() {
        sp.edit().remove("lessonExtra").remove("readNotifs").remove("classes").remove("fcm").apply()
        lessonExtra.value = emptyMap(); readNotifs.value = emptySet(); extraClasses.value = emptyList(); extraGroups.value = emptyList()
    }
}

/** Телефонная книга: имя по номеру (WhatsApp и MAX присылают только номер). */
class PhoneBook(private val context: Context) {
    private val cache = HashMap<String, String?>()
    val version = MutableStateFlow(0)
    var demo: Map<String, String>? = null

    fun granted(): Boolean = demo != null ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun digits(phone: String) = phone.filter { it.isDigit() }.let { if (it.length == 11 && it.startsWith("8")) "7" + it.drop(1) else it }

    fun nameFor(phone: String?): String? {
        if (phone.isNullOrBlank() || !granted()) return null
        val key = digits(phone)
        if (key.length < 6) return null
        demo?.let { return it[key] }
        return cache.getOrPut(key) {
            try {
                val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(phone))
                context.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            } catch (_: Exception) { null }
        }
    }

    fun refresh() { cache.clear(); version.value++ }

    /** Контакты телефона с номерами для «Новое сообщение»: по имени или цифрам номера, не больше limit. */
    fun search(q: String, limit: Int = 40): List<Pair<String, String>> {
        demo?.let { d -> return d.entries.map { it.value to "+${it.key}" }.filter { q.isBlank() || it.first.contains(q, true) || it.second.contains(q) }.take(limit) }
        if (!granted()) return emptyList()
        return try {
            val dq = q.filter { it.isDigit() }
            val (sel, args) = when {
                q.isBlank() -> null to null
                dq.length >= 3 && dq.length == q.filter { !it.isWhitespace() && it != '+' && it != '-' && it != '(' && it != ')' }.length -> "${ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER} LIKE ? OR ${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?" to arrayOf("%$dq%", "%$dq%")
                else -> "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?" to arrayOf("%$q%")
            }
            val out = LinkedHashMap<String, Pair<String, String>>()
            context.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), sel, args, "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC")?.use { c ->
                while (c.moveToNext() && out.size < limit) {
                    val name = c.getString(0) ?: continue; val num = c.getString(1) ?: continue
                    val key = digits(num); if (key.length >= 8) out.putIfAbsent(key, name to num)
                }
            }
            out.values.toList()
        } catch (_: Exception) { emptyList() }
    }
}
