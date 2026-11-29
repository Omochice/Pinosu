package io.github.omochice.pinosu.feature.feed.domain.model.error

/**
 * A change to the read items could not be written to the device
 *
 * @param cause Why the device did not store it
 */
class ReadItemsNotStoredException(cause: Throwable) :
    Exception("The read items could not be stored", cause)
