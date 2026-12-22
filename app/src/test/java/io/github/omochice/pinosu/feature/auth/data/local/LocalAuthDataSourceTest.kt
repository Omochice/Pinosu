package io.github.omochice.pinosu.feature.auth.data.local

import androidx.datastore.core.DataStore
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.core.relay.RelayConfig
import io.github.omochice.pinosu.feature.auth.domain.model.LoginMode
import io.github.omochice.pinosu.feature.auth.domain.model.User
import io.github.omochice.pinosu.feature.auth.domain.model.error.StorageError
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest

/**
 * Unit tests for [LocalAuthDataSource]
 *
 * Tests relay list caching functionality including save, retrieve, and clear operations. Uses mock
 * DataStore to test data operations without encryption.
 */
class LocalAuthDataSourceTest {

  private lateinit var localAuthDataSource: LocalAuthDataSource
  private lateinit var testDataStore: DataStore<AuthData>
  private lateinit var dataFlow: MutableStateFlow<AuthData>
  private val user = User(Pubkey.parse("npub1" + "a".repeat(59))!!)

  @BeforeTest
  fun setup() {
    dataFlow = MutableStateFlow(AuthData.DEFAULT)

    testDataStore = mockk {
      every { data } returns dataFlow
      coEvery { updateData(any()) } coAnswers
          {
            val transform = firstArg<suspend (AuthData) -> AuthData>()
            val newValue = transform(dataFlow.value)
            dataFlow.value = newValue
            newValue
          }
    }

    val productionDataStore = mockk<DataStore<AuthData>>()
    localAuthDataSource =
        LocalAuthDataSource(
            productionDataStore,
            Clock.fixed(Instant.ofEpochMilli(NOW_MILLIS), ZoneOffset.UTC),
        )
    localAuthDataSource.setTestDataStore(testDataStore)
  }

  @Test
  fun `saveAndGetRelayList round trip should preserve data`() = runTest {
    val relays =
        listOf(
            RelayConfig(url = "wss://relay1.example.com", isReadRelay = true, isWriteRelay = true),
            RelayConfig(url = "wss://relay2.example.com", isReadRelay = true, isWriteRelay = false),
        )

    localAuthDataSource.saveRelayList(relays)
    val result = localAuthDataSource.getRelayList()

    assertNotNull(result, "Expected relay_list to be retrieved")
    assertEquals(2, result.size)
    assertEquals("wss://relay1.example.com", result[0].url)
    assertEquals(true, result[0].isReadRelay)
    assertEquals(true, result[0].isWriteRelay)
    assertEquals("wss://relay2.example.com", result[1].url)
    assertEquals(true, result[1].isReadRelay)
    assertEquals(false, result[1].isWriteRelay)
  }

  @Test
  fun `getRelayList when saved should return relays`() = runTest {
    val relays =
        listOf(
            RelayConfig(url = "wss://relay1.example.com", isReadRelay = true, isWriteRelay = true),
            RelayConfig(url = "wss://relay2.example.com", isReadRelay = true, isWriteRelay = false),
        )
    dataFlow.value = AuthData(relayList = relays)

    val result = localAuthDataSource.getRelayList()

    assertEquals(2, result?.size)
    assertEquals("wss://relay1.example.com", result?.get(0)?.url)
    assertEquals(true, result?.get(0)?.isReadRelay)
    assertEquals(true, result?.get(0)?.isWriteRelay)
    assertEquals("wss://relay2.example.com", result?.get(1)?.url)
    assertEquals(true, result?.get(1)?.isReadRelay)
    assertEquals(false, result?.get(1)?.isWriteRelay)
  }

  @Test
  fun `getRelayList when not set should return null`() = runTest {
    val result = localAuthDataSource.getRelayList()

    assertNull(result, "Should return null when relay list is not set")
  }

