package dev.nothingwidgets.app.dot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DotFontTest {

    @Test
    fun everyGlyphIsExactlyFiveColumnsBySevenRows() {
        DotFont.supportedChars.forEach { ch ->
            val rows = DotFont.rows(ch)
            assertEquals("'$ch' must have 7 rows", DotFont.ROWS, rows.size)
            rows.forEach { row ->
                assertEquals("'$ch' row '$row' must have 5 columns", DotFont.COLS, row.length)
                assertTrue("'$ch' row '$row' must be binary", row.all { it == '0' || it == '1' })
            }
        }
    }

    @Test
    fun digitsAndPunctuationAreAvailable() {
        "0123456789:%,-./".forEach { assertTrue("missing '$it'", DotFont.supports(it)) }
    }

    @Test
    fun unknownCharactersFallBackToQuestionMark() {
        assertEquals(DotFont.rows('?'), DotFont.rows('☀'))
    }

    @Test
    fun columnsCountOneBlankColumnBetweenGlyphs() {
        assertEquals(0, DotMatrix.columns(""))
        assertEquals(5, DotMatrix.columns("7"))
        assertEquals(11, DotMatrix.columns("02"))
        assertEquals(23, DotMatrix.columns("2:30"))
    }

    @Test
    fun gridUsesTheWidestLineAndOneBlankRowBetweenLines() {
        assertEquals(11 to 15, DotMatrix.grid(listOf("02", "30")))
        assertEquals(23 to 15, DotMatrix.grid(listOf("2:30", "PM")))
    }

    @Test
    fun forEachDotEmitsExactlyTheOnBits() {
        var dots = 0
        DotMatrix.forEachDot(listOf("1"), 10f) { _, _, _ -> dots++ }
        val ones = DotFont.rows('1').sumOf { row -> row.count { it == '1' } }
        assertEquals(ones, dots)
    }

    @Test
    fun aspectRatioMatchesTheGrid() {
        assertEquals(11f / 7f, DotMatrix.aspect(listOf("02")), 0.0001f)
        assertEquals(1f, DotMatrix.aspect(emptyList()), 0.0001f)
    }
}
