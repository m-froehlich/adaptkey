# Keep the InputMethodService and its public entry points referenced from the manifest / XML.
-keep class de.froehlichmedia.adaptkey.AdaptKeyService { *; }
-keep class de.froehlichmedia.adaptkey.settings.SettingsActivity { *; }

# D-482: R8 is enabled for the release build at F-Droid's request, as shrinking + optimisation only.
# Names stay readable: no renaming means JNI/name lookups cannot break and the in-app diagnostic log stays
# legible (this is a free-software app, nothing to hide).
-dontobfuscate

# ONNX Runtime's native library looks Java classes, fields and methods up by name (JNI) and its AAR ships no
# consumer rules of its own, so shrinking must never touch it.
-keep class ai.onnxruntime.** { *; }

# D-641 device round finding 2 (2026-12-11): the tier-3 ONNX pipeline proved shrink-fragile on the device -
# the release build failed to LOAD de.froehlichmedia.adaptkey.prediction.onnx.BpeTokenizer (NoClassDefFoundError
# at the provider build, while the settings screen read the model FILE and said "Bereit"), so every word-end
# request died in the model=absent gate and the whole LLM stayed silent. The rebuild-from-commit APKs carry the
# class with a healthy dex entry, so the device failure cannot be pinned to one stripped class - which is
# exactly why the whole pipeline now gets the ai.onnxruntime treatment: it is a self-contained leaf behind the
# C-06 threshold and the model import, its classes are tiny against a 37 MB APK, and R8's shrink/merge freedom
# here buys nothing where one unloadable class silences the entire LLM. Keep every class and member verbatim.
-keep class de.froehlichmedia.adaptkey.prediction.onnx.** { *; }
