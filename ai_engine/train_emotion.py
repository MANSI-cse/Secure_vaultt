"""Usage: python -m ai_engine.train_emotion path/to/RAVDESS_speech

RAVDESS names look like 03-01-05-01-02-01-12.wav:
the third field is the emotion, the last is the actor.
"""
import os
import sys
from pathlib import Path

import joblib
from sklearn.metrics import accuracy_score, classification_report
from sklearn.model_selection import GroupKFold, cross_val_predict
from sklearn.pipeline import make_pipeline
from sklearn.preprocessing import StandardScaler
from sklearn.svm import SVC

from .emotion import MODEL_PATH, features

LABELS = dict(zip(
    ["01", "02", "03", "04", "05", "06", "07", "08"],
    ["neutral", "calm", "happy", "sad", "angry", "fearful", "disgust", "surprised"],
))


def main(folder):
    X, y, actors = [], [], []
    for path in sorted(Path(folder).rglob("*.wav")):
        parts = path.stem.split("-")
        if len(parts) == 7:
            X.append(features(path))
            y.append(LABELS[parts[2]])
            actors.append(parts[6])
    if len(set(actors)) < 5:
        raise SystemExit("Need RAVDESS speech files from at least 5 actors")
    model = make_pipeline(
        StandardScaler(),
        SVC(C=10, probability=True, random_state=42),
    )
    predicted = cross_val_predict(model, X, y, groups=actors, cv=GroupKFold(5))
    print(f"Speaker-independent accuracy: {accuracy_score(y, predicted):.3f}")
    print(classification_report(y, predicted))
    model.fit(X, y)
    os.makedirs(os.path.dirname(MODEL_PATH), exist_ok=True)
    joblib.dump(model, MODEL_PATH)


if __name__ == "__main__":
    if len(sys.argv) != 2:
        raise SystemExit(__doc__)
    main(sys.argv[1])
