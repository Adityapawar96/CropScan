# CropScan - Crop Disease Detection System

Android Studio Java project scaffold for crop disease detection with complete UI, authentication flow, camera capture, local Room persistence, and Firestore sync placeholders.

## Important setup

1. Add your Firebase project configuration file:
   - Place `google-services.json` inside `app/`
2. Replace placeholder web client id in [app/src/main/res/values/strings.xml](app/src/main/res/values/strings.xml#L1):
   - `default_web_client_id`
3. Sync Gradle and run.

## Implemented modules

- Splash, Login, Register, Forgot Password, Home, Scan, Result, History, Profile, Edit Profile
- Firebase Auth (Email/Password + Google Sign-In)
- Firestore user/scans mapping
- Room local database with repository pattern
- CameraX image capture + gallery picker
- Bottom navigation and Activity-based navigation
- Offline banner and basic unsynced scan sync workflow

## Cloud structure

- `users/{uid}`
- `users/{uid}/scans/{scanId}`

## Local structure

- `scan_records`
- `user_profile`

## Standalone Python Detection (Restarted)

This restart keeps model development fully separate from Android. Train and validate in Python first, then attach only final artifacts later.

Dataset location:
- `dataset/raw/cropimages/dataset/train/<class_name>/*`
- `dataset/raw/cropimages/dataset/val/<class_name>/*`

Recommended environment:
- 64-bit Python 3.11 virtual environment

Setup:
1. `py -3.11 -m venv .venv311`
2. `\.venv311\Scripts\python.exe -m pip install -r ml/requirements.txt`

Train high-accuracy detector:
1. `\.venv311\Scripts\python.exe ml/train_tflite.py`
2. Optional tuning example:
   - `\.venv311\Scripts\python.exe ml/train_tflite.py --img-size 260 --batch-size 12 --warmup-epochs 12 --finetune-epochs 26`

Run standalone prediction:
1. `\.venv311\Scripts\python.exe ml/predict_detector.py path\to\leaf.jpg --runtime tflite --top-k 3`
2. Or evaluate with Keras model:
   - `\.venv311\Scripts\python.exe ml/predict_detector.py path\to\leaf.jpg --runtime keras --top-k 3`

Run automatic sweep (multiple training configs, keep best):
1. `\.venv311\Scripts\python.exe ml/sweep_train.py`
2. Sweep summary is saved in `ml/sweeps/sweep_summary.json`

Run focused training for hard classes (Brinjal confusion):
1. `\.venv311\Scripts\python.exe ml/train_tflite.py --output-dir ml/experiments/focus_brinjal --use-class-weights --focus-classes Brinjal_Healthy,Brinjal_leaf_spot --focus-multiplier 2.0 --warmup-epochs 12 --finetune-epochs 20`
2. Evaluate it:
   - `\.venv311\Scripts\python.exe ml/evaluate_folder.py --runtime tflite --artifact-dir ml/experiments/focus_brinjal --output-json ml/experiments/focus_brinjal/folder_eval.json`

Run full-folder evaluation:
1. `\.venv311\Scripts\python.exe ml/evaluate_folder.py --runtime tflite`
2. Evaluation JSON is saved in `ml/artifacts/folder_eval.json`

Generated artifacts (separate from Android):
- `ml/artifacts/model.keras`
- `ml/artifacts/model.tflite`
- `ml/artifacts/labels.txt`
- `ml/artifacts/model_metadata.json`
- `ml/artifacts/training_metrics.json`

Goal of this workflow:
- Improve prediction quality before Android integration.
- Verify top-1 and top-3 accuracy from `training_metrics.json`.
- Integrate only after metrics are acceptable.
