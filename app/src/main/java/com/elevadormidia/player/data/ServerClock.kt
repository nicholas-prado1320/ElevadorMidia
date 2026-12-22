package com.elevadormidia.player.data

import com.elevadormidia.player.data.settings.SettingsStore
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Hora de Brasília segundo o servidor. O relógio do aparelho pode estar errado, então só a
 * diferença entre os dois é usada. A diferença fica salva para valer também sem internet.
 */
class ServerClock(
    private val settingsStore: SettingsStore,
    private val deviceTimeMs: () -> Long = System::currentTimeMillis
) {
    fun update(serverTime: LocalDateTime) {
        settingsStore.clockOffsetMs =
            serverTime.toInstant(ZoneOffset.UTC).toEpochMilli() - deviceTimeMs()
    }

    fun now(): LocalDateTime {
        val deviceTime = Instant.ofEpochMilli(deviceTimeMs())
        val offset = settingsStore.clockOffsetMs
            ?: return LocalDateTime.ofInstant(deviceTime, ZoneId.of("America/Sao_Paulo"))
        return LocalDateTime.ofInstant(deviceTime.plusMillis(offset), ZoneOffset.UTC)
    }
}
