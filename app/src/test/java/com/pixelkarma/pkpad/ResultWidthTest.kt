package com.pixelkarma.pkpad

import org.junit.Assert.assertEquals
import org.junit.Test

class ResultWidthTest {
    @Test fun followsDividerAcrossScreenSizes() {
        assertEquals(44f,dragResults(34f,-32f,320),.001f)
        assertEquals(24f,dragResults(34f,60f,600),.001f)
    }

    @Test fun staysWithinLimits() {
        assertEquals(15f,dragResults(34f,800f,320),.001f)
        assertEquals(55f,dragResults(34f,-800f,320),.001f)
    }
}
