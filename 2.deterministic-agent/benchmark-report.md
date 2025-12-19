# Benchmark Report

**Case:** case-001
**Date:** 2025-12-19T12:56:44.226611

---

## Summary

| Model | Duration (ms) | Input Tokens | Output Tokens | Speed (tok/s) | Quality Score | Improvement | Status |
|-------|---------------|--------------|---------------|---------------|---------------|-------------|--------|
| qwen2.5:7b | 59789 | 273 | 459 | 7.68 | 100/100 | 77.34% | ✅ PASS |
| llama3.1:8b | 37192 | 233 | 285 | 7.66 | 100/100 | 83.95% | ✅ PASS |

## Detailed Results

### qwen2.5:7b

- **Duration:** 59789 ms
- **Input Tokens:** 273
- **Output Tokens:** 459
- **Speed:** 7.68 tokens/sec
- **Quality Score:** 100/100
- **Cost Improvement:** 77.34%
- **Success:** ✅ Yes

### llama3.1:8b

- **Duration:** 37192 ms
- **Input Tokens:** 233
- **Output Tokens:** 285
- **Speed:** 7.66 tokens/sec
- **Quality Score:** 100/100
- **Cost Improvement:** 83.95%
- **Success:** ✅ Yes

## Performance Comparison

**Fastest model:** llama3.1:8b (37192 ms)

- qwen2.5:7b is 1.61x slower than llama3.1:8b
