package ru.sguardo.app

import androidx.test.core.app.ApplicationProvider
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ru.sguardo.app.data.Api
import ru.sguardo.app.data.Relay
import java.net.Proxy
import java.net.URI

/** Прокси по кнопке: выбор пути и живой запрос через сервер в Москве (ответ 401 без входа — значит, дошли до Sguardo). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestApp::class)
class RelayTest {
    private val api = Api(ApplicationProvider.getApplicationContext())
    private fun path(u: String) = api.relay.select(URI(u)).first().type()
    private fun code() = api.client.newCall(Request.Builder().url("https://sguardo.ru/api/state/").build()).execute().use { it.code }

    @Test fun onlySguardoGoesThroughProxy() {
        api.relay.set(true)
        assertEquals(Proxy.Type.HTTP, path("https://sguardo.ru/api/state/"))
        assertEquals(Proxy.Type.DIRECT, path("https://example.com/"))
        api.relay.set(false)
        assertEquals(Proxy.Type.DIRECT, path("https://sguardo.ru/api/state/"))
        api.relay.set(true)
        assertTrue("выбор запоминается", Relay(ApplicationProvider.getApplicationContext()).on)
    }

    @Test fun liveRequest() {
        api.relay.set(false); assertEquals(401, code())
        api.relay.set(true); api.reconnect(); assertEquals(401, code())
        api.relay.set(false); api.reconnect(); assertEquals(401, code())
    }
}
