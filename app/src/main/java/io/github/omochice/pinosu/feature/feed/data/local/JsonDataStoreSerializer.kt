package io.github.omochice.pinosu.feature.feed.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * DataStore serializer storing a value as JSON
 *
 * @param T Value the store keeps
 * @param serializer Serializer turning the value into JSON and back
 * @param description What the store keeps, named in the error of a file that cannot be read
 * @property defaultValue Value of a store that was never written
 */
class JsonDataStoreSerializer<T>(
    private val serializer: KSerializer<T>,
    private val description: String,
    override val defaultValue: T,
) : Serializer<T> {

  /** @throws CorruptionException when the stored bytes are not the JSON of a [T] */
  override suspend fun readFrom(input: InputStream): T =
      try {
        Json.decodeFromString(serializer, input.readBytes().decodeToString())
      } catch (e: SerializationException) {
        throw CorruptionException("Failed to deserialize stored $description", e)
      }

  override suspend fun writeTo(t: T, output: OutputStream) {
    output.write(Json.encodeToString(serializer, t).encodeToByteArray())
  }
}
