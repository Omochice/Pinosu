package io.github.omochice.pinosu

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Resolve a string resource using the target app context.
 *
 * Ensures test assertions match the displayed text regardless of device locale.
 */
fun getTestString(@StringRes resId: Int): String =
    InstrumentationRegistry.getInstrumentation().targetContext.getString(resId)

/**
 * Resolve a plurals resource for a quantity using the target app context.
 *
 * The quantity is also the format argument, as it is in the app's count messages.
 */
fun getTestQuantityString(@PluralsRes resId: Int, quantity: Int): String =
    InstrumentationRegistry.getInstrumentation()
        .targetContext
        .resources
        .getQuantityString(resId, quantity, quantity)
