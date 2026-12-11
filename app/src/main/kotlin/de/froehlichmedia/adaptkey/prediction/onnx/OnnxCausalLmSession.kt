// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.onnx

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteOrder
import java.nio.LongBuffer
import java.nio.ShortBuffer

/**
 * Greedy autoregressive decoder for the tier-3 SmolLM2 ONNX graph (§9), on ONNX Runtime.
 *
 * The exported graph is a decoder-with-past: inputs `input_ids`, `attention_mask`, `position_ids` and
 * `past_key_values.{0..L-1}.key/value`; outputs `logits` and `present.{0..L-1}.key/value` (Llama, 32
 * layers, GQA 5 KV-heads, head-dim 64, **fp16** KV-cache and logits). Each step feeds the previous
 * step's `present.*` tensors straight back as `past_key_values.*`, so the fp16 KV cache is only ever
 * shuttled, never read/converted on the JVM — only the last-position logits are read (fp16→float) to
 * pick the greedy argmax.
 *
 * **D-641 finding 6 (device):** this q4f16 export REQUIRES an explicit `position_ids` input — its
 * RotaryEmbedding node reads it directly (the device log: "Missing Input: position_ids"), unlike the
 * export this class was first written against (whose KDoc claimed no such input). `position_ids` is
 * therefore built per step as the absolute positions of the current tokens (`pastLength + i`,
 * aligned with `input_ids`' own sequence length) and fed alongside them. `attention_mask` and
 * `position_ids` are only attached when the graph actually declares them, so other export variants
 * keep working unchanged.
 *
 * **Device-only / runtime-unverified:** this environment has no emulator and no ONNX runtime, so this is
 * only compile-checked here. Tensor lifecycle, the empty-past shape and the fp16 logits read must be
 * validated on a real device; iterate against device logs.
 */
class OnnxCausalLmSession(modelPath: String) : AutoCloseable {
    
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val session: OrtSession = env.createSession(modelPath, OrtSession.SessionOptions())
    private val inputNames: Set<String> = session.inputNames
    // D-641 finding 11 (device): the architecture is DERIVED from the session's own metadata, not
    // hardcoded - the 360M constants (32 layers, 5 KV heads) would have broken the 1.7B swap. The
    // description travels in the provider-build log line for the device-side verification.
    private val architecture: DerivedArchitecture = run {
        val inputInfo = session.inputInfo
        deriveArchitecture(inputNames) { name ->
            (inputInfo[name]?.info as? ai.onnxruntime.TensorInfo)?.shape
        }
    }
    private val logitsHalfPrecision: Boolean = run {
        val info = session.getOutputInfo()["logits"]?.info as? ai.onnxruntime.TensorInfo
        info?.type == OnnxJavaType.FLOAT16
    }
    
    /** D-641 finding 11: the derived architecture, for the provider-build diagnostic line. */
    val architectureInfo: String
        get() = "layers=${architecture.layers} kvHeads=${architecture.kvHeads} headDim=${architecture.headDim}"
    
