package com.elevadormidia.player.data.plays

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.elevadormidia.player.data.api.HourPlays
import com.elevadormidia.player.data.api.MediaPlays
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** Total de exibições por mídia e hora, guardado até o servidor confirmar o recebimento. */
class PlayStore(context: Context) : SQLiteOpenHelper(context, "plays.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE plays (
                hour TEXT NOT NULL,
                media_id INTEGER NOT NULL,
                plays INTEGER NOT NULL DEFAULT 0,
                seconds INTEGER NOT NULL DEFAULT 0,
                PRIMARY KEY (hour, media_id)
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun record(mediaId: Long, seconds: Int, finishedAt: LocalDateTime) {
        val db = writableDatabase
        val hour = hourOf(finishedAt)
        db.beginTransaction()
        try {
            val key = ContentValues().apply {
                put("hour", hour)
                put("media_id", mediaId)
            }
            db.insertWithOnConflict("plays", null, key, SQLiteDatabase.CONFLICT_IGNORE)
            db.execSQL(
                "UPDATE plays SET plays = plays + 1, seconds = seconds + ? " +
                    "WHERE hour = ? AND media_id = ?",
                arrayOf<Any>(seconds, hour, mediaId)
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    /** As [limit] horas mais antigas já encerradas em [now]. A hora atual ainda está somando. */
    fun closedHours(now: LocalDateTime, limit: Int): List<HourPlays> {
        val byHour = LinkedHashMap<String, MutableList<MediaPlays>>()
        readableDatabase.rawQuery(
            """
            SELECT hour, media_id, plays, seconds FROM plays
            WHERE hour IN (SELECT DISTINCT hour FROM plays WHERE hour < ? ORDER BY hour LIMIT $limit)
            ORDER BY hour
            """.trimIndent(),
            arrayOf(hourOf(now))
        ).use { row ->
            while (row.moveToNext()) {
                byHour.getOrPut(row.getString(0)) { mutableListOf() }
                    .add(MediaPlays(row.getLong(1), row.getInt(2), row.getInt(3)))
            }
        }
        return byHour.map { (hour, items) -> HourPlays(hour, items) }
    }

    fun delete(hours: List<HourPlays>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            hours.forEach { db.delete("plays", "hour = ?", arrayOf(it.hour)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun clear() {
        writableDatabase.delete("plays", null, null)
    }

    private fun hourOf(time: LocalDateTime): String =
        time.truncatedTo(ChronoUnit.HOURS).format(DateTimeFormatter.ISO_LOCAL_DATE_TIME)
}
