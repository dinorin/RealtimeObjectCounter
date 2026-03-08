# Real-time Object Counter

Android app nhận diện và đếm object theo thời gian thực từ camera, sử dụng YOLOv8 + TensorFlow Lite.

---

## Tính năng

- Camera preview full-screen với CameraX
- Nhận diện 80 loại object (COCO dataset) theo thời gian thực
- Bounding box với label và confidence trên từng object
- Đếm tổng số object và phân loại theo từng class
- Hiển thị FPS
- Hỗ trợ flip camera trước/sau

## Tech Stack

| | |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Camera | CameraX 1.4.1 |
| ML Runtime | Google AI Edge LiteRT 1.0.1 |
| Model | YOLOv8n float32 TFLite |
| Architecture | MVVM (AndroidViewModel + StateFlow) |

## Model

Model sử dụng: **YOLOv8n float32 TFLite** — nhận diện 80 class theo chuẩn COCO.

- Hugging Face: [squantumengine/yolov8_saved_model](https://huggingface.co/squantumengine/yolov8_saved_model)
- File: `yolov8n_float32.tflite` (~12.8 MB)
- Input: `[1, 640, 640, 3]` float32, normalized 0–1
- Output: `[1, 84, 8400]` — `[cx, cy, w, h, score_cls0..cls79]`

Tải model về thư mục `app/src/main/assets/`:

```bash
curl -L -o app/src/main/assets/Yolo-v8-Detection.tflite \
  "https://huggingface.co/squantumengine/yolov8_saved_model/resolve/main/yolov8n_float32.tflite"
```

## Cấu trúc project

```
app/src/main/
├── assets/
│   └── Yolo-v8-Detection.tflite
└── java/com/dinorin/realtimeobjectcounter/
    ├── MainActivity.kt
    ├── MainViewModel.kt          # State + ImageAnalysis.Analyzer
    ├── ObjectDetector.kt         # TFLite wrapper, NMS, COCO labels
    ├── data/
    │   └── DetectionResult.kt
    └── ui/
        ├── MainScreen.kt         # Camera screen + permission flow
        ├── components/
        │   ├── CameraPreviewView.kt
        │   ├── BoundingBoxOverlay.kt
        │   └── ObjectCountPanel.kt
        └── theme/
            ├── Color.kt
            ├── Theme.kt
            └── Type.kt
```

## Yêu cầu

- Android 7.0+ (API 24)
- Camera

## Build

```bash
./gradlew assembleDebug
```

## Thresholds

Chỉnh trong `ObjectDetector.kt`:

```kotlin
private const val CONF_THRESH = 0.30f  // confidence tối thiểu
private const val IOU_THRESH  = 0.45f  // NMS IoU threshold
private const val MAX_RESULTS = 25     // số object tối đa hiển thị
```
