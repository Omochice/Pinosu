package io.github.omochice.pinosu.core.nip.nip55

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.net.toUri
import com.vitorpamplona.quartz.nip19Bech32.entities.NPub
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.omochice.pinosu.core.model.Pubkey
import javax.inject.Inject
import javax.inject.Singleton

/** Encapsulation of NIP-55 Intent communication */
@Singleton
class Nip55SignerClient
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
) {

  /**
   * Check if NIP-55 signer app is installed
   *
   * @return true if NIP-55 signer is installed, false otherwise
   */
  fun checkNip55SignerInstalled(): Boolean =
      try {
        context.packageManager.getPackageInfo(
            NIP55_SIGNER_PACKAGE_NAME,
            PackageManager.GET_ACTIVITIES,
        )
        true
      } catch (_: PackageManager.NameNotFoundException) {
        false
      } catch (e: SecurityException) {
        Log.w(TAG, "Security exception checking NIP-55 signer: ${e.message}")
        false
      }

  /**
   * Create Intent for NIP-55 public key retrieval request
   *
   * @return Constructed Intent
   */
  fun createPublicKeyIntent(): Intent {
    val intent = Intent(Intent.ACTION_VIEW, "$NOSTRSIGNER_SCHEME:".toUri())
    intent.`package` = NIP55_SIGNER_PACKAGE_NAME
    intent.putExtra("type", TYPE_GET_PUBLIC_KEY)
    intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return intent
  }

  /**
   * Handle ActivityResult response from NIP-55 signer
   *
   * @param resultCode ActivityResult's resultCode (RESULT_OK or RESULT_CANCELED)
   * @param data Intent data (containing result and rejected)
   * @return Success(Nip55Response) or Failure(Nip55Error)
   */
  fun handleNip55Response(resultCode: Int, data: Intent?): Result<Nip55Response> {
    val validatedData =
        validateNip55Intent(resultCode, data).getOrElse {
          return Result.failure(it)
        }

    val pubkey = validatedData.getStringExtra("result")
    if (pubkey.isNullOrEmpty()) {
      return Result.failure(Nip55Error.InvalidResponse("Result is null or empty"))
    }

    val npub = normalizeToNpub(pubkey)
    if (npub == null) {
      return Result.failure(
          Nip55Error.InvalidResponse(
              "Invalid pubkey format: must be Bech32-encoded (npub1...) or 64-character hex"
          )
      )
    }

    return Result.success(Nip55Response(npub, NIP55_SIGNER_PACKAGE_NAME))
  }

  /**
   * Normalize a pubkey returned by a NIP-55 signer to Bech32 form
   *
   * NIP-55 states that all pubkeys in the protocol are hex, and Amber 6.3.0 returns hex from
   * get_public_key, but older builds returned npub to package callers. Both encodings are accepted
   * so the app works across signer versions.
   *
   * @param pubkey Pubkey string as received from the signer
   * @return npub form of the pubkey, or null if it is neither an npub nor a 64-character hex string
   */
  private fun normalizeToNpub(pubkey: String): String? =
      when {
        Pubkey.isValidFormat(pubkey) -> pubkey
        HEX_PUBKEY_PATTERN.matches(pubkey) -> NPub.create(pubkey.lowercase())
        else -> null
      }

  /**
   * Mask sensitive pubkey for logging
   *
   * @param pubkey pubkey string to mask
   * @return Masked pubkey string (e.g., "abcd1234...wxyz7890")
   */
  fun maskPubkey(pubkey: String): String {
    if (pubkey.isEmpty()) {
      return pubkey
    }

    // Reason: masking result would be 19 characters (8+3+8), which increases information for
    // strings 16 chars or less
    if (pubkey.length <= UNMASKED_MAX_LENGTH) {
      return pubkey
    }

    val prefix = pubkey.take(MASK_VISIBLE_LENGTH)
    val suffix = pubkey.takeLast(MASK_VISIBLE_LENGTH)
    return "$prefix...$suffix"
  }

  /**
   * Create Intent for NIP-55 event signing request
   *
   * @param unsignedEventJson JSON string of the unsigned event
   * @return Constructed Intent for signing
   */
  fun createSignEventIntent(unsignedEventJson: String): Intent {
    val intent = Intent(Intent.ACTION_VIEW, "$NOSTRSIGNER_SCHEME:$unsignedEventJson".toUri())
    intent.`package` = NIP55_SIGNER_PACKAGE_NAME
    intent.putExtra("type", TYPE_SIGN_EVENT)
    intent.putExtra("returnType", RETURN_TYPE_EVENT)
    intent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return intent
  }

  /**
   * Handle ActivityResult response from NIP-55 signer for sign event
   *
   * @param resultCode ActivityResult's resultCode (RESULT_OK or RESULT_CANCELED)
   * @param data Intent data (containing signature)
   * @return Success(SignedEventResponse) or Failure(Nip55Error)
   */
  fun handleSignEventResponse(resultCode: Int, data: Intent?): Result<SignedEventResponse> {
    val validatedData =
        validateNip55Intent(resultCode, data).getOrElse {
          return Result.failure(it)
        }

    val signedEventJson = validatedData.getStringExtra("result")
    Log.d(TAG, "Sign event response: $signedEventJson")

    if (signedEventJson.isNullOrEmpty()) {
      return Result.failure(Nip55Error.InvalidResponse("Signed event result is null or empty"))
    }

    return Result.success(SignedEventResponse(signedEventJson))
  }

  /**
   * Validate common NIP-55 intent response fields
   *
   * Checks result code cancellation, null intent data, and explicit rejection flag.
   *
   * @param resultCode ActivityResult's resultCode
   * @param data Intent data from the signer
   * @return Success(Intent) with validated non-null Intent, or Failure(Nip55Error)
   */
  private fun validateNip55Intent(resultCode: Int, data: Intent?): Result<Intent> {
    if (resultCode == Activity.RESULT_CANCELED) {
      return Result.failure(Nip55Error.UserRejected)
    }

    val intent = data ?: return Result.failure(Nip55Error.InvalidResponse("Intent data is null"))

    val rejected = intent.getBooleanExtra("rejected", false)
    if (rejected) {
      return Result.failure(Nip55Error.UserRejected)
    }

    return Result.success(intent)
  }

  companion object {
    private const val TAG = "Nip55SignerClient"
    private const val UNMASKED_MAX_LENGTH = 16
    private const val MASK_VISIBLE_LENGTH = 8
    private val HEX_PUBKEY_PATTERN = Regex("[0-9a-fA-F]{64}")
    const val NIP55_SIGNER_PACKAGE_NAME = "com.greenart7c3.nostrsigner"
    const val NOSTRSIGNER_SCHEME = "nostrsigner"
    const val TYPE_GET_PUBLIC_KEY = "get_public_key"
    const val TYPE_SIGN_EVENT = "sign_event"
    const val RETURN_TYPE_EVENT = "event"
  }
}

/**
 * Response from NIP-55 signer for sign event request
 *
 * @property signedEventJson Signed event as JSON string (contains id and sig)
 */
data class SignedEventResponse(val signedEventJson: String)

/**
 * Response from NIP-55 signer
 *
 * @property pubkey User's public key, always Bech32-encoded (npub1...) regardless of the encoding
 *   the signer replied with
 * @property packageName NIP-55 signer app package name
 */
data class Nip55Response(val pubkey: String, val packageName: String)

/** NIP-55 signer communication errors */
sealed class Nip55Error : Exception() {
  /** NIP-55 signer app is not installed */
  data object NotInstalled : Nip55Error()

  /** User rejected operation in NIP-55 signer */
  data object UserRejected : Nip55Error()

  /** Response from NIP-55 signer timed out */
  data object Timeout : Nip55Error()

  /**
   * Response from NIP-55 signer was in invalid format
   *
   * @property message Error message
   */
  data class InvalidResponse(override val message: String) : Nip55Error()

  /**
   * Intent resolution failed
   *
   * @property message Error message
   */
  data class IntentResolutionError(override val message: String) : Nip55Error()
}
