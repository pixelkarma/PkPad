package com.pixelkarma.pkpad

import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

class PaletteTest {
    @Test fun syntaxIsReadableOnBothRowBackgrounds() {
        for (palette in Palette.entries) with(palette) {
            for (row in listOf(background, active)) {
                for (color in listOf(ink, number, variable, operator, constant, currency, unit, function, boolean)) {
                    val a = color.luminance() + .05f
                    val b = row.luminance() + .05f
                    assertTrue("$title $color on $row", maxOf(a, b) / minOf(a, b) >= 4.5f)
                }
            }
        }
    }
}
