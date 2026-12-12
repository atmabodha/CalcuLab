# CalcuLab

CalcuLab is an Android calculator built with Kotlin and Jetpack Compose (Material Design 3). It combines standard and scientific computation, mid-formula cursor editing, offline voice math input, and Gemini Vision bill/receipt verification in a clean, adaptive interface.

## Features

- **Standard & Scientific Modes**: Toggle between a compact standard keypad and an expandable scientific keypad with `sin`, `cos`, `tan`, inverse trig (`sin⁻¹`, `cos⁻¹`, `tan⁻¹`), `ln`, `log`, `exp`, `eˣ`, `10ˣ`, `2ˣ`, `√`, `∛`, `x²`, `x³`, `xʸ`, `x!`, `1/x`, `|x|`, `π`, `e`, parentheses, `EE`, `Ans`, `2nd`, and `DEG`/`RAD` switching.
- **Interactive Mid-Formula Editing**: Tap anywhere in the expression or step with the `◀` / `▶` controls to place the cursor between digits or atomic scientific tokens (`sin(`, `Ans`, etc.) and edit in place.
- **Clean New-Formula Flow & History**: Starting a new calculation automatically clears the previous result from the screen while keeping one-tap access to **Edit last** and a searchable **Calculation History** sheet where you can edit past formulas or reuse results.
- **Offline Voice Calculator**: Dictate calculations hands-free using on-device speech-to-text (`SpeechRecognizer` with offline preference), with live audio level feedback, natural spoken math parsing (including compound numbers like `"one thousand twenty six"` and scientific functions), and one-tap alternative suggestions.
- **Bill & Receipt Checker (Gemini Flash-Lite & Offline OCR)**: Photograph a printed or handwritten bill or upload one via the Android Photo Picker. Switch between ultra-fast **Gemini 3.5 Flash-Lite** (Firebase AI Logic + App Check, free tier, no API keys) and instant **Offline OCR** (on-device ML Kit), list itemized prices in the bill's actual currency, verify totals, toggle/add/remove items, and export the sum formula or total into the calculator.
- **Adaptive & Themed UI**: Supports Dark (*Obsidian Slate*) and Light (*Ceramic Alabaster*) themes, bundled `Space Grotesk` and `JetBrains Mono` typography, and responsive layouts across phones, foldables, and tablets.

## Tech Stack

- **Language & UI**: Kotlin, Jetpack Compose, Material Design 3
- **Architecture**: MVVM (`ViewModel`, `StateFlow`, `collectAsStateWithLifecycle`)
- **AI / Vision**: Firebase AI Logic (`gemini-3.5-flash-lite` structured JSON output) + Firebase App Check, plus on-device ML Kit Text Recognition (Offline OCR)
- **Voice Input**: Android `SpeechRecognizer` (on-device offline recognition)
- **Media Capture**: `ActivityResultContracts.TakePicture` with `FileProvider` and zero-permission `ActivityResultContracts.PickVisualMedia`
- **Testing**: JUnit 4

## Permissions

- `INTERNET`: Required for Firebase AI Logic bill scanning.
- `CAMERA`: Requested at runtime only when taking a bill photo. Gallery uploads use the zero-permission Android Photo Picker.
- `RECORD_AUDIO`: Requested at runtime only when starting voice calculation.

## Building & Testing

```bash
# Build debug APK
gradle assembleDebug

# Run JVM unit tests (math engine, ViewModel, voice parser, bill scanner)
gradle :app:testDebugUnitTest \
  --tests "com.example.MathEvaluatorTest" \
  --tests "com.example.CalculatorViewModelTest" \
  --tests "com.example.VoiceMathParserTest" \
  --tests "com.example.BillScannerViewModelTest" \
  --tests "com.example.ReceiptOcrParserTest"
```

## License

This project is licensed under the **GNU General Public License v3.0 or later (`GPL-3.0-or-later`)** — see the [LICENSE](LICENSE) file for details.
