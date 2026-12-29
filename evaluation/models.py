"""Use only local, pinned safetensors, on CPU. No remote model code."""
import gc
import hashlib
import os
from pathlib import Path

os.environ.update(CUDA_VISIBLE_DEVICES="-1", HF_HUB_OFFLINE="1", HF_HUB_DISABLE_TELEMETRY="1",
                  TRANSFORMERS_OFFLINE="1", TOKENIZERS_PARALLELISM="false", OMP_NUM_THREADS="1", MKL_NUM_THREADS="1",
                  OPENBLAS_NUM_THREADS="1", USE_TF="0", USE_FLAX="0")

import numpy as np
import torch
from transformers import BertForSequenceClassification, BertModel, BertTokenizerFast


@torch.inference_mode()
def encode(texts, folder, classifier):
    tokenizer = BertTokenizerFast.from_pretrained(folder, local_files_only=True)
    cls = BertForSequenceClassification if classifier else BertModel
    model = cls.from_pretrained(folder, local_files_only=True, use_safetensors=True).cpu().eval()
    if classifier and model.config.id2label != {0: "clean", 1: "ad_spam"}:
        raise ValueError("Unexpected Adrash classes")
    outputs = []
    for start in range(0, len(texts), 2):
        batch = tokenizer(texts[start:start + 2], padding=True, truncation=True, max_length=160,
                          return_tensors="pt")
        result = model(**batch)
        outputs.append(result.logits.softmax(-1)[:, 1] if classifier else result.last_hidden_state[:, 0])
    return torch.cat(outputs).numpy()


def score(rows, folder):
    manifest = Path(__file__).with_name("model-files.sha256")
    for line in manifest.read_text(encoding="utf-8").splitlines():
        expected, name = line.split("  ", 1)
        with (folder / name).open("rb") as source:
            if hashlib.file_digest(source, "sha256").hexdigest() != expected:
                raise ValueError(f"Wrong model revision or corrupt file: {name}")

    torch.set_num_threads(1)
    torch.set_num_interop_threads(1)
    texts = [row["text"] for row in rows]
    spam = encode(texts, folder / "floxoris/adrash-v0", classifier=True)
    gc.collect()
    vectors = encode(texts, folder / "cointegrated/rubert-tiny", classifier=False)
    gc.collect()

    # Keep the optional classifier imports out of the model inference phase.
    from sklearn.linear_model import LogisticRegression
    from sklearn.pipeline import make_pipeline
    from sklearn.preprocessing import StandardScaler

    train = np.array([row["split"] == "dev" for row in rows])
    labels = [row["positive"] for row in rows if row["split"] == "dev"]
    head = make_pipeline(StandardScaler(), LogisticRegression(C=0.1, max_iter=500))
    head.fit(vectors[train], labels)
    return {"Adrash": spam, "RuBERT+head": head.predict_proba(vectors)[:, 1]}
