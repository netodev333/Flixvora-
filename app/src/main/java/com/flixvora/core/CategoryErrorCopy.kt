package com.flixvora.core

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * The category grid used to blame the user's network for every empty result, including the case
 * where the server answered with an empty list. The copy now follows the actual failure.
 */
object CategoryErrorCopy {

    fun message(category: String, failure: Throwable?): String = when (classify(failure)) {
        Reason.NETWORK ->
            "Could not load \$category — the request did not reach the catalogue. Check your connection and retry."
        Reason.EMPTY ->
            "No \$category titles are available right now. Try another tab, or retry in a moment."
    }

    fun classify(failure: Throwable?): Reason {
        if (failure == null) return Reason.EMPTY
        var cause: Throwable? = failure
        while (cause != null) {
            if (cause is UnknownHostException || cause is SocketTimeoutException || cause is IOException) {
                return Reason.NETWORK
            }
            cause = cause.cause
        }
        return Reason.EMPTY
    }

    enum class Reason { NETWORK, EMPTY }
}