// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.text.InputType
import androidx.annotation.StringRes
import de.froehlichmedia.adaptkey.R

/**
 * D-719: the kinds of text field the "Try it out" tab can turn its field into, each declared exactly the way
 * an ordinary app declares such a field. Android itself then decides which characters the field accepts.
 *
 * @property label the name shown in the selection box
 * @property inputType the field's `android:inputType`
 */
enum class TryItOutFieldType(@StringRes val label: Int, val inputType: Int) {
    NORMAL(
        R.string.try_it_out_type_normal,
        InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE
    ),
    SINGLE_LINE(R.string.try_it_out_type_single_line, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES),
    NUMBER(
        R.string.try_it_out_type_number,
        InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
    ),
    DATE(R.string.try_it_out_type_date, InputType.TYPE_CLASS_DATETIME or InputType.TYPE_DATETIME_VARIATION_DATE),
    EMAIL(R.string.try_it_out_type_email, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
    URL(R.string.try_it_out_type_url, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI),
    PASSWORD(R.string.try_it_out_type_password, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
}
