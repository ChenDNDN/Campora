package cn.campora.app.design

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Unified typographic hierarchy for Campora.
 * Specialized views (e.g. timetable grid, complex data tables, brand hero) may override where layout demands it. */
internal object CampusTypography {
    val pageTitle = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
    val coreValue = TextStyle(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
    val sectionTitle = TextStyle(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold)
    val topBarTitle = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)
    val listTitle = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal)
    val listTitleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
    val body = TextStyle(fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.Normal)
    val button = TextStyle(fontSize = 17.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
    val secondaryBody = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal)
    val caption = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal)
    val badge = TextStyle(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
}

/** Unified spacing and geometry tokens across Campora pages. */
internal object CampusSpacing {
    val pageHorizontal = 20.dp
    val cardInner = 16.dp
    val cardGap = 12.dp
    val groupGap = 24.dp
    val elementGap = 8.dp
    val tightGap = 4.dp
    val rowHorizontal = 16.dp
    val listIconSize = 24.dp
    val listIconGap = 16.dp
    val listTextStart = 56.dp
    val listChevronSize = 20.dp
    val headerButton = 48.dp
    val headerIcon = 26.dp
    val segmentedHeight = 44.dp
    val primaryButtonMinHeight = 54.dp
    val singleRowMinHeight = 54.dp
    val doubleRowMinHeight = 70.dp
    val dividerThickness = 0.5.dp
}

/** Unified corner radii matching iOS / ChatGPT neutral aesthetic. */
internal object CampusShapes {
    val contentCardRadius = 24.dp
    val settingsGroupRadius = 27.dp
    val contentCard = RoundedCornerShape(contentCardRadius)
    val settingsGroup = RoundedCornerShape(settingsGroupRadius)
    val pill = RoundedCornerShape(50)
}
