package com.metrolist.shared.db

import com.ibm.icu.text.RelativeDateTimeFormatter
import com.ibm.icu.text.RelativeDateTimeFormatter.RelativeDateTimeUnit
import java.util.Locale

internal actual fun historyRelativeDateFormatter(locale: Locale): (Double, HistoryDateUnit, Boolean) -> String {
    val formatter = RelativeDateTimeFormatter.getInstance(locale)
    return { amount, unit, numeric ->
        val relativeUnit = RelativeDateTimeUnit.valueOf(unit.name)
        if (numeric) formatter.formatNumeric(amount, relativeUnit) else formatter.format(amount, relativeUnit)
    }
}
