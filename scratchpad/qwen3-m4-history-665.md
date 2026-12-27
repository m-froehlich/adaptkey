FINAL - History §665 (M4)

## §665 - the model screen goes Qwen3: the GGUF import with magic validation, the automatic legacy cleanup and the honest texts (M4)

The model-transfer round's fourth milestone (doc/plan/qwen3-model-transfer.md, D-652) moved the
model screen onto the Qwen3 GGUF: the download button fetches the pinned mradermacher Q4_K_M
conversion of Qwen3-0.6B-Base (exactly 396,704,960 bytes ~378 MB, sha256
1c728e4fe4abb28cde33b59cd66396e62b2ef755f53db44cdb54e9655b863782, re-verified on Hugging Face -
200 with exactly that Content-Length). The plan's single download button (call 1) is reality: the
finding-11 second button and MODEL_URL_LARGE are gone, the 1.7B quality tier is a deliberate
post-release evaluation. The import validates the picked file BEFORE the long copy - one cheap
extra stream pass reading the GGUF format's own four-byte signature plus the picker-reported size
against a deliberately LOOSE floor (104,857,600 bytes, far under the pinned expectation and the
smallest sibling quant, so it only ever rejects garbage like truncated downloads or renamed text
files, never a legitimate model); a missing size report never blocks. A wrong file earns the
dedicated toast and nothing is installed. On success the legacy ONNX slot file leaves
automatically - the plan's user requirement made code: the ~273 MB / ~1.1 GB old files never
linger beside the new one; the freed bytes travel in the dedicated success toast and the plain
log line. The file layer carries the rename (MODEL_FILE = "model.gguf"; the old ONNX graph is now
LEGACY_MODEL_FILE "model.onnx", strictly removable leftovers), and the screen's status line shows
the migration hint while a legacy file sits beside an absent GGUF - the plan's migration text for
existing installs: download the GGUF (~378 MB), the old file is removed automatically and its
storage freed.

The strings round (32 locales) carried the plan's text-honesty duties: c06_model_intro and
onboarding_model_body say ~378 MB and name the Qwen3 GGUF, the intro carries the ~0.5 GB resident
memory sentence (the RAM hint); c06_model_details' family paragraph no longer credits the
mini-LLM with deriving a learned word's base form, part of speech and inflected forms - the
list-based heuristic does that job, honestly stated (the families-placement decision's condition
for the post-release cloze round to stay cleanly missing). Three new strings (the wrong-file
toast, the freed-bytes toast with the %1$s placeholder, the migration hint), one deleted
(download_large), all 32 files byte-precise via the scratchpad script (idempotent, CRLF layout
preserved, the details round touching only paragraph 3 of 6), the UiLocaleConsistencyTest's
same-names-same-placeholders contract green across the suite.

CREDITS.md gained the runtime-and-model section: llama.cpp v1.1.1 (MIT), vendored as source under
app/src/main/cpp/llama.cpp/ and built from source - no prebuilt binaries; the Qwen3-0.6B-Base
GGUF by mradermacher (Apache-2.0 through the documented base_model chain), user-downloaded like
the ONNX weights before it. AdaptKey-Progress's Release Channels prerequisites paragraph carries
the same addendum: the only F-Droid-recipe change remains M1's pinned NDK entering the Gradle
build.

Tests: Tier3ModelFilesTest +4 (the magic decisions including zip/ONNX/truncated/empty
rejections, the floor's garbage-vs-real-model boundary, the pinned exact byte count, the legacy
detection beside an absent GGUF), Tier3ModelInstallerTest +3 (clearLegacy removes the legacy file
and reports its bytes, leaves the GGUF slot untouched while sweeping the legacy .part, frees
nothing on an empty directory); the full suite green (debug variant, 0 failures) including the
locale-consistency contract. The device glance: 706 installs, the old model screen shows the
migration hint, the import takes the 378 MB GGUF, the freed-space toast reports the old file's
departure, and the keyboard's next show builds the llama provider over it. Push rides the user's
own git push.
