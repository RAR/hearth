package com.rar.hearth.update

import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** The config page's one-line reason for a failed APK download. */
internal fun describeDownloadFailure(error: Throwable): String = "download failed: " + when (error) {
    // Kiosks are often firewalled off from the WAN, where these two are the whole story.
    is SocketTimeoutException -> "timed out -- check this device can reach the internet"
    is UnknownHostException -> "could not look up the server -- check this device can reach the internet"
    else -> listOfNotNull(error.javaClass.simpleName, error.message).joinToString(": ")
}
