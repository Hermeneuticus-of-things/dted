# Stare Accelerare Hardware — CPU / NPU / GPU (`D&Ted Android`)

## 1. Principiu de onestitate în UI (corectat în `v0.6.38`)
- NNAPI este depreciat în Android 15+, iar ONNX Runtime poate delega silențios operațiile nesuportate către CPU.
- Aplicația **nu mai afișează „NPU activ”** doar pentru că a fost solicitat `nnapi`.
- `LocalWhisperEngine.SharedRecognizer.currentTelemetry(context)` raportează distinct:
  - `requestedProvider` (`cpu` / `nnapi`)
  - `initializedProvider` (`cpu` / `nnapi`)
  - `confirmedExecution` (`CPU (6 fire)` sau `neconfirmată (NNAPI solicitat · posibil mixt/CPU)`)
  - `didFallbackToCpu` + `fallbackReason`
  - `lastDecodeMs`

## 2. Dispozitiv real verificat (`vivo V2454DA`)
- **SoC**: Qualcomm Snapdragon 8 Elite (`SM8750`), 8 nuclee `arm64-v8a`
- **OS**: Android 17 (SDK 37)
- **Backend confirmat implicit**: `CPU (6 fire)` via `sherpa-onnx 2.0.3` (`libonnxruntime.so`)
- **Execuție NNAPI / NPU**: **neconfirmată** ca execuție pură NPU în `sherpa-onnx` standard; suportul NPU dedicat necesită backend-uri specifice platformei (Qualcomm QNN / Rockchip RKNN — nu sunt incluse în pachetul generic `sherpa-onnx-2.0.3.aar`).
- **Recomandare implicită**: `CPU (6 fire · confirmat)` rămâne implicit până la validarea unui backend QNN confirmat.
