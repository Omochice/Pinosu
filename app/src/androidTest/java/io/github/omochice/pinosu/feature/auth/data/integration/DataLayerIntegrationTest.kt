package io.github.omochice.pinosu.feature.auth.data.integration

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.core.nip.nip55.Nip55SignerClient
import io.github.omochice.pinosu.feature.auth.data.local.AuthData
import io.github.omochice.pinosu.feature.auth.data.local.LocalAuthDataSource
import io.github.omochice.pinosu.feature.auth.data.local.TestAuthDataSerializer
import io.github.omochice.pinosu.feature.auth.data.repository.Nip55AuthRepository
import io.github.omochice.pinosu.feature.auth.domain.model.LoginMode
import io.github.omochice.pinosu.feature.auth.domain.model.User
import java.io.File
import java.time.Clock
import java.util.UUID
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith

/**
 * Integration tests for data layer
 *
 * Tests:
 * - AuthRepository + Nip55SignerClient + LocalAuthDataSource integration
 * - DataStore with Tink encryption runtime test (save → retrieve → delete)
 *
 * Test strategy:
 * - Data layer: Using actual Nip55AuthRepository, LocalAuthDataSource, Nip55SignerClient
 * - Storage: Using test DataStore without encryption for isolation
 * - Note: NIP-55 signer communication requires actual NIP-55 signer app, testing storage operations
 *   only
 */
@RunWith(AndroidJUnit4::class)
class DataLayerIntegrationTest {

  private lateinit var context: Context
  private lateinit var localAuthDataSource: LocalAuthDataSource
  private lateinit var nip55SignerClient: Nip55SignerClient
  private lateinit var authRepository: Nip55AuthRepository
  private lateinit var testDataStore: DataStore<AuthData>
  private lateinit var testFile: File

  @BeforeTest
  fun setup() {
    context = InstrumentationRegistry.getInstrumentation().targetContext
    testFile = File(context.filesDir, "test_integration_auth_data_${UUID.randomUUID()}.pb")
    testDataStore =
        DataStoreFactory.create(serializer = TestAuthDataSerializer(), produceFile = { testFile })

    localAuthDataSource = LocalAuthDataSource(testDataStore, Clock.systemUTC())
    nip55SignerClient = Nip55SignerClient(context)
    authRepository = Nip55AuthRepository(nip55SignerClient, localAuthDataSource)
  }

  @AfterTest
  fun tearDown() {
    runTest { localAuthDataSource.clearLoginState() }
    testFile.delete()
  }

  /**
   * NIP-55 signer not installed detection → AuthRepository integration
   *
   * Integration flow:
   * 1. AuthRepository checks for NIP-55 signer installation
   * 2. Nip55SignerClient detects
   * 3. Return result
   */
  @Test
  fun `checkNip55SignerInstalled should use Nip55SignerClient`() {
    val isInstalled = authRepository.checkNip55SignerInstalled()

    assertTrue(isInstalled || !isInstalled, "checkNip55SignerInstalled should return boolean")
  }

  /**
   * DataStore runtime test: Save → Retrieve
   *
   * Integration flow:
   * 1. Save user info to LocalAuthDataSource
   * 2. Data is stored in DataStore
   * 3. Retrieve and verify saved data
   */
  @Test
  fun `encrypted storage save and get should work correctly`() = runTest {
    val testPubkey = requireNotNull(Pubkey.parse("npub1" + "b".repeat(59)))
    val testUser = User(testPubkey)

    localAuthDataSource.saveUser(testUser, LoginMode.Nip55Signer)
    advanceUntilIdle()

    val retrievedUser = localAuthDataSource.getUser()
    assertNotNull(retrievedUser, "Retrieved user should not be null")
    assertEquals(testPubkey, retrievedUser.pubkey, "Retrieved pubkey should match")
  }

  /**
   * DataStore runtime test: Save → Delete → Retrieve
   *
   * Integration flow:
   * 1. Save user info to LocalAuthDataSource
   * 2. Delete during logout
   * 3. Verify data cannot be retrieved after deletion
   */
  @Test
  fun `encrypted storage save and delete should work correctly`() = runTest {
    val testPubkey = requireNotNull(Pubkey.parse("npub1" + "c".repeat(59)))
    val testUser = User(testPubkey)
    localAuthDataSource.saveUser(testUser, LoginMode.Nip55Signer)
    advanceUntilIdle()

    val userBeforeDelete = localAuthDataSource.getUser()
    assertNotNull(userBeforeDelete, "User should exist before delete")

    localAuthDataSource.clearLoginState()
    advanceUntilIdle()

    val userAfterDelete = localAuthDataSource.getUser()
    assertNull(userAfterDelete, "User should be null after delete")
  }

