# AI-Deck Compose — правила локальных правок

- Рабочая папка: `~/ai-deck-compose`, пакет: `app/src/main/java/local/aideck/compose`.
- Эталон API и стилей: `~/hub.py`, `~/static/deck-ui.js` и слепок `web_spec.json`.
- Перед правкой всегда читай нужный диапазон строк (`sed -n`).
- Применяй изменения только точным совпадением (`assert s.count(old) == 1`), без `re.search(.*?)` и массовых `.replace()` по одиночным буквам.
- В Compose `Text(...)` не смешивай `String` и `AnnotatedString` внутри `ifEmpty { ... }`.
- Для всех `OutlinedTextField` задавай `deckFieldStyle()` и `deckFieldColors()`.
- Теги `v*-native` создавай и отправляй только через `bash deck_check.sh <tag>` после коммита.
