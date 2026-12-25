"""Speech emotion classifier. Needs a model produced by train_emotion.py."""
import os

MODEL_PATH = os.path.join(os.path.dirname(__file__), "models", "emotion.joblib")


def features(path):
    import librosa
    import numpy as np

    audio, rate = librosa.load(path, sr=16000, mono=True)
    audio, _ = librosa.effects.trim(audio)
    mfcc = librosa.feature.mfcc(y=audio, sr=rate, n_mfcc=40)
    delta = librosa.feature.delta(mfcc, mode="nearest")
    return np.concatenate([
        mfcc.mean(1),
        mfcc.std(1),
        delta.mean(1),
        delta.std(1),
    ])


def predict_emotion(path):
    if not os.path.exists(MODEL_PATH):
        raise FileNotFoundError("Emotion model is not trained; run ai_engine.train_emotion")
    import joblib

    model = joblib.load(MODEL_PATH)
    probabilities = model.predict_proba([features(path)])[0]
    best = probabilities.argmax()
    return str(model.classes_[best]), float(probabilities[best])
