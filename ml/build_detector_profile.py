import colorsys
import json
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
TRAIN_DIR = ROOT / "dataset" / "raw" / "cropimages" / "dataset" / "train"
ASSETS_DIR = ROOT / "app" / "src" / "main" / "assets"
PROFILE_PATH = ASSETS_DIR / "detector_profile.json"
LABELS_PATH = ASSETS_DIR / "labels.txt"

IMAGE_SIZE = 224
SUPPORTED_EXTENSIONS = {".jpg", ".jpeg", ".png", ".bmp", ".webp"}


def list_images(folder: Path):
    return sorted(
        p for p in folder.rglob("*")
        if p.is_file() and p.suffix.lower() in SUPPORTED_EXTENSIONS
    )


def center_crop_square(image: Image.Image) -> Image.Image:
    width, height = image.size
    size = min(width, height)
    left = (width - size) // 2
    top = (height - size) // 2
    return image.crop((left, top, left + size, top + size))


def extract_features(image_path: Path):
    with Image.open(image_path) as image:
        image = image.convert("RGB")
        image = center_crop_square(image)
        image = image.resize((IMAGE_SIZE, IMAGE_SIZE), Image.BILINEAR)
        pixels = image.load()
        width, height = image.size

    total = width * height
    green = 0
    brown = 0
    yellow = 0
    dark = 0

    for y in range(height):
        for x in range(width):
            r, g, b = pixels[x, y]
            h, s, v = colorsys.rgb_to_hsv(r / 255.0, g / 255.0, b / 255.0)
            h *= 360.0

            if v < 0.22:
                dark += 1
            if s > 0.2 and v > 0.2 and 70.0 <= h <= 170.0:
                green += 1
            if s > 0.2 and v > 0.18 and 8.0 <= h <= 35.0:
                brown += 1
            if s > 0.18 and v > 0.25 and 35.0 <= h <= 70.0:
                yellow += 1

    return [
        green / total,
        brown / total,
        yellow / total,
        dark / total,
    ]


def average(vectors):
    if not vectors:
        return [0.0, 0.0, 0.0, 0.0]
    count = float(len(vectors))
    dims = len(vectors[0])
    return [sum(vector[i] for vector in vectors) / count for i in range(dims)]


def to_display_label(raw_label: str) -> str:
    words = raw_label.replace("_", " ").split()
    return " ".join(word.capitalize() for word in words)


def detect_crop_type(raw_label: str) -> str:
    lower = raw_label.lower()
    if "banana" in lower:
        return "Banana"
    if "brinjal" in lower:
        return "Brinjal"
    if "cotton" in lower:
        return "Cotton"
    if "maize" in lower or "corn" in lower:
        return "Maize"
    return "Unknown"


def main():
    if not TRAIN_DIR.exists():
        raise FileNotFoundError(f"Training folder not found: {TRAIN_DIR}")

    class_dirs = sorted(path for path in TRAIN_DIR.iterdir() if path.is_dir())
    if not class_dirs:
        raise RuntimeError(f"No class folders found in: {TRAIN_DIR}")

    classes = []
    labels = []

    for class_dir in class_dirs:
        label = class_dir.name
        image_paths = list_images(class_dir)
        if not image_paths:
            continue

        features = []
        skipped = 0
        for image_path in image_paths:
            try:
                features.append(extract_features(image_path))
            except Exception:
                skipped += 1

        if not features:
            continue

        classes.append({
            "label": label,
            "displayLabel": to_display_label(label),
            "cropType": detect_crop_type(label),
            "samples": len(features),
            "skipped": skipped,
            "centroid": average(features),
        })
        labels.append(label)

    if not classes:
        raise RuntimeError("No valid classes were built from dataset images.")

    ASSETS_DIR.mkdir(parents=True, exist_ok=True)

    profile = {
        "version": 1,
        "source": str(TRAIN_DIR.relative_to(ROOT)),
        "featureOrder": ["green", "brown", "yellow", "dark"],
        "classCount": len(classes),
        "classes": classes,
    }

    PROFILE_PATH.write_text(json.dumps(profile, indent=2), encoding="utf-8")
    LABELS_PATH.write_text("\n".join(labels) + "\n", encoding="utf-8")

    print(f"Built detector profile for {len(classes)} classes.")
    for item in classes:
        print(f"- {item['label']}: samples={item['samples']} skipped={item['skipped']}")
    print(f"Saved profile: {PROFILE_PATH}")
    print(f"Saved labels: {LABELS_PATH}")


if __name__ == "__main__":
    main()