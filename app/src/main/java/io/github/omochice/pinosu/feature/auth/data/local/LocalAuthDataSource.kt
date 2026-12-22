package io.github.omochice.pinosu.feature.auth.data.local

import android.util.Log
import androidx.datastore.core.DataStore
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.core.relay.RelayConfig
import io.github.omochice.pinosu.feature.auth.domain.model.LoginMode
import io.github.omochice.pinosu.feature.auth.domain.model.User
import io.github.omochice.pinosu.feature.auth.domain.model.error.StorageError
import java.io.IOException
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/**
 * Local authentication data data source
 *
 * Uses DataStore with Tink AEAD encryption to securely store and retrieve user's public keys. Data
 * is encrypted using AES256-GCM before being written to disk.
 *
 * @param dataStore Store holding the login session
 * @param clock Clock giving the timestamps a saved login is stamped with
 */
@Singleton
class LocalAuthDataSource
@Inject
constructor(
    private val dataStore: DataStore<AuthData>,
    private val clock: Clock,
) {

  private var testDataStore: DataStore<AuthData>? = null

  private val activeDataStore: DataStore<AuthData>
    get() = testDataStore ?: dataStore

  /** For testing only - sets DataStore before first access */
  internal fun setTestDataStore(dataStore: DataStore<AuthData>) {
    testDataStore = dataStore
  }

  /**
   * Save user information
   *
   * @param user User to save
   * @param loginMode How the user authenticated
   * @throws StorageError.WriteError when save fails
   */
  suspend fun saveUser(
      user: User,
      loginMode: io.github.omochice.pinosu.feature.auth.domain.model.LoginMode,
  ) {
    val currentTime = clock.millis()
    updateOrFail("Failed to save user") { current ->
      current.copy(
          userPubkey = user.pubkey.npub,
          createdAt = currentTime,
          lastAccessed = currentTime,
          relayList = current.relayList,
          loginMode = loginMode,
      )
    }
  }

  /**
   * Retrieve stored login mode
   *
   * @return Stored login mode
   */
  suspend fun getLoginMode(): io.github.omochice.pinosu.feature.auth.domain.model.LoginMode =
      storageResult {
            activeDataStore.data.first().loginMode
          }
          .getOrElse { e ->
            Log.w(TAG, "Failed to read login mode: ${e.message}")
            LoginMode.Nip55Signer
          }

  /**
   * Retrieve saved user information
   *
   * @return Saved user, null if not exists or invalid
   */
  suspend fun getUser(): User? =
      storageResult {
            val data = activeDataStore.data.first()
            data.userPubkey?.let { Pubkey.parse(it) }?.let { User(it) }
          }
          .getOrElse { e ->
            Log.w(TAG, "Failed to read user data: ${e.message}")
            null
          }

  /**
   * Save relay list
   *
   * @param relays List of relay configurations to save
   * @throws StorageError.WriteError when save fails
   */
  suspend fun saveRelayList(relays: List<RelayConfig>) {
    updateOrFail("Failed to save relay list") { current -> current.copy(relayList = relays) }
  }

  /**
   * Retrieve saved relay list
   *
   * @return Saved relay list, null if not exists
   */
  suspend fun getRelayList(): List<RelayConfig>? =
      storageResult {
            activeDataStore.data.first().relayList
          }
          .getOrElse { e ->
            Log.w(TAG, "Failed to read relay list: ${e.message}")
            null
          }

  /**
   * Clear login state
   *
   * @throws StorageError.WriteError when clear fails
   */
  suspend fun clearLoginState() {
    updateOrFail("Failed to clear login state") { AuthData.DEFAULT }
  }

  private suspend fun updateOrFail(
      failureMessage: String,
      transform: suspend (AuthData) -> AuthData,
  ) {
    storageResult { activeDataStore.updateData(transform) }
        .onFailure { e -> throw StorageError.WriteError("$failureMessage: ${e.message}", e) }
  }

  private suspend fun <T> storageResult(access: suspend () -> T): Result<T> =
      try {
        Result.success(access())
      } catch (e: CancellationException) {
        throw e
      } catch (e: IOException) {
        Result.failure(e)
      } catch (e: IllegalStateException) {
        Result.failure(e)
      }

  companion object {
    private const val TAG = "LocalAuthDataSource"
  }
}
