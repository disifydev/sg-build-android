package ru.sguardo.app.data

import android.content.Context
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/**
 * Прокси: связь с sguardo.ru идёт через сервер в Москве, когда прямая рвётся. Включается кнопкой (Настройки, вход, ошибка).
 * Прокси видит только зашифрованный поток (CONNECT) и соединяет лишь с sguardo.ru:443; куки и сертификат прежние.
 * Все запросы, картинки, видео и голосовые ходят через OkHttp, поэтому хватает выбора прокси здесь.
 */
class Relay(context: Context) : ProxySelector() {
    private val sp = context.getSharedPreferences("sg", Context.MODE_PRIVATE)
    @Volatile var on: Boolean = sp.getBoolean("relayOn", false); private set

    fun set(v: Boolean) { on = v; sp.edit().putBoolean("relayOn", v).apply() }

    override fun select(uri: URI?): List<Proxy> =
        if (on && uri?.scheme == "https" && uri.host == "sguardo.ru") listOf(Proxy(Proxy.Type.HTTP, InetSocketAddress.createUnresolved(HOST, PORT)))
        else getDefault()?.select(uri) ?: listOf(Proxy.NO_PROXY)

    override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {}

    companion object {
        const val HOST = "api.ksuhelp.com"
        const val PORT = 8443
        /** ошибки связи, при которых прокси может помочь */
        val HINTS = listOf("Сервер долго не отвечает", "Сеть недоступна")
        const val CANCELED = "Отменено"
    }
}