  @Test
  fun `clearLoginState should clear relay list`() = runTest {
    dataFlow.value =
        AuthData(
            relayList = listOf(RelayConfig(url = "test", isReadRelay = true, isWriteRelay = true))
        )

    localAuthDataSource.clearLoginState()

    assertNull(dataFlow.value.relayList, "relay_list should be cleared")
  }

  @Test
  fun `saveUser with ReadOnly loginMode should persist read_only`() = runTest {
    localAuthDataSource.saveUser(user, LoginMode.ReadOnly)

    assertEquals(LoginMode.ReadOnly, dataFlow.value.loginMode)
  }

  @Test
  fun `saveUser with Nip55Signer loginMode should persist nip55_signer`() = runTest {
    localAuthDataSource.saveUser(user, LoginMode.Nip55Signer)

    assertEquals(LoginMode.Nip55Signer, dataFlow.value.loginMode)
  }

  @Test
  fun `saveUser stamps createdAt and lastAccessed with the clock time in epoch milliseconds`() =
      runTest {
        localAuthDataSource.saveUser(user, LoginMode.Nip55Signer)

        assertEquals(NOW_MILLIS, dataFlow.value.createdAt)
        assertEquals(NOW_MILLIS, dataFlow.value.lastAccessed)
      }

  @Test
  fun `getLoginMode should return stored login mode`() = runTest {
    dataFlow.value = AuthData(userPubkey = "npub1test", loginMode = LoginMode.ReadOnly)

    val result = localAuthDataSource.getLoginMode()

    assertEquals(LoginMode.ReadOnly, result)
  }

  @Test
  fun `getLoginMode when default should return Nip55Signer`() = runTest {
    dataFlow.value = AuthData(userPubkey = "npub1test")

    val result = localAuthDataSource.getLoginMode()

    assertEquals(LoginMode.Nip55Signer, result)
  }

  @Test
  fun `getUser propagates cancellation instead of reporting no user`() = runTest {
    every { testDataStore.data } returns flow { throw CancellationException("cancelled") }

    assertFailsWith<CancellationException> { localAuthDataSource.getUser() }
  }

  @Test
  fun `getLoginMode propagates cancellation instead of reporting the default mode`() = runTest {
    every { testDataStore.data } returns flow { throw CancellationException("cancelled") }

    assertFailsWith<CancellationException> { localAuthDataSource.getLoginMode() }
  }

  @Test
  fun `getRelayList propagates cancellation instead of reporting no relay list`() = runTest {
    every { testDataStore.data } returns flow { throw CancellationException("cancelled") }

    assertFailsWith<CancellationException> { localAuthDataSource.getRelayList() }
  }

  @Test
  fun `saveUser propagates cancellation instead of reporting a write error`() = runTest {
    coEvery { testDataStore.updateData(any()) } throws CancellationException("cancelled")

    assertFailsWith<CancellationException> {
      localAuthDataSource.saveUser(user, LoginMode.Nip55Signer)
    }
  }

  @Test
  fun `getUser reports no user when the store is in an illegal state`() = runTest {
    every { testDataStore.data } returns flow { throw IllegalStateException("two stores") }

    assertNull(localAuthDataSource.getUser())
  }

  @Test
  fun `saveRelayList reports a storage failure as a write error`() = runTest {
    coEvery { testDataStore.updateData(any()) } throws IOException("disk full")

    val error =
        assertFailsWith<StorageError.WriteError> { localAuthDataSource.saveRelayList(emptyList()) }

    assertEquals("Failed to save relay list: disk full", error.message)
  }

  @Test
  fun `clearLoginState reports an illegal store state as a write error`() = runTest {
    coEvery { testDataStore.updateData(any()) } throws IllegalStateException("two stores")

    val error = assertFailsWith<StorageError.WriteError> { localAuthDataSource.clearLoginState() }

    assertEquals("Failed to clear login state: two stores", error.message)
  }

  private companion object {
    const val NOW_MILLIS = 1_700_000_000_123L
  }
}
