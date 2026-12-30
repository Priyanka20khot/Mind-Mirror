package com.mindmirror.companion.data

import com.mindmirror.companion.R

/**
 * Protocol representation of the 9 valid EMG classification states.
 * IDLE     = Neutral gray, rest state
 * YES      = Emerald green checkmark
 * NO       = Red X crossmark
 * WATER    = Blue water drop
 * HELP     = Emergency orange/red alert
 * FOOD     = Warm amber utensils
 * PAIN     = Deep magenta discomfort bolt
 * MEDICINE = Teal medical cross
 * BATHROOM = Violet restroom figure
 */
enum class EmgState(
    val rawWord: String,
    val displayNameResId: Int,
    val descriptionResId: Int,
    val cardBgColorResId: Int,
    val cardStrokeColorResId: Int,
    val iconResId: Int,
    val speechText: String
) {
    IDLE(
        rawWord = "IDLE",
        displayNameResId = R.string.state_idle,
        descriptionResId = R.string.state_desc_idle,
        cardBgColorResId = R.color.state_idle_card,
        cardStrokeColorResId = R.color.state_idle_accent,
        iconResId = R.drawable.ic_idle_brain,
        speechText = "Idle"
    ),
    FIRE(
        rawWord = "FIRE",
        displayNameResId = R.string.state_fire,
        descriptionResId = R.string.state_desc_fire,
        cardBgColorResId = R.color.state_fire_card,
        cardStrokeColorResId = R.color.state_fire_accent,
        iconResId = R.drawable.ic_fire,
        speechText = "Fire emergency alert"
    ),
    YES(
        rawWord = "YES",
        displayNameResId = R.string.state_yes,
        descriptionResId = R.string.state_desc_yes,
        cardBgColorResId = R.color.state_yes_card,
        cardStrokeColorResId = R.color.state_yes_accent,
        iconResId = R.drawable.ic_check,
        speechText = "Yes"
    ),
    NO(
        rawWord = "NO",
        displayNameResId = R.string.state_no,
        descriptionResId = R.string.state_desc_no,
        cardBgColorResId = R.color.state_no_card,
        cardStrokeColorResId = R.color.state_no_accent,
        iconResId = R.drawable.ic_close,
        speechText = "No"
    ),
    WATER(
        rawWord = "WATER",
        displayNameResId = R.string.state_water,
        descriptionResId = R.string.state_desc_water,
        cardBgColorResId = R.color.state_water_card,
        cardStrokeColorResId = R.color.state_water_accent,
        iconResId = R.drawable.ic_water_drop,
        speechText = "Water requested"
    ),
    HELP(
        rawWord = "HELP",
        displayNameResId = R.string.state_help,
        descriptionResId = R.string.state_desc_help,
        cardBgColorResId = R.color.state_help_card,
        cardStrokeColorResId = R.color.state_help_accent,
        iconResId = R.drawable.ic_help_alert,
        speechText = "Help needed immediately"
    ),
    FOOD(
        rawWord = "FOOD",
        displayNameResId = R.string.state_food,
        descriptionResId = R.string.state_desc_food,
        cardBgColorResId = R.color.state_food_card,
        cardStrokeColorResId = R.color.state_food_accent,
        iconResId = R.drawable.ic_food,
        speechText = "Food requested"
    ),
    PAIN(
        rawWord = "PAIN",
        displayNameResId = R.string.state_pain,
        descriptionResId = R.string.state_desc_pain,
        cardBgColorResId = R.color.state_pain_card,
        cardStrokeColorResId = R.color.state_pain_accent,
        iconResId = R.drawable.ic_pain,
        speechText = "Pain alert, discomfort"
    ),
    MEDICINE(
        rawWord = "MEDICINE",
        displayNameResId = R.string.state_medicine,
        descriptionResId = R.string.state_desc_medicine,
        cardBgColorResId = R.color.state_medicine_card,
        cardStrokeColorResId = R.color.state_medicine_accent,
        iconResId = R.drawable.ic_medicine,
        speechText = "Medicine requested"
    ),
    BATHROOM(
        rawWord = "BATHROOM",
        displayNameResId = R.string.state_bathroom,
        descriptionResId = R.string.state_desc_bathroom,
        cardBgColorResId = R.color.state_bathroom_card,
        cardStrokeColorResId = R.color.state_bathroom_accent,
        iconResId = R.drawable.ic_bathroom,
        speechText = "Bathroom assistance requested"
    ),
    NOT_DETECTED(
        rawWord = "NOT DETECTED",
        displayNameResId = R.string.state_not_detected,
        descriptionResId = R.string.state_desc_not_detected,
        cardBgColorResId = R.color.state_not_detected_card,
        cardStrokeColorResId = R.color.state_not_detected_accent,
        iconResId = R.drawable.ic_not_detected,
        speechText = "Not detected"
    );

    companion object {
        /**
         * Parses a raw trimmed string against valid protocol words.
         * Supports aliases for NOT DETECTED (e.g. UNKNOWN, NOT_DETECTED).
         * Returns null if the word is unrecognized noise.
         */
        fun parseOrNull(rawLine: String): EmgState? {
            val sanitized = rawLine.trim().uppercase()
            if (sanitized == "NOT DETECTED" || sanitized == "NOT_DETECTED" || sanitized == "UNKNOWN") {
                return NOT_DETECTED
            }
            return entries.find { it.rawWord == sanitized }
        }
    }
}
