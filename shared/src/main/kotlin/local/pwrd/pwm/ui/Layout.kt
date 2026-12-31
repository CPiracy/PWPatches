package local.pwrd.pwm.ui

class Layout(
    val width: Int = 545,
    val height: Int = 300,

    val headerPadding: Int = 24,
    val headerHeight: Int = 28,
    val headerLineGap: Int = 12,
    val closeSize: Int = 52,

    val paddingTop: Int = 8,
    val paddingBottom: Int = 8,
    val spacing: Int = 8,

    val buttonPadding: Int = 24,
    val buttonSidePadding: Int = 50,
    val buttonSpacing: Int = 45,
    val buttonHeight: Int = 48,

    val textHeight: Int = 24,
    val fieldHeight: Int = 32,

    val toggleSize: Int = 32,
    val toggleGap: Int = 12,
    val toggleX: Int = -125,

    val fingerprintHeight: Int = 140,
    val fingerprintStep: Int = 28,
    val fingerprintLines: Int = 4,
) {
    val contentWidth = width - 2 * buttonSidePadding
    val fieldWidth = contentWidth
    val fingerprintWidth = contentWidth

    val titleY = height / 2f - headerPadding - headerHeight / 2f
    val closeOffset = headerPadding + headerHeight / 2
    val closeX = width / 2f - closeOffset
    val closeY = titleY

    val buttonWidth = (contentWidth - buttonSpacing) / 2
    val buttonX = (buttonWidth + buttonSpacing) / 2f
    val buttonY = -height / 2f + buttonPadding + buttonHeight / 2f

    val contentTop = titleY - headerHeight / 2f - paddingTop
    val contentBottom = buttonY + buttonHeight / 2f + paddingBottom
    val contentHeight = contentTop - contentBottom
    val contentCenterY = (contentTop + contentBottom) / 2f

    fun rowHeight(row: FormRow): Int = when (row) {
        is FormRow.Text -> textHeight
        is FormRow.Field -> fieldHeight
        is FormRow.Toggle -> toggleSize
        FormRow.Fingerprint -> fingerprintHeight
    }

    fun rowPositions(rows: List<FormRow>): List<Float> {
        val totalHeight = rows.sumOf { rowHeight(it) + spacing } - spacing
        var cursor = contentCenterY + totalHeight / 2f

        return rows.map { row ->
            val height = rowHeight(row)
            val center = cursor - height / 2f
            cursor -= height + spacing
            center
        }
    }

    fun fingerprintY(index: Int) =
        ((fingerprintLines - 1) / 2f - index) * fingerprintStep
}
