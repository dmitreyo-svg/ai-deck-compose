package local.aideck.compose
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.*

@Composable
fun SdFoldersGrid(
  counts: Map<String, Int>,
  custom: List<String>,
  selected: String,
  onSelect: (String) -> Unit,
  onCreate: (String) -> Unit
) {
  var adding by remember { mutableStateOf(false) }
  var draft by remember { mutableStateOf("") }
  val base = listOf(
    Triple("all", "ВСЕ", "${counts["all"] ?: 0} шт."),
    Triple("avatar", "АВАТАРЫ", "${counts["avatar"] ?: 0} шт."),
    Triple("chat", "ИЗ ЧАТА", "${counts["chat"] ?: 0} шт."),
    Triple("ref", "РЕФЫ", "${counts["ref"] ?: 0} шт.")
  )
  val items = base + custom.map { nm -> Triple("c:$nm", nm.uppercase().take(10), "${counts["c:$nm"] ?: 0} шт.") }
  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    items.chunked(3).forEach { row ->
      Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
        row.forEach { (id, title, sub) ->
          val act = selected == id
          Box(
            Modifier.weight(1f).height(90.dp).background(Color(0xFF121519))
              .border(1.dp, if (act) DkAmb else Color(0xFF4A5058))
              .clickable { onSelect(id) }.padding(6.dp)
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Box(Modifier.fillMaxWidth().height(40.dp).background(Color(0xFFE6E1D3)), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(20.dp)) {
                  val p = Path().apply {
                    moveTo(0f, size.height * 0.25f); lineTo(size.width * 0.42f, size.height * 0.25f)
                    lineTo(size.width * 0.52f, size.height * 0.40f); lineTo(size.width, size.height * 0.40f)
                    lineTo(size.width, size.height * 0.85f); lineTo(0f, size.height * 0.85f); close()
                  }
                  drawPath(p, Color(0xFF15181C), style = Stroke(2.dp.toPx()))
                }
              }
              Text(title, color = if (act) DkAmb else DkTxt, fontFamily = Mono, fontSize = 8.sp, maxLines = 1)
              Text(sub, color = DkMut, fontFamily = Mono, fontSize = 7.sp, maxLines = 1)
            }
          }
        }
        if (row.size < 3) {
          Box(
            Modifier.weight(1f).height(90.dp).background(Color(0xFF121519))
              .border(1.dp, Color(0xFF4A5058)).clickable { adding = !adding },
            contentAlignment = Alignment.Center
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text("+ ПАПКА", color = DkAmb, fontFamily = Mono, fontSize = 8.sp)
              Text("NEW", color = DkMut, fontFamily = Mono, fontSize = 7.sp)
            }
          }
          if (row.size == 1) Spacer(Modifier.weight(1f))
        }
      }
    }
    if (adding) {
      Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.CenterVertically) {
        OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.weight(1f), singleLine = true, textStyle = deckFieldStyle(), colors = deckFieldColors())
        DeckKey("OK", border = DkCyn, textCol = DkCyn) {
          val nm = draft.trim()
          if (nm.isNotEmpty()) { onCreate(nm); draft = ""; adding = false }
        }
      }
    }
  }
}
