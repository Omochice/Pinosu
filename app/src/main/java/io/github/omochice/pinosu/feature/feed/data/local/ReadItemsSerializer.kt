package io.github.omochice.pinosu.feature.feed.data.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** DataStore serializer storing [ReadItems] as JSON */
object ReadItemsSerializer : Serializer<ReadItems> {

  override val defaultValue: ReadItems = ReadItems()

  override suspend fun readFrom(input: InputStream): ReadItems =
      try {
        Json.decodeFromString<ReadItems>(input.readBytes().decodeToString())
      } catch (e: SerializationException) {
        throw CorruptionException("Failed to deserialize stored read items", e)
      }

  override suspend fun writeTo(t: ReadItems, output: OutputStream) {
    output.write(Json.encodeToString(t).encodeToByteArray())
  }
}
