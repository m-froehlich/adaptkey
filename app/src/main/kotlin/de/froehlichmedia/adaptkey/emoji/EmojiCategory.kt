// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

/**
 * The emoji panel's fixed category set (L-03). [icon] is the representative glyph shown on the
 * category's tab. Since D-664 the categories mirror Unicode's own emoji groups one-to-one
 * (Smileys & Emotion -> [SMILEYS], People & Body -> [PEOPLE_BODY], Flags -> [FLAGS], the rest
 * name-identical); the enum order is the tab-bar order and nothing persists category names.
 * D-666: PEOPLE_BODY's representative is the waving hand - the device feedback behind the round
 * read the old 🧑 tab icon as "a smiley with hair" standing in for the category's content.
 */
enum class EmojiCategory(val icon: String) {
    SMILEYS("😀"),
    PEOPLE_BODY("👋"),
    ANIMALS_NATURE("🐻"),
    FOOD_DRINK("🍔"),
    ACTIVITIES("⚽"),
    TRAVEL_PLACES("✈️"),
    OBJECTS("💡"),
    SYMBOLS("⭐"),
    FLAGS("🏁")
}
