package com.galaxyrio.sudokusolver.data.settings

import android.content.Context
import androidx.core.content.edit
import com.galaxyrio.sudokusolver.domain.model.SudokuExportFormat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    SYSTEM, DARK, LIGHT
}

enum class PaletteStyleOption {
    TONAL_SPOT,
    NEUTRAL,
    VIBRANT,
    EXPRESSIVE,
    RAINBOW,
    FRUIT_SALAD,
    MONOCHROME,
    FIDELITY,
    CONTENT,
}

enum class CoordinateNotation {
    LOCALIZED,
    RCB,
    K9,
    EXCEL,
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeColorArgb: Int = DEFAULT_THEME_COLOR,
    val paletteStyle: PaletteStyleOption = PaletteStyleOption.TONAL_SPOT,
    val useDynamicColors: Boolean = true,
    val isAmoled: Boolean = false,
    val highContrastColors: Boolean = false,
    val highContrastFont: Boolean = false,
    val colorfulNumbers: Boolean = false,
    val positionLines: Boolean = true,
    val positionBlock: Boolean = true,
    val alternativeErrorColor: Boolean = false,
    val showT9CandidateDots: Boolean = false,
    val t9ShapeHighlight: Boolean = true,
    val t9OutlineHighlight: Boolean = false,
    val longPressSwapsNoteMode: Boolean = true,
    val showTimer: Boolean = true,
    val autoDeselectDigit: Boolean = true,
    val showHintDetails: Boolean = true,
    val showErrorDetails: Boolean = true,
    val highlightConflictingNumbers: Boolean = true,
    val showErrorsImmediately: Boolean = false,
    val coordinateNotation: CoordinateNotation = CoordinateNotation.LOCALIZED,
    val toolbar: ToolbarConfiguration = ToolbarConfiguration(),
    val exportFormat: SudokuExportFormat = SudokuExportFormat.SUSSER,
    val includeCandidatesInCurrentExport: Boolean = true,
    val hasSeenUsageGuide: Boolean = false,
) {
    companion object {
        const val DEFAULT_THEME_COLOR: Int = 0xFF6750A4.toInt()
    }
}

interface SettingsRepository {
    val settings: StateFlow<AppSettings>

    fun setThemeMode(mode: ThemeMode)
    fun selectThemeColorArgb(color: Int)
    fun setPaletteStyle(style: PaletteStyleOption)
    fun setUseDynamicColors(enabled: Boolean)
    fun setIsAmoled(enabled: Boolean)
    fun setHighContrastColors(enabled: Boolean)
    fun setHighContrastFont(enabled: Boolean)
    fun setColorfulNumbers(enabled: Boolean)
    fun setPositionLines(enabled: Boolean)
    fun setPositionBlock(enabled: Boolean)
    fun setAlternativeErrorColor(enabled: Boolean)
    fun setShowT9CandidateDots(enabled: Boolean)
    fun setT9ShapeHighlight(enabled: Boolean)
    fun setT9OutlineHighlight(enabled: Boolean)
    fun setLongPressSwapsNoteMode(enabled: Boolean)
    fun setShowTimer(enabled: Boolean)
    fun setAutoDeselectDigit(enabled: Boolean)
    fun setShowHintDetails(enabled: Boolean)
    fun setShowErrorDetails(enabled: Boolean)
    fun setHighlightConflictingNumbers(enabled: Boolean)
    fun setShowErrorsImmediately(enabled: Boolean)
    fun setCoordinateNotation(notation: CoordinateNotation)
    fun setToolbarToolCount(count: Int)
    fun setToolbarToolOrder(order: List<ToolbarTool>)
    fun setExportFormat(format: SudokuExportFormat)
    fun setIncludeCandidatesInCurrentExport(enabled: Boolean)
    fun markUsageGuideSeen()
}

