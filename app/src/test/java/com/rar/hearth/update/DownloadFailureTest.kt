package com.rar.hearth.update

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DownloadFailureTest {

    @Test
    fun unreachableHostsPointAtTheDevicesInternetAccess() {
        assertEquals(
            "download failed: timed out -- check this device can reach the internet",
            describeDownloadFailure(SocketTimeoutException("failed to connect")),
        )
        assertEquals(
            "download failed: could not look up the server -- check this device can reach the internet",
            describeDownloadFailure(UnknownHostException("github.com")),
        )
    }

    @Test
    fun otherErrorsKeepTheirTypeAndMessage() {
        assertEquals(
            "download failed: IOException: No space left on device",
            describeDownloadFailure(IOException("No space left on device")),
        )
        assertEquals("download failed: IOException", describeDownloadFailure(IOException()))
    }
}
