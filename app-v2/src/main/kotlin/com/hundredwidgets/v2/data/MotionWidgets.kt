package com.hundredwidgets.v2.data

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.hundredwidgets.v2.R

enum class WidgetCategory(@StringRes val title: Int) {
    SKY(R.string.cat_sky),
    CLOCKS(R.string.cat_clocks),
    HEALTH(R.string.cat_health),
    PLAY(R.string.cat_play),
    TOOLS(R.string.cat_tools),
}

/**
 * One of the 50 motion widgets (motion-widgets Vol. 2). In this first V2 build each shows as an
 * image rendered from its static.svg on the shared black background; the in-app animation and the
 * home-screen versions come later (docs/V2.md).
 */
data class MotionWidget(
    val id: String,
    @StringRes val title: Int,
    val category: WidgetCategory,
    val wide: Boolean,
    val interactive: Boolean,
    @DrawableRes val image: Int,
) {
    /** Art is 340 × 340 (small) or 760 × 340 (wide) design px. */
    val aspect: Float get() = if (wide) 760f / 340f else 1f

    /** The key it is saved under in the shared favourites table. */
    val favoriteKey: String get() = "mw:$id"
}

object MotionWidgets {
    private fun w(id: String, title: Int, cat: WidgetCategory, image: Int, wide: Boolean = false, tap: Boolean = false) =
        MotionWidget(id, title, cat, wide, tap, image)

