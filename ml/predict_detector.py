import argparse
import json
from pathlib import Path

import numpy as np
from PIL import Image

import tensorflow as tf

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_ARTIFACT_DIR = ROOT / "ml" / "artifacts"


def parse_args():
    parser = argparse.ArgumentParser(description="Run standalone prediction using Keras or TFLite model.")
    parser.add_argument("image", type=Path, help="Path to input image")
    parser.add_argument(
        "--artifact-dir",
        type=Path,
        default=DEFAULT_ARTIFACT_DIR,
        help="Directory containing model, labels, and metadata",
    )
    parser.add_argument("--top-k", type=int, default=3)
    parser.add_argument(
        "--runtime",
        choices=["keras", "tflite"],
        default="tflite",
        help="Inference runtime",
    )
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

    image_array = np.asarray(image, dtype=np.float32)
    image_array = tf.keras.applications.efficientnet.preprocess_input(image_array)
    return np.expand_dims(image_array, axis=0)


def load_artifacts(artifact_dir: Path):
    labels_path = artifact_dir / "labels.txt"
    metadata_path = artifact_dir / "model_metadata.json"

    if not labels_path.exists() or not metadata_path.exists():
        raise FileNotFoundError("Missing labels.txt or model_metadata.json in artifact directory")

    labels = [line.strip() for line in labels_path.read_text(encoding="utf-8").splitlines() if line.strip()]
    metadata = json.loads(metadata_path.read_text(encoding="utf-8"))
    image_size = int(metadata.get("image_size", 224))

    return labels, image_size


def predict_keras(input_tensor: np.ndarray, artifact_dir: Path) -> np.ndarray:
    model_path = artifact_dir / "model.keras"
    if not model_path.exists():
        raise FileNotFoundError(f"Missing keras model: {model_path}")
    model = tf.keras.models.load_model(model_path)
    output = model.predict(input_tensor, verbose=0)
    return output[0]


def predict_tflite(input_tensor: np.ndarray, artifact_dir: Path) -> np.ndarray:
    model_path = artifact_dir / "model.tflite"
    if not model_path.exists():
        raise FileNotFoundError(f"Missing TFLite model: {model_path}")

    interpreter = tf.lite.Interpreter(model_path=str(model_path))
    interpreter.allocate_tensors()

    input_details = interpreter.get_input_details()[0]
    output_details = interpreter.get_output_details()[0]

    resized_input = input_tensor.astype(input_details["dtype"])
    interpreter.set_tensor(input_details["index"], resized_input)
    interpreter.invoke()

    output = interpreter.get_tensor(output_details["index"])[0]
    output = np.asarray(output, dtype=np.float32)

    total = float(np.sum(output))
    if total > 0:
        output = output / total

    return output


def print_topk(probabilities: np.ndarray, labels, top_k: int):
    top_k = max(1, min(top_k, len(labels)))
    indices = np.argsort(probabilities)[-top_k:][::-1]

    print("Predictions:")
    for rank, idx in enumerate(indices, start=1):
        confidence = float(probabilities[idx]) * 100.0
        print(f"{rank}. {labels[idx]} - {confidence:.2f}%")


def main():
    args = parse_args()
    labels, image_size = load_artifacts(args.artifact_dir)

    if not args.image.exists():
        raise FileNotFoundError(f"Image not found: {args.image}")

    input_tensor = preprocess_image(args.image, image_size=image_size)

    if args.runtime == "keras":
        probabilities = predict_keras(input_tensor, args.artifact_dir)
    else:
        probabilities = predict_tflite(input_tensor, args.artifact_dir)

    print_topk(probabilities, labels, args.top_k)


if __name__ == "__main__":
    main()
