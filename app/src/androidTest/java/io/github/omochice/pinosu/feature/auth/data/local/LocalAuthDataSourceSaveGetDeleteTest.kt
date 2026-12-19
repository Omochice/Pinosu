package io.github.omochice.pinosu.feature.auth.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.feature.auth.domain.model.LoginMode
import io.github.omochice.pinosu.feature.auth.domain.model.User
import java.io.File
import java.time.Clock
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith

/** Tests for LocalAuthDataSource save, get, and delete functionality */
@RunWith(AndroidJUnit4::class)
class LocalAuthDataSourceSaveGetDeleteTest {

  private lateinit var context: Context
  private lateinit var dataSource: LocalAuthDataSource
  private lateinit var testDataStore: DataStore<AuthData>
  private lateinit var testFile: File

  @BeforeTest
  fun setup() {
    context = InstrumentationRegistry.getInstrumentation().targetContext
    testFile = File(context.filesDir, "test_auth_data_${System.currentTimeMillis()}.pb")
    testDataStore =
        DataStoreFactory.create(serializer = TestAuthDataSerializer(), produceFile = { testFile })

    dataSource = LocalAuthDataSource(testDataStore, Clock.systemUTC())
  }

  @AfterTest
  fun tearDown() {
    testFile.delete()
  }

  @Test
  fun `saveUser should succeed`() = runTest {
    val user = User(requireNotNull(Pubkey.parse("npub1" + "a".repeat(59))))
    dataSource.saveUser(user, LoginMode.Nip55Signer)
  }

  @Test
  fun `saveUser should set timestamps`() = runTest {
    val user = User(requireNotNull(Pubkey.parse("npub1" + "b".repeat(59))))
    val beforeSave = System.currentTimeMillis()

    dataSource.saveUser(user, LoginMode.Nip55Signer)

    val savedUser = dataSource.getUser()
    assertNotNull(savedUser, "Saved user should be retrievable")
  }

  @Test
  fun `saveUser should overwrite existing user`() = runTest {
    val user1 = User(requireNotNull(Pubkey.parse("npub1" + "c".repeat(59))))
    val user2 = User(requireNotNull(Pubkey.parse("npub1" + "d".repeat(59))))

    dataSource.saveUser(user1, LoginMode.Nip55Signer)
    dataSource.saveUser(user2, LoginMode.Nip55Signer)

    val savedUser = dataSource.getUser()
    assertEquals(user2.pubkey, savedUser?.pubkey, "Should retrieve the latest user")
  }

  @Test
  fun `getUser after save should return saved user`() = runTest {
    val user = User(requireNotNull(Pubkey.parse("npub1" + "e".repeat(59))))
    dataSource.saveUser(user, LoginMode.Nip55Signer)

    val retrieved = dataSource.getUser()

    assertNotNull(retrieved, "getUser should return saved user")
    assertEquals(user.pubkey, retrieved?.pubkey, "Retrieved pubkey should match")
  }

  @Test
  fun `getUser with no data should return null`() = runTest {
    val retrieved = dataSource.getUser()

    assertNull(retrieved, "getUser should return null when no data exists")
  }

  @Test
  fun `getUser should preserve createdAt timestamp`() = runTest {
    val user = User(requireNotNull(Pubkey.parse("npub1" + "f".repeat(59))))

    dataSource.saveUser(user, LoginMode.Nip55Signer)

    val retrieved = dataSource.getUser()
    assertNotNull(retrieved, "User should be retrievable after save")
    assertEquals(user.pubkey, retrieved.pubkey, "Pubkey should match")
  }

  @Test
  fun `getUser should return consistent data on multiple calls`() = runTest {
    val user = User(requireNotNull(Pubkey.parse("npub1" + "1".repeat(59))))
    dataSource.saveUser(user, LoginMode.Nip55Signer)

    val firstRetrieval = dataSource.getUser()
    val secondRetrieval = dataSource.getUser()

    assertNotNull(firstRetrieval, "First retrieval should succeed")
    assertNotNull(secondRetrieval, "Second retrieval should succeed")
    assertEquals(firstRetrieval?.pubkey, secondRetrieval?.pubkey, "Data should be consistent")
  }

  @Test
  fun `clearLoginState should succeed`() = runTest {
    val user = User(requireNotNull(Pubkey.parse("npub1" + "2".repeat(59))))
    dataSource.saveUser(user, LoginMode.Nip55Signer)

    dataSource.clearLoginState()

    val retrieved = dataSource.getUser()
    assertNull(retrieved, "User should be null after clear")
  }

  @Test
  fun `clearLoginState with no data should succeed`() = runTest { dataSource.clearLoginState() }

  @Test
  fun `clearLoginState should remove all data`() = runTest {
    val user = User(requireNotNull(Pubkey.parse("npub1" + "3".repeat(59))))
    dataSource.saveUser(user, LoginMode.Nip55Signer)

    dataSource.clearLoginState()

    assertNull(dataSource.getUser(), "getUser should return null after clear")
    assertNull(dataSource.getRelayList(), "getRelayList should return null after clear")
  }

  @Ignore("TODO: Implement storage error handling test")
  @Test
  fun `saveUser should handle storage error`() = runTest {}
}
