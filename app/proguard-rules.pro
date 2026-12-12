# Keep the InputMethodService and its public entry points referenced from the manifest / XML.
-keep class de.froehlichmedia.adaptkey.AdaptKeyService { *; }
-keep class de.froehlichmedia.adaptkey.settings.SettingsActivity { *; }

# D-482: R8 is enabled for the release build at F-Droid's request, as shrinking + optimisation only.
# Names stay readable: no renaming means JNI/name lookups cannot break and the in-app diagnostic log stays
# legible (this is a free-software app, nothing to hide).
-dontobfuscate

# The qwen3-model-transfer round (M5) removed the ONNX Runtime stack entirely: the tier-3 mini-LLM runs
# on the vendored llama.cpp (a shared library behind the own thin JNI layer, with no Java-side reflection),
# so neither the former ai.onnxruntime.** keep rule nor the finding-2 keep rule for the shrink-fragile
# prediction.onnx pipeline has anything left to keep. The surviving prediction.onnx classes
# (Tier3ModelInstaller/Storage/RuntimeState - the format-agnostic model infrastructure) are normally
# reachable from the kept service and need no rule of their own.
