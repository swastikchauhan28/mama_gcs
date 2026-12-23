package com.mamadrones.gcs.data.transport.bluetooth

import org.junit.Assert.*
import org.junit.Test

class T12PeerSelectionTest {
    @Test fun knownNamesOnlyAreOfferedWithoutAddresses() {
        assertEquals(listOf("t12_131", "T12_485"),
            eligibleT12Names(listOf("other remote", "T12_485", "t12_131", null)))
    }

    @Test fun duplicateAllowedNamesAreAmbiguousEvenWhenCaseDiffers() {
        try {
            eligibleT12Names(listOf("T12_485", "t12_485"))
            fail("Duplicate bonds with the same visible name must fail closed")
        } catch (expected: IllegalStateException) {
            assertEquals("Ambiguous T12 pairing", expected.message)
        }
    }
}