    val all: List<MotionWidget> = listOf(
        w("01", R.string.mw_01_rain, WidgetCategory.SKY, R.drawable.mw_01_rain, wide = true),
        w("02", R.string.mw_02_sun_path, WidgetCategory.SKY, R.drawable.mw_02_sun_path),
        w("03", R.string.mw_03_wind, WidgetCategory.SKY, R.drawable.mw_03_wind),
        w("04", R.string.mw_04_thunder, WidgetCategory.SKY, R.drawable.mw_04_thunder),
        w("05", R.string.mw_05_snowfall, WidgetCategory.SKY, R.drawable.mw_05_snowfall),
        w("06", R.string.mw_06_aurora, WidgetCategory.SKY, R.drawable.mw_06_aurora),
        w("07", R.string.mw_07_tide, WidgetCategory.SKY, R.drawable.mw_07_tide),
        w("08", R.string.mw_08_uv_index, WidgetCategory.SKY, R.drawable.mw_08_uv_index),
        w("09", R.string.mw_09_night_sky, WidgetCategory.SKY, R.drawable.mw_09_night_sky),
        w("10", R.string.mw_10_fog, WidgetCategory.SKY, R.drawable.mw_10_fog, wide = true),
        w("11", R.string.mw_11_odometer_clock, WidgetCategory.CLOCKS, R.drawable.mw_11_odometer_clock, wide = true),
        w("12", R.string.mw_12_orbit_clock, WidgetCategory.CLOCKS, R.drawable.mw_12_orbit_clock),
        w("13", R.string.mw_13_hourglass, WidgetCategory.CLOCKS, R.drawable.mw_13_hourglass),
        w("14", R.string.mw_14_pendulum, WidgetCategory.CLOCKS, R.drawable.mw_14_pendulum),
        w("15", R.string.mw_15_finder_radar, WidgetCategory.CLOCKS, R.drawable.mw_15_finder_radar),
        w("16", R.string.mw_16_breathe, WidgetCategory.CLOCKS, R.drawable.mw_16_breathe),
        w("17", R.string.mw_17_binary_clock, WidgetCategory.CLOCKS, R.drawable.mw_17_binary_clock),
        w("18", R.string.mw_18_kinetic_clock, WidgetCategory.CLOCKS, R.drawable.mw_18_kinetic_clock),
        w("19", R.string.mw_19_countdown, WidgetCategory.CLOCKS, R.drawable.mw_19_countdown),
        w("20", R.string.mw_20_sunrise_alarm, WidgetCategory.CLOCKS, R.drawable.mw_20_sunrise_alarm, wide = true, tap = true),
        w("21", R.string.mw_21_heart_rate, WidgetCategory.HEALTH, R.drawable.mw_21_heart_rate, wide = true),
        w("22", R.string.mw_22_steps, WidgetCategory.HEALTH, R.drawable.mw_22_steps),
        w("23", R.string.mw_23_hydration, WidgetCategory.HEALTH, R.drawable.mw_23_hydration, tap = true),
        w("24", R.string.mw_24_activity_rings, WidgetCategory.HEALTH, R.drawable.mw_24_activity_rings),
        w("25", R.string.mw_25_streak_flame, WidgetCategory.HEALTH, R.drawable.mw_25_streak_flame),
        w("26", R.string.mw_26_mood, WidgetCategory.HEALTH, R.drawable.mw_26_mood),
        w("27", R.string.mw_27_plant_care, WidgetCategory.HEALTH, R.drawable.mw_27_plant_care),
        w("28", R.string.mw_28_caffeine, WidgetCategory.HEALTH, R.drawable.mw_28_caffeine),
        w("29", R.string.mw_29_pill_reminder, WidgetCategory.HEALTH, R.drawable.mw_29_pill_reminder, tap = true),
        w("30", R.string.mw_30_sleep, WidgetCategory.HEALTH, R.drawable.mw_30_sleep, wide = true),
        w("31", R.string.mw_31_equalizer, WidgetCategory.PLAY, R.drawable.mw_31_equalizer, wide = true),
        w("32", R.string.mw_32_turntable, WidgetCategory.PLAY, R.drawable.mw_32_turntable, tap = true),
        w("33", R.string.mw_33_cassette, WidgetCategory.PLAY, R.drawable.mw_33_cassette),
        w("34", R.string.mw_34_voice_memo, WidgetCategory.PLAY, R.drawable.mw_34_voice_memo),
        w("35", R.string.mw_35_lava_lamp, WidgetCategory.PLAY, R.drawable.mw_35_lava_lamp),
        w("36", R.string.mw_36_pixel_pet, WidgetCategory.PLAY, R.drawable.mw_36_pixel_pet),
        w("37", R.string.mw_37_daily_card, WidgetCategory.PLAY, R.drawable.mw_37_daily_card, tap = true),
        w("38", R.string.mw_38_bounce_clock, WidgetCategory.PLAY, R.drawable.mw_38_bounce_clock),
        w("39", R.string.mw_39_snake, WidgetCategory.PLAY, R.drawable.mw_39_snake),
        w("40", R.string.mw_40_birthday_confetti, WidgetCategory.PLAY, R.drawable.mw_40_birthday_confetti, wide = true, tap = true),
        w("41", R.string.mw_41_flight_tracker, WidgetCategory.TOOLS, R.drawable.mw_41_flight_tracker, wide = true),
        w("42", R.string.mw_42_battery, WidgetCategory.TOOLS, R.drawable.mw_42_battery),
        w("43", R.string.mw_43_speed_test, WidgetCategory.TOOLS, R.drawable.mw_43_speed_test),
        w("44", R.string.mw_44_compass, WidgetCategory.TOOLS, R.drawable.mw_44_compass),
        w("45", R.string.mw_45_delivery, WidgetCategory.TOOLS, R.drawable.mw_45_delivery),
        w("46", R.string.mw_46_messages, WidgetCategory.TOOLS, R.drawable.mw_46_messages),
        w("47", R.string.mw_47_torch, WidgetCategory.TOOLS, R.drawable.mw_47_torch, tap = true),
        w("48", R.string.mw_48_word_of_the_day, WidgetCategory.TOOLS, R.drawable.mw_48_word_of_the_day),
        w("49", R.string.mw_49_koi_pond, WidgetCategory.TOOLS, R.drawable.mw_49_koi_pond),
        w("50", R.string.mw_50_stock_ticker, WidgetCategory.TOOLS, R.drawable.mw_50_stock_ticker, wide = true),
    )

    private val byId = all.associateBy { it.id }

    fun find(id: String): MotionWidget? = byId[id]

    /**
     * The Widgets home order: one wide widget, then four small ones taken from each category in
     * turn, so neighbours never look alike. The first rows are the strongest pieces.
     */
    val gallery: List<MotionWidget> = run {
        val wideOrder = listOf("11", "31", "01", "30", "21", "20", "41", "10", "40", "50").mapNotNull(byId::get)
        val smallByCategory = listOf(WidgetCategory.CLOCKS, WidgetCategory.HEALTH, WidgetCategory.PLAY, WidgetCategory.TOOLS, WidgetCategory.SKY)
            .map { cat -> ArrayDeque(all.filter { it.category == cat && !it.wide }) }
        val lead = listOf("12", "24").mapNotNull(byId::get)
        smallByCategory.forEach { queue -> queue.removeAll(lead) }
        val smalls = buildList {
            addAll(lead)
            while (smallByCategory.any { it.isNotEmpty() }) smallByCategory.forEach { q -> q.removeFirstOrNull()?.let(::add) }
        }
        buildList {
            var s = 0
            wideOrder.forEach { wide ->
                add(wide)
                repeat(4) { smalls.getOrNull(s++)?.let(::add) }
            }
            while (s < smalls.size) add(smalls[s++])
        }
    }
}