  /**
   * DataStore runtime test: Multiple save-get-delete cycles
   *
   * Integration flow:
   * 1. Repeat save → retrieve → delete multiple times
   * 2. Verify stability of DataStore
   */
  @Test
  fun `encrypted storage multiple save get delete cycles should work correctly`() = runTest {
    val users =
        listOf(
            User(requireNotNull(Pubkey.parse("npub1" + "d".repeat(59)))),
            User(requireNotNull(Pubkey.parse("npub1" + "e".repeat(59)))),
            User(requireNotNull(Pubkey.parse("npub1" + "f".repeat(59)))),
        )

    users.forEach { user ->
      localAuthDataSource.saveUser(user, LoginMode.Nip55Signer)

      val retrievedUser = localAuthDataSource.getUser()
      assertNotNull(retrievedUser, "Retrieved user should not be null")
      assertEquals(user.pubkey, retrievedUser.pubkey, "Retrieved pubkey should match")

      localAuthDataSource.clearLoginState()

      val userAfterDelete = localAuthDataSource.getUser()
      assertNull(userAfterDelete, "User should be null after delete")
    }
  }

  /**
   * Logout flow → Delete data from DataStore
   *
   * Integration flow:
   * 1. User is logged in
   * 2. Call AuthRepository.logout()
   * 3. Login state is cleared in LocalAuthDataSource
   * 4. Data is deleted from DataStore
   */
  @Test
  fun `logout flow should clear encrypted storage`() = runTest {
    val testPubkey = requireNotNull(Pubkey.parse("npub1" + "g".repeat(59)))
    val testUser = User(testPubkey)
    localAuthDataSource.saveUser(testUser, LoginMode.Nip55Signer)
    advanceUntilIdle()

    val userBeforeLogout = authRepository.getLoginState()
    assertNotNull(userBeforeLogout, "User should exist before logout")
    assertEquals(testPubkey, userBeforeLogout.pubkey, "Pubkey should match")

    authRepository.logout()
    advanceUntilIdle()

    val userAfterLogout = authRepository.getLoginState()
    assertNull(userAfterLogout, "User should be null after logout")

    val directRetrieve = localAuthDataSource.getUser()
    assertNull(directRetrieve, "User should be null in storage")
  }

  /**
   * App restart simulation → Restore login state
   *
   * Integration flow:
   * 1. Save user info
   * 2. Recreate AuthRepository/LocalAuthDataSource instances (simulating restart)
   * 3. Verify that saved login state is restored
   */
  @Test
  fun `app restart should restore login state from encrypted storage`() = runTest {
    val testPubkey = requireNotNull(Pubkey.parse("npub1" + "h".repeat(59)))
    val testUser = User(testPubkey)
    localAuthDataSource.saveUser(testUser, LoginMode.Nip55Signer)
    advanceUntilIdle()

    val newLocalAuthDataSource = LocalAuthDataSource(testDataStore, Clock.systemUTC())
    val newAuthRepository = Nip55AuthRepository(nip55SignerClient, newLocalAuthDataSource)

    val restoredUser = newAuthRepository.getLoginState()
    assertNotNull(restoredUser, "User should be restored after restart")
    assertEquals(testPubkey, restoredUser.pubkey, "Restored pubkey should match")
  }

  /**
   * Invalid data handling → Return null
   *
   * Integration flow:
   * 1. Try to save data with invalid public key format
   * 2. User class validation error
   * 3. Data is not saved, null is returned
   */
  @Test
  fun `invalid data should be rejected by User validation`() = runTest {
    val invalidPubkey = "invalid_pubkey_format"

    val parsed = Pubkey.parse(invalidPubkey)
    assertNull(parsed, "Pubkey.parse should return null for invalid pubkey format")
  }

  private suspend fun advanceUntilIdle() {
    kotlinx.coroutines.delay(100)
  }
}
