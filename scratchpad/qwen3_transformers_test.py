# -*- coding: utf-8 -*-
"""The reference-implementation test for Qwen/Qwen3-0.6B-Base: greedy generation
for the device-log prompts, plus a tokenizer round-trip. No GGUF in the path."""
import torch
from transformers import AutoModelForCausalLM, AutoTokenizer

name = "Qwen/Qwen3-0.6B-Base"
tok = AutoTokenizer.from_pretrained(name)
model = AutoModelForCausalLM.from_pretrained(name, dtype=torch.float32)
model.eval()

print("== tokenizer round-trip ==")
for text in ["Der Anstrich eines grünen ", "The capital of France is", "Wir treffen uns am"]:
    ids = tok(text, add_special_tokens=False).input_ids
    rt = tok.decode(ids)
    print("  %r -> %d ids %s -> %r" % (text, len(ids), ids[:14], rt))
    print("     round-trip %s" % ("OK" if rt == text else "BROKEN"))

print("== greedy generation ==")
for text in ["Der Anstrich eines grünen ", "The capital of France is", "Die Hauptstadt von Frankreich ist", "Wir treffen uns am "]:
    ids = tok(text, return_tensors="pt").input_ids
    with torch.no_grad():
        out = model.generate(ids, max_new_tokens=20, do_sample=False)
    gen = tok.decode(out[0][ids.shape[1]:], skip_special_tokens=True)
    print("  %r -> %r" % (text, gen))
