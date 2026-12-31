// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * D-716: the letters page beside full width, i.e. with a number block, and split into halves where the form says so.
 */
object WideKeyLayout {
    
    /**
     * A key with its horizontal place.
     *
     * @property key the key
     * @property left the left edge in dp
     * @property width the width in dp
     */
    data class PlacedKey(val key: Key, val left: Float, val width: Float)
    
    /** The keys beside the suggestion bar, above the number block. */
    val ABOVE_BLOCK: List<Key> = ":-/".map { blockKey(it) }
    
    /** The number block, one line per row of letters. The digits keep the long press of the number row. */
    private val BLOCK: List<List<Key>> =
        listOf("123", "456", "789").map { row -> row.map { KeyboardLayout.numberKey(it).copy(idSuffix = Key.BLOCK_SUFFIX) } } +
            listOf(listOf(
                blockKey('.', KeyboardLayout.PERIOD_ALTERNATIVES),
                KeyboardLayout.numberKey('0').copy(idSuffix = Key.BLOCK_SUFFIX),
                blockKey(',', KeyboardLayout.COMMA_ALTERNATIVES)
            ))
    
    /** The letters each row has left of the split. What follows them, an apostrophe included, goes to the right. */
    private val LEFT_HALVES: Map<LayoutKind, List<String>> = mapOf(
        LayoutKind.LATIN_QWERTZ to listOf("qwert", "asdfg", "yxcv"),
        LayoutKind.LATIN_QWERTY to listOf("qwert", "asdfg", "zxcv"),
        LayoutKind.LATIN_AZERTY to listOf("azert", "qsdfg", "wxcv"),
        LayoutKind.LATIN_AZERBAIJANI to listOf("püşudb", "gısarn", "çfvtk"),
        LayoutKind.GREEK to listOf("ςερτυ", "ασδφγ", "ζχψω"),
        LayoutKind.SERBIAN_CYRILLIC to listOf("љњертз", "асдфг", "џцвб"),
        LayoutKind.RUSSIAN_CYRILLIC to listOf("йцукен", "фывап", "ячсми"),
        LayoutKind.UKRAINIAN_CYRILLIC to listOf("йцукен", "фівап", "ґячсм")
    )
    
    /** The width of half a bottom row, in weights. It is the same for every layout, however many letters the rows above have. */
    private const val BOTTOM_ROW_UNITS = 5f
    
    /** The least weight of the space bar. */
    private const val MIN_SPACE_WEIGHT = 1.5f
    
    private fun blockKey(char: Char, alternatives: List<String> = emptyList()): Key {
        return Key(label = char.toString(), code = KeyCode.CHAR, char = char, alternatives = alternatives, idSuffix = Key.BLOCK_SUFFIX)
    }
    
    /**
     * Adds the keys of the wide forms to the letters page.
     *
     * @param rows the three rows of letters and the bottom row
     * @param form [KeyboardForm.NARROW] or [KeyboardForm.SPLIT]
     *
     * @return the rows with the number block at their ends and, when split, with a second space bar
     */
    fun rows(rows: List<List<Key>>, form: KeyboardForm): List<List<Key>> {
        require(rows.size == BLOCK.size) { "expected ${BLOCK.size} rows: ${rows.size}" }
        return rows.mapIndexed { index, row ->
            val keys = if (form == KeyboardForm.SPLIT) {
                row.flatMap { if (it.code == KeyCode.SPACE) listOf(it, it.copy(idSuffix = Key.RIGHT_SUFFIX)) else listOf(it) }
            } else {
                row
            }
            keys + BLOCK[index]
        }
    }
    
    /** Places keys side by side, sharing the width of the area by weight. */
    private fun placeAcross(keys: List<Key>, area: HorizontalArea): List<PlacedKey> {
        val gap = KeyboardArrangement.KEY_GAP_DP
        val unit = (area.width - gap * (keys.size + 1)) / keys.sumOf { it.weight.toDouble() }.toFloat()
        var left = area.left + gap
        return keys.map { key ->
            PlacedKey(key, left, unit * key.weight).also { left = it.left + it.width + gap }
        }
    }
    
    /** The first key of [row] that belongs to the right half. */
    private fun splitIndex(row: List<Key>, rowIndex: Int, layoutKind: LayoutKind): Int {
        val rightSpace = row.indexOfFirst { it.idSuffix == Key.RIGHT_SUFFIX }
        if (rightSpace >= 0) {
            return rightSpace
        }
        val lastLeft = LEFT_HALVES.getValue(layoutKind)[rowIndex].last()
        return row.indexOfFirst { it.char == lastLeft } + 1
    }
    
    private fun isLetterRow(row: List<Key>): Boolean = row.none { it.code == KeyCode.SPACE }
    
    /**
     * Places the keys of one half. All letters of a half are equally wide and each row starts at the outer edge, so what a row lacks
     * widens its distance to the number field.
     *
     * @param units how many letters fit side by side
     */
    private fun placeHalf(keys: List<Key>, units: Int, area: HorizontalArea, atRightEdge: Boolean): List<PlacedKey> {
        val letterRow = isLetterRow(keys)
        val widths = keys.map { key ->
            when {
                key.code == KeyCode.SHIFT || key.code == KeyCode.DELETE -> key.weight.coerceAtMost(units - keys.size + 1f)
                letterRow -> 1f
                key.code == KeyCode.SPACE -> (BOTTOM_ROW_UNITS - (keys.sumOf { it.weight.toDouble() }.toFloat() - key.weight)).coerceAtLeast(MIN_SPACE_WEIGHT)
                else -> key.weight
            }
        }
        val gap = KeyboardArrangement.KEY_GAP_DP
        val pitch = (area.width - gap) / if (letterRow) units.toFloat() else widths.sum()
        var left = if (atRightEdge) area.right - gap - widths.sum() * pitch else area.left
        return keys.mapIndexed { index, key ->
            PlacedKey(key, left + gap, widths[index] * pitch - gap).also { left += widths[index] * pitch }
        }
    }
    
    private fun unitsOf(halves: List<List<Key>>): Int = halves.filter(::isLetterRow).maxOf { it.size }
    
    /**
     * Places the keys of the letters page.
     *
     * @param rows the result of [rows]
     * @param arrangement the arrangement, not at full width
     * @param layoutKind the letters, which decide where a row is split
     *
     * @return the keys with their places, row by row
     */
    fun place(rows: List<List<Key>>, arrangement: KeyboardArrangement, layoutKind: LayoutKind): List<List<PlacedKey>> {
        val block = requireNotNull(arrangement.block) { "no number block at full width" }
        val lettersOnly = rows.map { row -> row.filterNot { it.isBlockKey } }
        val rightLetters = arrangement.rightLetters
        val letters = if (rightLetters == null) {
            lettersOnly.map { placeAcross(it, arrangement.letters) }
        } else {
            val halves = lettersOnly.mapIndexed { index, row ->
                val at = splitIndex(row, index, layoutKind)
                row.take(at) to row.drop(at)
            }
            val leftUnits = unitsOf(halves.map { it.first })
            val rightUnits = unitsOf(halves.map { it.second })
            halves.map { (left, right) ->
                placeHalf(left, leftUnits, arrangement.letters, atRightEdge = false) + placeHalf(right, rightUnits, rightLetters, atRightEdge = true)
            }
        }
        // The three columns are equally wide, whatever weight a key has elsewhere.
        return rows.mapIndexed { index, row ->
            letters[index] + placeAcross(row.filter { it.isBlockKey }, block)
        }
    }
}