    /**
     * Greedily generates continuation tokens for [promptIds].
     *
     * @param promptIds the prompt token ids
     * @param maxNewTokens the maximum number of tokens to generate
     * @param stopIds token ids that end generation (e.g. eos) when produced
     * @param earlyStop optional shape check over the generated ids so far - called after every token;
     *        returning true ends the run early (D-641 finding 9: the next-word answer shape is
     *        satisfied long before the token budget drains, and draining it was the reported ~2 s)
     * @return the generated token ids (excluding the prompt)
     */
    fun generate(
        promptIds: IntArray,
        maxNewTokens: Int,
        stopIds: Set<Int>,
        earlyStop: ((IntArray) -> Boolean)? = null
    ): IntArray {
        val generated = ArrayList<Int>(maxNewTokens)
        var currentIds = LongArray(promptIds.size) { promptIds[it].toLong() }
        var pastLength = 0
        var pastResult: OrtSession.Result? = null
        var pastKv: Map<String, OnnxTensor>? = null
        try {
            for (step in 0 until maxNewTokens) {
                val seqLen = currentIds.size
                val totalLength = pastLength + seqLen
                val inputs = HashMap<String, OnnxTensor>()
                val idsTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(currentIds), longArrayOf(1, seqLen.toLong()))
                val maskTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(LongArray(totalLength) { 1L }), longArrayOf(1, totalLength.toLong()))
                val positionTensor = OnnxTensor.createTensor(env, LongBuffer.wrap(positionIds(pastLength, seqLen)), longArrayOf(1, seqLen.toLong()))
                inputs["input_ids"] = idsTensor
                if ("attention_mask" in inputNames) {
                    inputs["attention_mask"] = maskTensor
                }
                if ("position_ids" in inputNames) {
                    inputs["position_ids"] = positionTensor
                }
                val freshEmptyPast = ArrayList<OnnxTensor>()
                if (pastKv == null) {
                    for (layer in 0 until architecture.layers) {
                        val key = emptyKvTensor()
                        val value = emptyKvTensor()
                        inputs["past_key_values.$layer.key"] = key
                        inputs["past_key_values.$layer.value"] = value
                        freshEmptyPast.add(key)
                        freshEmptyPast.add(value)
                    }
                } else {
                    inputs.putAll(pastKv)
                }
                
                val result = session.run(inputs)
                val nextToken = argmaxLastLogit(result.get("logits").get() as OnnxTensor, seqLen, logitsHalfPrecision)
                
                idsTensor.close()
                maskTensor.close()
                positionTensor.close()
                freshEmptyPast.forEach { it.close() }
                pastResult?.close()
                
                val nextPast = HashMap<String, OnnxTensor>(architecture.layers * 2)
                for (layer in 0 until architecture.layers) {
                    nextPast["past_key_values.$layer.key"] = result.get("present.$layer.key").get() as OnnxTensor
                    nextPast["past_key_values.$layer.value"] = result.get("present.$layer.value").get() as OnnxTensor
                }
                pastKv = nextPast
                pastResult = result
                pastLength = totalLength
                
                generated.add(nextToken)
                if (nextToken in stopIds) {
                    break
                }
                if (earlyStop != null && earlyStop(generated.toIntArray())) {
                    break
                }
                currentIds = longArrayOf(nextToken.toLong())
            }
        } finally {
            pastResult?.close()
        }
        return generated.toIntArray()
    }
    
    private fun emptyKvTensor(): OnnxTensor {
        val shape = longArrayOf(1, architecture.kvHeads.toLong(), 0, architecture.headDim.toLong())
        return OnnxTensor.createTensor(env, ShortBuffer.wrap(ShortArray(0)), shape, OnnxJavaType.FLOAT16)
    }
    
    /**
     * Argmax over the vocabulary of the last position of a `[1, seqLen, vocab]` logits tensor,
     * dtype-aware (finding 7: this export's logits are FLOAT32; older assumptions read fp16 shorts,
     * which doubled the apparent vocabulary and produced out-of-range token ids). Pure in [argmax],
     * so both dtype paths are testable without a runtime.
     */
    private fun argmaxLastLogit(logits: OnnxTensor, seqLen: Int, halfPrecision: Boolean): Int {
        return argmax(logits.byteBuffer.order(ByteOrder.LITTLE_ENDIAN), seqLen, halfPrecision)
    }
    
    override fun close() {
        session.close()
        // env is a shared process-wide singleton; do not close it here.
    }
    
    companion object {
        
        // D-641 finding 11: legacy fallbacks when the metadata does not carry concrete dims (the
        // original 360M values) - the derivation reads them from the session wherever declared.
        private const val FALLBACK_LAYERS = 32
        private const val FALLBACK_KV_HEADS = 5
        private const val FALLBACK_HEAD_DIM = 64
        
        private val PAST_KEY_INPUT = Regex("past_key_values\\.(\\d+)\\.key")
        
        /**
         * The `position_ids` values of the current step (finding 6): the ABSOLUTE positions of the
         * current tokens inside the whole sequence - the first step is the full prompt (0..n-1), a
         * decode step with the KV cache advanced is the single new token at `pastLength`. Pure for the
         * pin; the device's RotaryEmbedding node reads exactly these.
         */
        internal fun positionIds(pastLength: Int, seqLen: Int): LongArray =
            LongArray(seqLen) { (pastLength + it).toLong() }
        
        /**
         * D-641 finding 11: derives the model architecture from the session metadata - the layer count
         * from the `past_key_values.N.key` input family and the KV-head/head-dim dims from the declared
         * shape of the first key input (the sequence dim stays symbolic, the others are concrete).
         * Pure via the [shapeOf] callback for the pin; unknown dims fall back to the original 360M
         * values. This is what makes the session model-agnostic: a 1.7B swap derives its own
         * architecture instead of inheriting the 360M constants.
         */
        internal fun deriveArchitecture(
            inputNames: Set<String>,
            shapeOf: (String) -> LongArray?
        ): DerivedArchitecture {
            val layers = inputNames.mapNotNull { name ->
                PAST_KEY_INPUT.matchEntire(name)?.groupValues?.get(1)?.toIntOrNull()
            }.maxOrNull()?.plus(1) ?: FALLBACK_LAYERS
            val shape = shapeOf("past_key_values.0.key")
            val kvHeads = shape?.getOrNull(1)?.takeIf { it > 0 }?.toInt() ?: FALLBACK_KV_HEADS
            val headDim = shape?.getOrNull(3)?.takeIf { it > 0 }?.toInt() ?: FALLBACK_HEAD_DIM
            return DerivedArchitecture(layers, kvHeads, headDim)
        }
        
        internal data class DerivedArchitecture(val layers: Int, val kvHeads: Int, val headDim: Int)
        
        /**
         * D-641 finding 7: the dtype-aware argmax over the last position of a `[1, seqLen, vocab]`
         * logits buffer. FLOAT16 reads fp16 shorts via [Fp16.toFloat]; FLOAT32 reads plain floats -
         * the device's q4f16 export outputs FLOAT32, and reading those bits as fp16 shorts doubled
         * the apparent vocabulary and produced out-of-range token ids. Pure for the pin.
         */
        internal fun argmax(buffer: java.nio.ByteBuffer, seqLen: Int, halfPrecision: Boolean): Int {
            buffer.order(ByteOrder.LITTLE_ENDIAN)
            return if (halfPrecision) {
                val halves = buffer.asShortBuffer()
                val vocab = halves.capacity() / seqLen
                val base = (seqLen - 1) * vocab
                var bestIndex = 0
                var bestValue = Float.NEGATIVE_INFINITY
                for (i in 0 until vocab) {
                    val value = Fp16.toFloat(halves.get(base + i))
                    if (value > bestValue) {
                        bestValue = value
                        bestIndex = i
                    }
                }
                bestIndex
            } else {
                val floats = buffer.asFloatBuffer()
                val vocab = floats.capacity() / seqLen
                val base = (seqLen - 1) * vocab
                var bestIndex = 0
                var bestValue = Float.NEGATIVE_INFINITY
                for (i in 0 until vocab) {
                    val value = floats.get(base + i)
                    if (value > bestValue) {
                        bestValue = value
                        bestIndex = i
                    }
                }
                bestIndex
            }
        }
    }
}
