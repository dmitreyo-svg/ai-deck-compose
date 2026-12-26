package local.aideck.compose

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

fun deckFieldStyle(): TextStyle = TextStyle(
  color = Color.White,
  fontFamily = Mono,
  fontSize = 11.sp
)

@Composable
fun deckFieldColors() = OutlinedTextFieldDefaults.colors(
  focusedTextColor = Color.White,
  unfocusedTextColor = Color.White,
  cursorColor = DkAmb,
  focusedBorderColor = DkAmb,
  unfocusedBorderColor = DkBrd,
  focusedLabelColor = DkAmb,
  unfocusedLabelColor = DkMut,
  focusedPlaceholderColor = DkMut,
  unfocusedPlaceholderColor = DkMut
)
