package at.b05.vela.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings

/** Ein HDMI-/Antennen-Eingang des Fernsehers. */
data class TvInput(val id: String, val label: String, val passthrough: Boolean)

enum class NetState { ETHERNET, WIFI, OFFLINE }

/** Systemfunktionen für die Statusleiste von Vela TV. */
object TvSystem {

    fun inputs(ctx: Context): List<TvInput> = runCatching {
        val tim = ctx.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager ?: return emptyList()
        // Nur echte Anschlüsse des Fernsehers (HDMI, AV, eingebauter Tuner vom Hersteller).
        // Streaming-Apps wie Pluto TV oder Joyn melden sich auch als „Eingang“ – die gehören nicht hierher.
        val hw = tim.tvInputList.filter { info ->
            val system = ((info.serviceInfo?.applicationInfo?.flags ?: 0) and ApplicationInfo.FLAG_SYSTEM) != 0
            system && (info.isPassthroughInput || info.type == TvInputInfo.TYPE_TUNER)
        }
        // Dongles (Chromecast & Co.) haben keine HDMI-Eingänge → gar keine Schaltfläche
        if (hw.none { it.isPassthroughInput }) return emptyList()
        hw.map { TvInput(it.id, it.loadLabel(ctx).toString(), it.isPassthroughInput) }
    }.getOrDefault(emptyList())

    fun openInput(ctx: Context, input: TvInput): Boolean = runCatching {
        // HDMI: direkt auf den Eingang; Antenne/Kabel: Live-TV-App mit den Sendern
        val uri = if (input.passthrough) TvContract.buildChannelUriForPassthroughInput(input.id)
        else TvContract.buildChannelsUriForInput(input.id)
        val i = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
        true
    }.getOrDefault(false)

    fun network(ctx: Context): NetState = runCatching {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return NetState.OFFLINE
        when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetState.ETHERNET
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetState.WIFI
            else -> NetState.OFFLINE
        }
    }.getOrDefault(NetState.OFFLINE)

    private fun start(ctx: Context, vararg actions: String): Boolean {
        for (a in actions) {
            if (runCatching { ctx.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return true
        }
        return false
    }

    fun openNetworkSettings(ctx: Context) = start(ctx, Settings.ACTION_WIFI_SETTINGS, Settings.ACTION_WIRELESS_SETTINGS, Settings.ACTION_SETTINGS)

    fun openSystemSettings(ctx: Context) = start(ctx, Settings.ACTION_SETTINGS)

    // ---------- Werbeblocker: AdGuard DNS über „Privates DNS“ (ohne VPN) ----------

    const val ADGUARD_DNS = "dns.adguard-dns.com"
    private const val MODE = "private_dns_mode"
    private const val SPEC = "private_dns_specifier"

    fun adblockOn(ctx: Context): Boolean = runCatching {
        val cr = ctx.contentResolver
        Settings.Global.getString(cr, MODE) == "hostname" && Settings.Global.getString(cr, SPEC) == ADGUARD_DNS
    }.getOrDefault(false)

    /**
     * Schaltet AdGuard DNS ein/aus. Braucht WRITE_SECURE_SETTINGS (erteilt „Vela Setup“, Schritt 3).
     * @return false, wenn die Berechtigung fehlt
     */
    fun setAdblock(ctx: Context, on: Boolean): Boolean = runCatching {
        val cr = ctx.contentResolver
        if (on) {
            Settings.Global.putString(cr, SPEC, ADGUARD_DNS)
            Settings.Global.putString(cr, MODE, "hostname")
        } else {
            Settings.Global.putString(cr, MODE, "opportunistic")
        }
        true
    }.getOrDefault(false)

    fun greeting(hour: Int): String = when (hour) {
        in 5..10 -> "GUTEN MORGEN"
        in 11..16 -> "GUTEN TAG"
        in 17..21 -> "GUTEN ABEND"
        else -> "GUTE NACHT"
    }
}
