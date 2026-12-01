package app.dadsaga.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * DadSaga's own corners: `DSRadius` in dp, circular where iOS's are continuous (ADR-0092 §3). Material's components
 * keep Material's own shapes.
 */
object DSShape {
    val card: Shape = RoundedCornerShape(DSRadius.card.dp)
    val tile: Shape = RoundedCornerShape(DSRadius.tile.dp)
}
