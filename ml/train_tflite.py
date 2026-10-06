import argparse
import json
import os
import random
from pathlib import Path

import numpy as np
from sklearn.metrics import classification_report, confusion_matrix

os.environ.setdefault("TF_USE_LEGACY_KERAS", "1")
import tensorflow as tf

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_DATASET_ROOT = ROOT / "dataset" / "raw" / "cropimages" / "dataset"
DEFAULT_OUTPUT_DIR = ROOT / "ml" / "artifacts"

SEED = 42
AUTOTUNE = tf.data.AUTOTUNE


def parse_args():
    parser = argparse.ArgumentParser(
        description="Train a high-accuracy crop disease detector and export TFLite artifacts."
    )
    parser.add_argument("--dataset-root", type=Path, default=DEFAULT_DATASET_ROOT)
    parser.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT_DIR)
    parser.add_argument("--img-size", type=int, default=224)
    parser.add_argument("--batch-size", type=int, default=16)
    parser.add_argument("--warmup-epochs", type=int, default=10)
    parser.add_argument("--finetune-epochs", type=int, default=20)
    parser.add_argument("--dropout", type=float, default=0.30)
    parser.add_argument("--use-class-weights", action="store_true")
    parser.add_argument(
        "--focus-classes",
        type=str,
        default="",
        help="Comma-separated class names to emphasize during training",
    )
    parser.add_argument(
        "--focus-multiplier",
        type=float,
        default=1.5,
        help="Multiplier applied to class weights for focus classes",
    )
    return parser.parse_args()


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


def set_seed(seed: int):
    random.seed(seed)
    np.random.seed(seed)
    tf.random.set_seed(seed)


def check_dataset(dataset_root: Path):
    train_dir = dataset_root / "train"
    val_dir = dataset_root / "val"
    if not train_dir.exists() or not val_dir.exists():
        raise FileNotFoundError(f"Missing dataset folders: {train_dir} and/or {val_dir}")
    return train_dir, val_dir


def build_datasets(train_dir: Path, val_dir: Path, img_size: int, batch_size: int):
    train_ds = tf.keras.utils.image_dataset_from_directory(
        train_dir,
        label_mode="int",
        image_size=(img_size, img_size),
        batch_size=batch_size,
        shuffle=True,
        seed=SEED,
    )
    val_ds = tf.keras.utils.image_dataset_from_directory(
        val_dir,
        label_mode="int",
        image_size=(img_size, img_size),
        batch_size=batch_size,
        shuffle=False,
    )

    class_names = train_ds.class_names

    augmentation = tf.keras.Sequential(
        [
            tf.keras.layers.RandomFlip("horizontal"),
            tf.keras.layers.RandomRotation(0.08),
            tf.keras.layers.RandomZoom(0.18),
            tf.keras.layers.RandomContrast(0.18),
            tf.keras.layers.RandomTranslation(height_factor=0.08, width_factor=0.08),
        ],
        name="augmentation",
    )

    preprocess = tf.keras.applications.efficientnet.preprocess_input

    def preprocess_train(images, labels):
        images = tf.cast(images, tf.float32)
        images = augmentation(images, training=True)
        return preprocess(images), labels

    def preprocess_val(images, labels):
        images = tf.cast(images, tf.float32)
        return preprocess(images), labels

    train_ds = train_ds.map(preprocess_train, num_parallel_calls=AUTOTUNE).prefetch(AUTOTUNE)
    val_ds = val_ds.map(preprocess_val, num_parallel_calls=AUTOTUNE).prefetch(AUTOTUNE)
    return train_ds, val_ds, class_names


def build_class_weights(train_dir: Path, class_names, focus_classes, focus_multiplier: float):
    counts = {}
    for name in class_names:
        class_dir = train_dir / name
        if not class_dir.exists():
            counts[name] = 1
            continue
        image_count = sum(1 for p in class_dir.rglob("*") if p.is_file())
        counts[name] = max(1, image_count)

    max_count = float(max(counts.values()))
    class_weight = {}
    for idx, name in enumerate(class_names):
        weight = max_count / float(counts[name])
        if name in focus_classes:
            weight *= focus_multiplier
        class_weight[idx] = float(weight)
    return class_weight


def build_model(img_size: int, num_classes: int, dropout: float):
    inputs = tf.keras.Input(shape=(img_size, img_size, 3), name="image")

    base_model = tf.keras.applications.EfficientNetB0(
        include_top=False,
        weights="imagenet",
        input_tensor=inputs,
        pooling="avg",
    )
    base_model.trainable = False

    x = tf.keras.layers.BatchNormalization()(base_model.output)
    x = tf.keras.layers.Dropout(dropout)(x)
    outputs = tf.keras.layers.Dense(num_classes, activation="softmax", name="predictions")(x)

    model = tf.keras.Model(inputs=inputs, outputs=outputs, name="crop_disease_efficientnet_b0")
    return model, base_model


def compile_model(model: tf.keras.Model, learning_rate: float):
    model.compile(
        optimizer=tf.keras.optimizers.Adam(learning_rate=learning_rate),
        loss=tf.keras.losses.SparseCategoricalCrossentropy(),
        metrics=[
            tf.keras.metrics.SparseCategoricalAccuracy(name="accuracy"),
            tf.keras.metrics.SparseTopKCategoricalAccuracy(k=3, name="top3_accuracy"),
        ],
    )


