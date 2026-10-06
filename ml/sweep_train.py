import argparse
import json
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
DEFAULT_DATASET_ROOT = ROOT / "dataset" / "raw" / "cropimages" / "dataset"
DEFAULT_SWEEP_ROOT = ROOT / "ml" / "sweeps"

TRIALS = [
    {
        "name": "trial_224_b16",
        "img_size": 224,
        "batch_size": 16,
        "warmup_epochs": 10,
        "finetune_epochs": 18,
        "dropout": 0.30,
    },
    {
        "name": "trial_260_b8",
        "img_size": 260,
        "batch_size": 8,
        "warmup_epochs": 12,
        "finetune_epochs": 18,
        "dropout": 0.30,
    },
    {
        "name": "trial_300_b8",
        "img_size": 300,
        "batch_size": 8,
        "warmup_epochs": 10,
        "finetune_epochs": 20,
        "dropout": 0.25,
    },
    {
        "name": "trial_224_b16_focus_brinjal",
        "img_size": 224,
        "batch_size": 16,
        "warmup_epochs": 12,
        "finetune_epochs": 20,
        "dropout": 0.30,
        "use_class_weights": True,
        "focus_classes": "Brinjal_Healthy,Brinjal_leaf_spot",
        "focus_multiplier": 2.0,
    },
]


def parse_args():
    parser = argparse.ArgumentParser(description="Run training sweep and keep best artifact set.")
    parser.add_argument("--dataset-root", type=Path, default=DEFAULT_DATASET_ROOT)
    parser.add_argument("--sweep-root", type=Path, default=DEFAULT_SWEEP_ROOT)
    parser.add_argument(
        "--best-output-dir",
        type=Path,
        default=ROOT / "ml" / "artifacts",
        help="Where best model artifacts are copied",
    )
    return parser.parse_args()


def run_trial(dataset_root: Path, sweep_root: Path, trial: dict):
    trial_dir = sweep_root / trial["name"]
    trial_dir.mkdir(parents=True, exist_ok=True)

    cmd = [
        sys.executable,
        str(ROOT / "ml" / "train_tflite.py"),
        "--dataset-root",
        str(dataset_root),
        "--output-dir",
        str(trial_dir),
        "--img-size",
        str(trial["img_size"]),
        "--batch-size",
        str(trial["batch_size"]),
        "--warmup-epochs",
        str(trial["warmup_epochs"]),
        "--finetune-epochs",
        str(trial["finetune_epochs"]),
        "--dropout",
        str(trial["dropout"]),
    ]

    if trial.get("use_class_weights"):
        cmd.append("--use-class-weights")
    if trial.get("focus_classes"):
        cmd.extend(["--focus-classes", str(trial["focus_classes"])])
    if trial.get("focus_multiplier") is not None:
        cmd.extend(["--focus-multiplier", str(trial["focus_multiplier"])])

    print(f"Running {trial['name']}...")
    result = subprocess.run(cmd, check=False)
    if result.returncode != 0:
        raise RuntimeError(f"Trial failed: {trial['name']}")

    metrics_path = trial_dir / "training_metrics.json"
    if not metrics_path.exists():
        raise FileNotFoundError(f"Metrics missing for trial: {trial['name']}")

    metrics = json.loads(metrics_path.read_text(encoding="utf-8"))
    top1 = float(metrics["evaluation"]["top1_accuracy"])
    top3 = float(metrics["evaluation"]["top3_accuracy"])

    return {
        "trial": trial,
        "trial_dir": str(trial_dir),
        "top1_accuracy": top1,
        "top3_accuracy": top3,
        "metrics_path": str(metrics_path),
    }


def copy_best_artifacts(best_trial_dir: Path, best_output_dir: Path):
    best_output_dir.mkdir(parents=True, exist_ok=True)
    for name in [
        "model.keras",
        "model.tflite",
        "labels.txt",
        "model_metadata.json",
        "training_metrics.json",
        "best_warmup.keras",
        "best_finetune.keras",
    ]:
        src = best_trial_dir / name
        if src.exists():
            dst = best_output_dir / name
            shutil.copy2(src, dst)


def main():
    args = parse_args()
    args.sweep_root.mkdir(parents=True, exist_ok=True)

    summaries = []
    for trial in TRIALS:
        summary = run_trial(args.dataset_root, args.sweep_root, trial)
        summaries.append(summary)

    best = max(summaries, key=lambda item: (item["top1_accuracy"], item["top3_accuracy"]))
    best_trial_dir = Path(best["trial_dir"])

    copy_best_artifacts(best_trial_dir, args.best_output_dir)

    sweep_summary = {
        "dataset_root": str(args.dataset_root),
        "best_trial": best,
        "all_trials": summaries,
    }

    summary_path = args.sweep_root / "sweep_summary.json"
    summary_path.write_text(json.dumps(sweep_summary, indent=2), encoding="utf-8")

    print("Sweep complete")
    print(f"Best trial: {best['trial']['name']}")
    print(f"Best top1: {best['top1_accuracy']:.4f}")
    print(f"Best top3: {best['top3_accuracy']:.4f}")
    print(f"Summary: {summary_path}")


if __name__ == "__main__":
    main()
