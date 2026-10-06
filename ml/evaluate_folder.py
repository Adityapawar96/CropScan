import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image
from sklearn.metrics import classification_report, confusion_matrix
import tensorflow as tf

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_ARTIFACT_DIR = ROOT / "ml" / "artifacts"
DEFAULT_EVAL_ROOT = ROOT / "dataset" / "raw" / "cropimages" / "dataset" / "val"

SUPPORTED_EXTENSIONS = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}


def parse_args():
    parser = argparse.ArgumentParser(description="Evaluate detector on a folder of class subfolders.")
    parser.add_argument("--artifact-dir", type=Path, default=DEFAULT_ARTIFACT_DIR)
    parser.add_argument("--eval-root", type=Path, default=DEFAULT_EVAL_ROOT)
    parser.add_argument("--runtime", choices=["tflite", "keras"], default="tflite")
    parser.add_argument("--output-json", type=Path, default=ROOT / "ml" / "artifacts" / "folder_eval.json")
    return parser.parse_args()


def center_crop_square(image: Image.Image) -> Image.Image:
    width, height = image.size
    size = min(width, height)
    left = (width - size) // 2
    top = (height - size) // 2
    return image.crop((left, top, left + size, top + size))


def preprocess_image(image_path: Path, image_size: int) -> np.ndarray:
    with Image.open(image_path) as image:
        image = image.convert("RGB")
        image = center_crop_square(image)
        image = image.resize((image_size, image_size), Image.BILINEAR)
    arr = np.asarray(image, dtype=np.float32)
    arr = tf.keras.applications.efficientnet.preprocess_input(arr)
    return np.expand_dims(arr, axis=0)


def list_labeled_images(eval_root: Path):
    pairs = []
    for class_dir in sorted([d for d in eval_root.iterdir() if d.is_dir()]):
        for image_path in sorted(class_dir.rglob("*")):
            if image_path.is_file() and image_path.suffix.lower() in SUPPORTED_EXTENSIONS:
                pairs.append((class_dir.name, image_path))
    return pairs


def load_artifacts(artifact_dir: Path):
    labels_path = artifact_dir / "labels.txt"
    metadata_path = artifact_dir / "model_metadata.json"

    labels = [line.strip() for line in labels_path.read_text(encoding="utf-8").splitlines() if line.strip()]
    metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
    image_size = int(metadata.get("image_size", 224))
    return labels, image_size


def predict_with_tflite(interpreter, input_tensor):
    input_details = interpreter.get_input_details()[0]
    output_details = interpreter.get_output_details()[0]

    input_data = input_tensor.astype(input_details["dtype"])
    interpreter.set_tensor(input_details["index"], input_data)
    interpreter.invoke()

    output = interpreter.get_tensor(output_details["index"])[0]
    output = np.asarray(output, dtype=np.float32)
    score_sum = float(np.sum(output))
    if score_sum > 0:
        output = output / score_sum
    return output


def to_serializable(value):
    if isinstance(value, dict):
        return {str(k): to_serializable(v) for k, v in value.items()}
    if isinstance(value, (list, tuple)):
        return [to_serializable(v) for v in value]
    if isinstance(value, np.ndarray):
        return value.tolist()
    if isinstance(value, (np.floating, np.integer)):
        return value.item()
    return value


def main():
    args = parse_args()

    labels, image_size = load_artifacts(args.artifact_dir)
    label_to_idx = {label: idx for idx, label in enumerate(labels)}

    image_pairs = list_labeled_images(args.eval_root)
    if not image_pairs:
        raise RuntimeError(f"No images found under: {args.eval_root}")

    y_true = []
    y_pred = []

    keras_model = None
    tflite_interpreter = None

    if args.runtime == "keras":
        keras_model = tf.keras.models.load_model(args.artifact_dir / "model.keras")
    else:
        tflite_interpreter = tf.lite.Interpreter(model_path=str(args.artifact_dir / "model.tflite"))
        tflite_interpreter.allocate_tensors()

    for true_label, image_path in image_pairs:
        if true_label not in label_to_idx:
            continue

        input_tensor = preprocess_image(image_path, image_size)

        if keras_model is not None:
            probs = keras_model.predict(input_tensor, verbose=0)[0]
        else:
            probs = predict_with_tflite(tflite_interpreter, input_tensor)

        pred_idx = int(np.argmax(probs))
        y_true.append(label_to_idx[true_label])
        y_pred.append(pred_idx)

    y_true = np.array(y_true, dtype=np.int32)
    y_pred = np.array(y_pred, dtype=np.int32)

    accuracy = float((y_true == y_pred).mean()) if len(y_true) else 0.0
    conf = confusion_matrix(y_true, y_pred, labels=np.arange(len(labels))).tolist()
    report = classification_report(
        y_true,
        y_pred,
        labels=np.arange(len(labels)),
        target_names=labels,
        output_dict=True,
        zero_division=0,
    )

    result = {
        "runtime": args.runtime,
        "eval_root": str(args.eval_root),
        "artifact_dir": str(args.artifact_dir),
        "image_count": int(len(y_true)),
        "accuracy": accuracy,
        "labels": labels,
        "confusion_matrix": conf,
        "classification_report": report,
    }

    args.output_json.parent.mkdir(parents=True, exist_ok=True)
    args.output_json.write_text(json.dumps(to_serializable(result), indent=2), encoding="utf-8")

    print(f"Evaluated {len(y_true)} images")
    print(f"Accuracy: {accuracy:.4f}")
    print(f"Output: {args.output_json}")


if __name__ == "__main__":
    main()
