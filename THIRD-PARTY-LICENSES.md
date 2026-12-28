# Third-party licenses

AdaptKey is licensed under **GPL-3.0-or-later** (see [`LICENSE`](LICENSE)). It uses the third-party
**software libraries** listed below. Bundled third-party **data** (dictionaries, language profiles,
emoji grouping) is documented separately in [`CREDITS.md`](CREDITS.md).

All of these libraries are license-compatible with distributing AdaptKey under the GPLv3.

## Runtime dependencies (shipped in the app)

| Library | Version | License |
|---|---|---|
| androidx.core:core-ktx | 1.15.0 | Apache License 2.0 |
| androidx.appcompat:appcompat | 1.7.0 | Apache License 2.0 |
| com.google.android.material:material | 1.12.0 | Apache License 2.0 |
| androidx.preference:preference-ktx | 1.2.1 | Apache License 2.0 |
| Fetchling: Download Bridge Contract (`app/src/main/aidl/`) and demo client (`BridgeClient.kt`, `PartialFile.kt` in `download/bridge/`) | 1.0.0 | Apache License 2.0 |
| ggml-org llama.cpp (vendored source, `app/src/main/cpp/llama.cpp/`) | 1.1.1 | MIT License |

The Kotlin standard library (JetBrains) is Apache License 2.0. The vendored llama.cpp sources build
the tier-3 mini-LLM's native runtime (`libadaptkey_llm.so`, the qwen3-model-transfer round) - built
from source by the app's own CMake/NDK build, no prebuilt binaries; the optional GGUF **model** is
not shipped with the app, it is provided by the user (the app has no internet permission) and is
Apache-2.0 (see [`CREDITS.md`](CREDITS.md)). The ONNX Runtime dependency of the former SmolLM2 stack
left with that stack's removal.

## Test-only dependencies (not shipped)

| Library | Version | License |
|---|---|---|
| org.junit.jupiter:junit-jupiter | 5.11.3 | Eclipse Public License 2.0 |
| org.junit.platform:junit-platform-launcher | 1.11.3 | Eclipse Public License 2.0 |

## License texts

- Apache License 2.0 — https://www.apache.org/licenses/LICENSE-2.0
- MIT License — https://opensource.org/license/mit
- Eclipse Public License 2.0 — https://www.eclipse.org/legal/epl-2.0/
- GNU GPL v3 — see [`LICENSE`](LICENSE)
