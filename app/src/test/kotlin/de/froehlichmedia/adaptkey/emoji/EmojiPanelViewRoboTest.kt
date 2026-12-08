// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Pins [EmojiPanelView]'s per-tab grids: correct content, and no rebuild on re-selection. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class EmojiPanelViewRoboTest {
    
    private val dataset = EmojiDataset(
        mapOf(
            EmojiCategory.entries[0] to listOf("😀", "😁", "😂"),
            EmojiCategory.entries[1] to listOf("🐶", "🐱")
        )
    )
    
    private fun newPanel() = EmojiPanelView(RuntimeEnvironment.getApplication()).also { it.dataset = dataset }
    
    @Test
    fun `each tab shows its category's emoji in order`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
        panel.selectTabForTest(EmojiCategory.entries[1])
        assertEquals(listOf("🐶", "🐱"), panel.visibleGridEmoji())
        panel.selectTabForTest(EmojiCategory.entries[0])
        assertEquals(listOf("😀", "😁", "😂"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `switching back and forth builds no extra cells`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.entries[0])
        panel.selectTabForTest(EmojiCategory.entries[1])
        val cells = panel.attachedCellCount()
        repeat(5) {
            panel.selectTabForTest(EmojiCategory.entries[0])
            panel.selectTabForTest(EmojiCategory.entries[1])
        }
        assertEquals(cells, panel.attachedCellCount())
    }
    
    @Test
    fun `recent tab follows the recent list, growing and shrinking`() {
        val panel = newPanel()
        panel.selectTabForTest(null)
        panel.setRecentEmojis(listOf("😂", "🐶"))
        assertEquals(listOf("😂", "🐶"), panel.visibleGridEmoji())
        panel.setRecentEmojis(listOf("🐱", "😂", "🐶"))
        assertEquals(listOf("🐱", "😂", "🐶"), panel.visibleGridEmoji())
        panel.setRecentEmojis(listOf("🐱"))
        assertEquals(listOf("🐱"), panel.visibleGridEmoji())
    }
    
    @Test
    fun `recent list updated while another tab is shown appears when the recent tab is selected`() {
        val panel = newPanel()
        panel.selectTabForTest(EmojiCategory.entries[1])
        panel.setRecentEmojis(listOf("😀"))
        assertEquals(listOf("🐶", "🐱"), panel.visibleGridEmoji())
        panel.selectTabForTest(null)
        assertEquals(listOf("😀"), panel.visibleGridEmoji())
    }
}
