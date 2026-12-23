package com.elevadormidia.player

import android.app.Application
import android.content.Context
import com.elevadormidia.player.data.InfoRepository
import com.elevadormidia.player.data.PlaylistRepository
import com.elevadormidia.player.data.ServerClock
import com.elevadormidia.player.data.api.PlayerApi
import com.elevadormidia.player.data.media.MediaCache
import com.elevadormidia.player.data.plays.PlayStore
import com.elevadormidia.player.data.settings.SettingsStore
import java.io.File
import okhttp3.OkHttpClient

class AppContainer(context: Context) {
    val settingsStore = SettingsStore(context)
    val clock = ServerClock(settingsStore)
    val api = PlayerApi(OkHttpClient(), settingsStore.deviceUuid)
    val repository = PlaylistRepository(
        api = api,
        cache = MediaCache(File(context.filesDir, "media"), api::download),
        plays = PlayStore(context),
        clock = clock,
        playlistFile = File(context.filesDir, "playlist.json")
    )
    val infoRepository = InfoRepository(api, File(context.filesDir, "info.json"))
}

class ElevadorMidiaApp : Application() {
    val container by lazy { AppContainer(this) }
}
