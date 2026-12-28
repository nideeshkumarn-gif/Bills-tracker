package com.billstracker.app.model

import org.junit.Assert.assertEquals
import org.junit.Test

class IconLibraryTest {
    @Test fun everyIconAppearsOnce() {
        val all = IconLibrary.groups.flatMap { it.second }
        assertEquals(emptyList<String>(), all.groupBy { it }.filter { it.value.size > 1 }.keys.toList())
        assertEquals(emptyList<String>(), all.filter { it.isBlank() })
        assertEquals("suggestions can be found again in the full list", emptySet<String>(),
            (IconLibrary.suggestions(false) + IconLibrary.suggestions(true)).toSet() - all.toSet())
    }
}
