package com.paperly.app.feature.library

import com.paperly.app.data.phone.PhoneFolder
import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneFolderNameTest {
    @Test
    fun `shows the last part of the path`() {
        assertEquals("5th semester", PhoneFolder("u", "Files of Hasan/IOM/5th semester").shortName())
    }

    @Test
    fun `a single name stays as it is`() {
        assertEquals("Download", PhoneFolder("u", "Download").shortName())
    }

    @Test
    fun `a trailing slash is ignored`() {
        assertEquals("IOM", PhoneFolder("u", "Hasan/IOM/").shortName())
    }
}
