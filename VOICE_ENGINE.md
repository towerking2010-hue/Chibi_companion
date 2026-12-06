# Miko Natural Voice

Miko integrates the free Supertonic 3 multilingual offline TTS model through sherpa-onnx.

- Engine source/runtime: sherpa-onnx, Apache-2.0.
- Model weights: Supertonic OpenRAIL-M (review the model licence before redistribution).
- Miko integration code: repository licence.
- Supported language selection: English and Japanese (31 languages are supported by the upstream model).
- Model is downloaded on demand into app-private storage; it is not bundled into either APK.
- Five female speaker IDs are exposed as selectable voice presets; exact voice character should be auditioned on target devices.
- First model download requires internet; generation after download is local/offline.
- ARM64 and ARMv7 are intended to use the existing sherpa-onnx AAR and must both pass CI/device validation.

Open Miko → Voice settings to download and configure the model. Android system TTS remains the fallback when the model is unavailable or generation fails.
