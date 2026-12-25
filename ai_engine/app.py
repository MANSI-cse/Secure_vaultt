import base64
import hashlib
import hmac
import json
import os
import time
import uuid

from flask import Flask, g, jsonify, request, send_from_directory, url_for
from flask_cors import CORS
from werkzeug.exceptions import RequestEntityTooLarge
from werkzeug.utils import secure_filename

from .audio_stego import decode_data_lsb, embed_data_lsb
from .dna_crypto import decrypt_from_dna, encrypt_to_dna
from .emotion import predict_emotion
from .ultrasonic import decode_ultrasonic, embed_ultrasonic


FRONTEND_URL = os.environ.get("FRONTEND_URL", "http://localhost:3000")
MAX_UPLOAD_SIZE = 10 * 1024 * 1024

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = MAX_UPLOAD_SIZE
app.config["UPLOAD_FOLDER"] = os.path.join(os.path.dirname(__file__), "uploads")
CORS(app, resources={r"/api/*": {"origins": FRONTEND_URL}})
os.makedirs(app.config["UPLOAD_FOLDER"], exist_ok=True)


def _decode_jwt_part(part):
    return base64.urlsafe_b64decode(part + "=" * (-len(part) % 4))


@app.before_request
def require_api_token():
    if (
        request.method == "OPTIONS"
        or not (
            request.path.startswith("/api/stego/")
            or request.path.startswith("/api/ai/")
        )
    ):
        return None

    token = request.headers.get("Authorization", "").removeprefix("Bearer ")
    parts = token.split(".")
    secret = os.environ.get("JWT_SECRET")
    if len(parts) != 3 or not secret:
        return jsonify({"error": "Authentication required"}), 401

    try:
        header = json.loads(_decode_jwt_part(parts[0]))
        payload = json.loads(_decode_jwt_part(parts[1]))
        signature = _decode_jwt_part(parts[2])
    except (ValueError, TypeError):
        return jsonify({"error": "Invalid authentication token"}), 401

    expected = hmac.new(
        secret.encode("utf-8"),
        f"{parts[0]}.{parts[1]}".encode("ascii"),
        hashlib.sha256,
    ).digest()
    if (
        not isinstance(header, dict)
        or not isinstance(payload, dict)
        or not isinstance(payload.get("exp"), (int, float))
        or header.get("alg") != "HS256"
        or not hmac.compare_digest(signature, expected)
        or not payload.get("id")
        or payload.get("exp", 0) <= time.time()
    ):
        return jsonify({"error": "Invalid authentication token"}), 401
    g.user_id = payload["id"]


def _save_upload(audio_file):
    if not audio_file or not audio_file.filename:
        raise ValueError("An audio file is required")
    safe_name = secure_filename(audio_file.filename)
    extension = os.path.splitext(safe_name)[1].lower()
    filename = f"{uuid.uuid4().hex}{extension}"
    filepath = os.path.join(app.config["UPLOAD_FOLDER"], filename)
    audio_file.save(filepath)
    return filepath


@app.errorhandler(RequestEntityTooLarge)
def upload_too_large(_error):
    return jsonify({"error": f"Upload exceeds the {MAX_UPLOAD_SIZE // (1024 * 1024)} MB limit"}), 413


@app.route("/api/ai/health", methods=["GET"])
def health_check():
    return jsonify({"status": "healthy", "service": "SecureVault audio and DNA service"})


@app.route("/api/stego/audio-encode", methods=["POST"])
def audio_encode():
    if "audio" not in request.files or "message" not in request.form:
        return jsonify({"error": "Audio file and message are required"}), 400

    filepath = None
    try:
        filepath = _save_upload(request.files["audio"])
        output_path, metrics = embed_data_lsb(
            filepath, request.form["message"], app.config["UPLOAD_FOLDER"]
        )
        return jsonify({
            "success": True,
            "metrics": metrics,
            "encoded_audio_url": url_for(
                "download", filename=os.path.basename(output_path), _external=False
            ),
        })
    except ValueError as error:
        return jsonify({"error": str(error)}), 400
    except OSError as error:
        app.logger.exception("Audio encoding failed")
        return jsonify({"error": f"Could not process audio file: {error}"}), 500
    finally:
        if filepath and os.path.exists(filepath):
            os.remove(filepath)


@app.route("/api/stego/audio-decode", methods=["POST"])
def audio_decode():
    if "audio" not in request.files:
        return jsonify({"error": "Audio file is required"}), 400

    filepath = None
    try:
        filepath = _save_upload(request.files["audio"])
        message = decode_data_lsb(filepath)
        return jsonify({"success": True, "message": message})
    except ValueError as error:
        return jsonify({"error": str(error)}), 400
    except OSError as error:
        app.logger.exception("Audio decoding failed")
        return jsonify({"error": f"Could not process audio file: {error}"}), 500
    finally:
        if filepath and os.path.exists(filepath):
            os.remove(filepath)


@app.route("/api/stego/dna-encode", methods=["POST"])
def dna_encode():
    try:
        sequence = encrypt_to_dna(
            request.form.get("message", ""),
            request.form.get("password", ""),
        )
    except ValueError as error:
        return jsonify({"error": str(error)}), 400
    return jsonify({"success": True, "dna_sequence": sequence})


@app.route("/api/stego/dna-decode", methods=["POST"])
def dna_decode():
    try:
        message = decrypt_from_dna(
            request.form.get("dna_sequence", ""),
            request.form.get("password", ""),
        )
    except ValueError as error:
        return jsonify({"error": str(error)}), 400
    return jsonify({"success": True, "message": message})


def _with_upload(action):
    filepath = None
    try:
        filepath = _save_upload(request.files.get("audio"))
        return jsonify({"success": True, **action(filepath)})
    except ValueError as error:
        return jsonify({"error": str(error)}), 400
    except FileNotFoundError as error:
        return jsonify({"error": str(error)}), 503
    except OSError as error:
        app.logger.exception("Audio processing failed")
        return jsonify({"error": f"Could not process audio file: {error}"}), 500
    finally:
        if filepath and os.path.exists(filepath):
            os.remove(filepath)


@app.route("/api/stego/ultrasonic-encode", methods=["POST"])
def ultrasonic_encode():
    def action(path):
        output = embed_ultrasonic(
            path,
            request.form.get("message", ""),
            app.config["UPLOAD_FOLDER"],
        )
        return {
            "encoded_audio_url": url_for(
                "download",
                filename=os.path.basename(output),
                _external=False,
            )
        }
    return _with_upload(action)


@app.route("/api/stego/ultrasonic-decode", methods=["POST"])
def ultrasonic_decode():
    return _with_upload(lambda path: {"message": decode_ultrasonic(path)})


@app.route("/api/ai/emotion", methods=["POST"])
def emotion():
    def action(path):
        label, confidence = predict_emotion(path)
        return {"emotion": label, "confidence": round(confidence, 3)}
    return _with_upload(action)


@app.route("/api/stego/download/<filename>")
def download(filename):
    return send_from_directory(
        app.config["UPLOAD_FOLDER"], filename, as_attachment=True
    )


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5001, debug=False)