def train_stage(
    model: tf.keras.Model,
    train_ds,
    val_ds,
    epochs: int,
    output_dir: Path,
    stage_name: str,
    class_weight=None,
):
    checkpoint_path = output_dir / f"best_{stage_name}.keras"
    callbacks = [
        tf.keras.callbacks.ModelCheckpoint(
            filepath=str(checkpoint_path),
            monitor="val_accuracy",
            mode="max",
            save_best_only=True,
            verbose=1,
        ),
        tf.keras.callbacks.EarlyStopping(
            monitor="val_accuracy",
            mode="max",
            patience=5,
            restore_best_weights=True,
            verbose=1,
        ),
        tf.keras.callbacks.ReduceLROnPlateau(
            monitor="val_loss",
            factor=0.3,
            patience=2,
            min_lr=1e-7,
            verbose=1,
        ),
    ]

    history = model.fit(
        train_ds,
        validation_data=val_ds,
        epochs=epochs,
        callbacks=callbacks,
        class_weight=class_weight,
        verbose=2,
    )
    return history.history


def evaluate_model(model: tf.keras.Model, val_ds, class_names):
    y_true = []
    for _, labels in val_ds:
        y_true.extend(labels.numpy().tolist())

    probabilities = model.predict(val_ds, verbose=0)
    y_pred = probabilities.argmax(axis=1).astype(np.int32)
    y_true = np.array(y_true, dtype=np.int32)

    top1 = float((y_true == y_pred).mean()) if len(y_true) else 0.0

    top3_hits = 0
    if len(y_true):
        top3 = np.argsort(probabilities, axis=1)[:, -3:]
        for idx, true_label in enumerate(y_true):
            if true_label in top3[idx]:
                top3_hits += 1
    top3_acc = float(top3_hits / len(y_true)) if len(y_true) else 0.0

    report = classification_report(
        y_true,
        y_pred,
        target_names=class_names,
        output_dict=True,
        zero_division=0,
    )

    conf = confusion_matrix(y_true, y_pred).tolist()
    return {
        "top1_accuracy": top1,
        "top3_accuracy": top3_acc,
        "classification_report": report,
        "confusion_matrix": conf,
    }


def export_tflite(model: tf.keras.Model, output_path: Path):
    converter = tf.lite.TFLiteConverter.from_keras_model(model)
    converter.optimizations = [tf.lite.Optimize.DEFAULT]
    tflite_model = converter.convert()
    output_path.write_bytes(tflite_model)


def main():
    args = parse_args()
    set_seed(SEED)

    output_dir = args.output_dir
    output_dir.mkdir(parents=True, exist_ok=True)

    train_dir, val_dir = check_dataset(args.dataset_root)
    focus_classes = {
        item.strip()
        for item in args.focus_classes.split(",")
        if item.strip()
    }
    train_ds, val_ds, class_names = build_datasets(
        train_dir=train_dir,
        val_dir=val_dir,
        img_size=args.img_size,
        batch_size=args.batch_size,
    )

    class_weight = None
    if args.use_class_weights:
        class_weight = build_class_weights(
            train_dir=train_dir,
            class_names=class_names,
            focus_classes=focus_classes,
            focus_multiplier=args.focus_multiplier,
        )
        print(f"Class weights enabled: {class_weight}")

    model, base_model = build_model(
        img_size=args.img_size,
        num_classes=len(class_names),
        dropout=args.dropout,
    )

    print("Stage 1: warmup training with frozen backbone")
    compile_model(model, learning_rate=1e-3)
    warmup_history = train_stage(
        model=model,
        train_ds=train_ds,
        val_ds=val_ds,
        epochs=args.warmup_epochs,
        output_dir=output_dir,
        stage_name="warmup",
        class_weight=class_weight,
    )

    print("Stage 2: fine-tuning top backbone blocks")
    base_model.trainable = True
    for layer in base_model.layers[:-40]:
        layer.trainable = False

    compile_model(model, learning_rate=1e-5)
    finetune_history = train_stage(
        model=model,
        train_ds=train_ds,
        val_ds=val_ds,
        epochs=args.finetune_epochs,
        output_dir=output_dir,
        stage_name="finetune",
        class_weight=class_weight,
    )

    final_model_path = output_dir / "model.keras"
    labels_path = output_dir / "labels.txt"
    tflite_path = output_dir / "model.tflite"
    metadata_path = output_dir / "model_metadata.json"
    metrics_path = output_dir / "training_metrics.json"

    model.save(final_model_path)
    labels_path.write_text("\n".join(class_names) + "\n", encoding="utf-8")

    export_tflite(model, tflite_path)

    eval_metrics = evaluate_model(model, val_ds, class_names)
    metadata = {
        "image_size": args.img_size,
        "preprocessing": "tf.keras.applications.efficientnet.preprocess_input",
        "class_names": class_names,
        "model_type": "EfficientNetB0",
        "use_class_weights": bool(args.use_class_weights),
        "focus_classes": sorted(focus_classes),
        "focus_multiplier": float(args.focus_multiplier),
    }

    metrics = {
        "dataset_root": str(args.dataset_root),
        "class_names": class_names,
        "class_weight": class_weight,
        "warmup_history": warmup_history,
        "finetune_history": finetune_history,
        "evaluation": eval_metrics,
    }

    metadata_path.write_text(json.dumps(to_serializable(metadata), indent=2), encoding="utf-8")
    metrics_path.write_text(json.dumps(to_serializable(metrics), indent=2), encoding="utf-8")

    print("Training complete.")
    print(f"Model: {final_model_path}")
    print(f"TFLite: {tflite_path}")
    print(f"Labels: {labels_path}")
    print(f"Metadata: {metadata_path}")
    print(f"Metrics: {metrics_path}")
    print(f"Top-1 accuracy: {eval_metrics['top1_accuracy']:.4f}")
    print(f"Top-3 accuracy: {eval_metrics['top3_accuracy']:.4f}")


if __name__ == "__main__":
    main()
