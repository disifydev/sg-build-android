package ru.sguardo.app.data

import android.content.Context
import android.telephony.TelephonyManager

/**
 * Оплата подписки картой в приложении есть только для России (свой платёжный провайдер, как на сайте).
 * Страна берётся по SIM-карте, а без SIM по сети оператора. Язык телефона и часовой пояс не считаются:
 * человек с русским языком в Грузии оплату не увидит. В остальных странах в приложении нет ни оплаты, ни ссылки на неё.
 */
object Region {
    fun isRussia(ctx: Context): Boolean {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return false
        val sim = runCatching { tm.simCountryIso }.getOrNull().orEmpty().trim().lowercase()
        if (sim.isNotEmpty()) return sim == "ru"
        val net = runCatching { if (tm.phoneType == TelephonyManager.PHONE_TYPE_CDMA) "" else tm.networkCountryIso }.getOrNull().orEmpty().trim().lowercase()
        return net == "ru"
    }
}