class PreferencesSettingsRepository(context: Context) : SettingsRepository {
    private val preferences =
        context.applicationContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    private val mutableSettings = MutableStateFlow(readSettings())
    override val settings: StateFlow<AppSettings> = mutableSettings.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        preferences.edit { putInt(KEY_THEME_MODE, mode.ordinal) }
        update { copy(themeMode = mode) }
    }

    override fun selectThemeColorArgb(color: Int) {
        preferences.edit {
            putInt(KEY_THEME_COLOR, color)
            putBoolean(KEY_USE_DYNAMIC_COLORS, false)
        }
        update {
            copy(
                themeColorArgb = color,
                useDynamicColors = false,
            )
        }
    }

    override fun setPaletteStyle(style: PaletteStyleOption) {
        preferences.edit { putInt(KEY_PALETTE_STYLE, style.ordinal) }
        update { copy(paletteStyle = style) }
    }

    override fun setUseDynamicColors(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_USE_DYNAMIC_COLORS, enabled) }
        update { copy(useDynamicColors = enabled) }
    }

    override fun setIsAmoled(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_IS_AMOLED, enabled) }
        update { copy(isAmoled = enabled) }
    }

    override fun setHighContrastColors(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_HIGH_CONTRAST_COLORS, enabled) }
        update { copy(highContrastColors = enabled) }
    }

    override fun setHighContrastFont(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_HIGH_CONTRAST_FONT, enabled) }
        update { copy(highContrastFont = enabled) }
    }

    override fun setColorfulNumbers(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_COLORFUL_NUMBERS, enabled) }
        update { copy(colorfulNumbers = enabled) }
    }

    override fun setPositionLines(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_POSITION_LINES, enabled) }
        update { copy(positionLines = enabled) }
    }

    override fun setPositionBlock(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_POSITION_BLOCK, enabled) }
        update { copy(positionBlock = enabled) }
    }

    override fun setAlternativeErrorColor(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_ALTERNATIVE_ERROR_COLOR, enabled) }
        update { copy(alternativeErrorColor = enabled) }
    }

    override fun setShowT9CandidateDots(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_SHOW_T9_CANDIDATE_DOTS, enabled) }
        update { copy(showT9CandidateDots = enabled) }
    }

    override fun setT9ShapeHighlight(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_T9_SHAPE_HIGHLIGHT, enabled) }
        update { copy(t9ShapeHighlight = enabled) }
    }

    override fun setT9OutlineHighlight(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_T9_OUTLINE_HIGHLIGHT, enabled) }
        update { copy(t9OutlineHighlight = enabled) }
    }

    override fun setLongPressSwapsNoteMode(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_LONG_PRESS_SWAPS_NOTE_MODE, enabled) }
        update { copy(longPressSwapsNoteMode = enabled) }
    }

    override fun setShowTimer(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_SHOW_TIMER, enabled) }
        update { copy(showTimer = enabled) }
    }

    override fun setAutoDeselectDigit(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_AUTO_DESELECT_DIGIT, enabled) }
        update { copy(autoDeselectDigit = enabled) }
    }

    override fun setShowHintDetails(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_SHOW_HINT_DETAILS, enabled) }
        update { copy(showHintDetails = enabled) }
    }

    override fun setShowErrorDetails(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_SHOW_ERROR_DETAILS, enabled) }
        update { copy(showErrorDetails = enabled) }
    }

    override fun setShowErrorsImmediately(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_SHOW_ERRORS_IMMEDIATELY, enabled) }
        update { copy(showErrorsImmediately = enabled) }
    }

    override fun setHighlightConflictingNumbers(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_HIGHLIGHT_CONFLICTING_NUMBERS, enabled) }
        update { copy(highlightConflictingNumbers = enabled) }
    }

    override fun setCoordinateNotation(notation: CoordinateNotation) {
        preferences.edit { putInt(KEY_COORDINATE_NOTATION, notation.ordinal) }
        update { copy(coordinateNotation = notation) }
    }

    override fun setToolbarToolCount(count: Int) {
        val toolCount = count.coerceIn(
            ToolbarConfiguration.MIN_TOOL_COUNT,
            ToolbarConfiguration.MAX_TOOL_COUNT,
        )
        preferences.edit { putInt(KEY_TOOLBAR_TOOL_COUNT, toolCount) }
        update { copy(toolbar = toolbar.copy(toolCount = toolCount)) }
    }

    override fun setToolbarToolOrder(order: List<ToolbarTool>) {
        val toolOrder = normalizeToolbarToolOrder(order)
        preferences.edit {
            putString(KEY_TOOLBAR_TOOL_ORDER, toolOrder.joinToString(",") { it.id })
        }
        update { copy(toolbar = toolbar.copy(toolOrder = toolOrder)) }
    }

    override fun setExportFormat(format: SudokuExportFormat) {
        preferences.edit { putInt(KEY_EXPORT_FORMAT, format.ordinal) }
        update { copy(exportFormat = format) }
    }

    override fun setIncludeCandidatesInCurrentExport(enabled: Boolean) {
        preferences.edit { putBoolean(KEY_INCLUDE_CANDIDATES_IN_CURRENT_EXPORT, enabled) }
        update { copy(includeCandidatesInCurrentExport = enabled) }
    }

    override fun markUsageGuideSeen() {
        preferences.edit { putBoolean(KEY_HAS_SEEN_USAGE_GUIDE, true) }
        update { copy(hasSeenUsageGuide = true) }
    }

    private fun readSettings(): AppSettings = AppSettings(
        themeMode = enumValueAtOrDefault(
            values = ThemeMode.entries,
            index = preferences.getInt(KEY_THEME_MODE, ThemeMode.SYSTEM.ordinal),
            default = ThemeMode.SYSTEM,
        ),
        themeColorArgb = preferences.getInt(KEY_THEME_COLOR, AppSettings.DEFAULT_THEME_COLOR),
        paletteStyle = enumValueAtOrDefault(
            values = PaletteStyleOption.entries,
            index = preferences.getInt(
                KEY_PALETTE_STYLE,
                PaletteStyleOption.TONAL_SPOT.ordinal,
            ),
            default = PaletteStyleOption.TONAL_SPOT,
        ),
        useDynamicColors = preferences.getBoolean(KEY_USE_DYNAMIC_COLORS, true),
        isAmoled = preferences.getBoolean(KEY_IS_AMOLED, false),
        highContrastColors = preferences.getBoolean(KEY_HIGH_CONTRAST_COLORS, false),
        highContrastFont = preferences.getBoolean(KEY_HIGH_CONTRAST_FONT, false),
        colorfulNumbers = preferences.getBoolean(KEY_COLORFUL_NUMBERS, false),
        positionLines = preferences.getBoolean(KEY_POSITION_LINES, true),
        positionBlock = preferences.getBoolean(KEY_POSITION_BLOCK, true),
        alternativeErrorColor = preferences.getBoolean(KEY_ALTERNATIVE_ERROR_COLOR, false),
        showT9CandidateDots = preferences.getBoolean(KEY_SHOW_T9_CANDIDATE_DOTS, false),
        t9ShapeHighlight = preferences.getBoolean(KEY_T9_SHAPE_HIGHLIGHT, true),
        t9OutlineHighlight = preferences.getBoolean(KEY_T9_OUTLINE_HIGHLIGHT, false),
        longPressSwapsNoteMode = preferences.getBoolean(KEY_LONG_PRESS_SWAPS_NOTE_MODE, true),
        showTimer = preferences.getBoolean(KEY_SHOW_TIMER, true),
        autoDeselectDigit = preferences.getBoolean(KEY_AUTO_DESELECT_DIGIT, true),
        showHintDetails = preferences.getBoolean(KEY_SHOW_HINT_DETAILS, true),
        showErrorDetails = preferences.getBoolean(KEY_SHOW_ERROR_DETAILS, true),
        highlightConflictingNumbers = preferences.getBoolean(KEY_HIGHLIGHT_CONFLICTING_NUMBERS, true),
        showErrorsImmediately = preferences.getBoolean(KEY_SHOW_ERRORS_IMMEDIATELY, false),
        coordinateNotation = enumValueAtOrDefault(
            values = CoordinateNotation.entries,
            index = preferences.getInt(
                KEY_COORDINATE_NOTATION,
                CoordinateNotation.LOCALIZED.ordinal,
            ),
            default = CoordinateNotation.LOCALIZED,
        ),
        toolbar = ToolbarConfiguration(
            toolCount = preferences.getInt(
                KEY_TOOLBAR_TOOL_COUNT,
                ToolbarConfiguration.DEFAULT_TOOL_COUNT,
            ).coerceIn(ToolbarConfiguration.MIN_TOOL_COUNT, ToolbarConfiguration.MAX_TOOL_COUNT),
            toolOrder = decodeToolbarToolOrder(preferences.getString(KEY_TOOLBAR_TOOL_ORDER, null)),
        ),
        exportFormat = enumValueAtOrDefault(
            values = SudokuExportFormat.entries,
            index = preferences.getInt(
                KEY_EXPORT_FORMAT,
                SudokuExportFormat.SUSSER.ordinal,
            ),
            default = SudokuExportFormat.SUSSER,
        ),
        includeCandidatesInCurrentExport = preferences.getBoolean(
            KEY_INCLUDE_CANDIDATES_IN_CURRENT_EXPORT,
            true,
        ),
        hasSeenUsageGuide = preferences.getBoolean(KEY_HAS_SEEN_USAGE_GUIDE, false),
    )

    private inline fun update(transform: AppSettings.() -> AppSettings) {
        mutableSettings.value = mutableSettings.value.transform()
    }

    private companion object {
        const val PREFERENCES_NAME = "sudoku_settings"
        const val KEY_HAS_SEEN_USAGE_GUIDE = "has_seen_usage_guide"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_THEME_COLOR = "theme_color"
        const val KEY_PALETTE_STYLE = "palette_style"
        const val KEY_USE_DYNAMIC_COLORS = "use_dynamic_colors"
        const val KEY_IS_AMOLED = "is_amoled"
        // Reuse the original key to preserve the existing color contrast preference.
        const val KEY_HIGH_CONTRAST_COLORS = "high_contrast_board"
        const val KEY_HIGH_CONTRAST_FONT = "high_contrast_font"
        const val KEY_COLORFUL_NUMBERS = "colorful_numbers"
        const val KEY_POSITION_LINES = "position_lines"
        const val KEY_POSITION_BLOCK = "position_block"
        const val KEY_ALTERNATIVE_ERROR_COLOR = "alternative_error_color"
        const val KEY_SHOW_T9_CANDIDATE_DOTS = "show_t9_candidate_dots"
        const val KEY_T9_SHAPE_HIGHLIGHT = "t9_shape_highlight"
        const val KEY_T9_OUTLINE_HIGHLIGHT = "t9_outline_highlight"
        const val KEY_LONG_PRESS_SWAPS_NOTE_MODE = "long_press_swaps_note_mode"
        const val KEY_SHOW_TIMER = "show_timer"
        const val KEY_AUTO_DESELECT_DIGIT = "auto_deselect_digit"
        const val KEY_SHOW_HINT_DETAILS = "show_hint_details"
        const val KEY_SHOW_ERROR_DETAILS = "show_error_details"
        const val KEY_HIGHLIGHT_CONFLICTING_NUMBERS = "highlight_conflicting_numbers"
        const val KEY_SHOW_ERRORS_IMMEDIATELY = "show_errors_immediately"
        const val KEY_COORDINATE_NOTATION = "coordinate_notation"
        const val KEY_TOOLBAR_TOOL_COUNT = "toolbar_tool_count"
        const val KEY_TOOLBAR_TOOL_ORDER = "toolbar_tool_order"
        const val KEY_EXPORT_FORMAT = "export_format"
        const val KEY_INCLUDE_CANDIDATES_IN_CURRENT_EXPORT =
            "include_candidates_in_current_export"
    }
}

private fun <T> enumValueAtOrDefault(values: List<T>, index: Int, default: T): T =
    values.getOrElse(index) { default }
