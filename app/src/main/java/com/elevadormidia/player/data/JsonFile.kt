package com.elevadormidia.player.data

import android.util.AtomicFile
import android.util.Log
import androidx.core.util.readText
import androidx.core.util.writeText
import java.io.File
import java.io.FileNotFoundException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Um valor salvo em JSON. Uma queda de energia no meio da gravação não estraga o anterior. */
class JsonFile<T>(file: File, private val serializer: KSerializer<T>) {

    private val file = AtomicFile(file)

    /** O valor salvo, ou nulo se não houver nenhum ou se estiver ilegível. */
    fun read(): T? = try {
        Json.decodeFromString(serializer, file.readText())
    } catch (_: FileNotFoundException) {
        null
    } catch (e: SerializationException) {
        Log.w("JsonFile", "Arquivo ilegível, será substituído: ${file.baseFile.name}", e)
        null
    }

    fun write(value: T) = file.writeText(Json.encodeToString(serializer, value))

    fun delete() = file.delete()
}
