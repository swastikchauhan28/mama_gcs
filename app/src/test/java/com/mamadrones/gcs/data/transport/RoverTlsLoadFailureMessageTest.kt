package com.mamadrones.gcs.data.transport

import java.io.IOException
import java.security.cert.CertificateExpiredException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RoverTlsLoadFailureMessageTest {
    @Test fun knownCertificateFailuresGiveActionableLocalHints() {
        assertEquals("The client key does not match the client certificate. Select the matching mama_gcs files.",
            roverTlsLoadFailureMessage(IllegalArgumentException("Client key does not match certificate")))
        assertEquals("A selected certificate has expired. Request renewed rover certificates.",
            roverTlsLoadFailureMessage(CertificateExpiredException()))
    }

    @Test fun providerExceptionsNeverExposePrivateValues() {
        val privateValue = "content://private-provider/secret-document?token=example"
        val known = roverTlsLoadFailureMessage(IOException(privateValue))
        val unknown = roverTlsLoadFailureMessage(IllegalStateException(privateValue))
        assertFalse(known.contains(privateValue))
        assertFalse(unknown.contains(privateValue))
    }
}
