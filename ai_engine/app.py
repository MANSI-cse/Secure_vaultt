import os
import uuid

from flask import Flask, jsonify, request, send_from_directory, url_for
from flask_cors import CORS
from werkzeug.exceptions import RequestEntityTooLarge
from werkzeug.utils import secure_filename

from .audio_stego import decode_data_lsb, embed_data_lsb
from .dna_crypto import encode_dna


FRONTEND_URL = os.environ.get("FRONTEND_URL", "http://localhost:3000")
MAX_UPLOAD_SIZE = 10 * 1024 * 1024

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = MAX_UPLOAD_SIZE
app.config["UPLOAD_FOLDER"] = os.path.join(os.path.dirname(__file__), "uploads")
CORS(app, resources={r"/api/*": {"origins": FRONTEND_URL}})
os.makedirs(app.config["UPLOAD_FOLDER"], exist_ok=True)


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
    if "message" not in request.form:
        return jsonify({"error": "Message is required"}), 400

    return jsonify({
        "success": True,
        "dna_sequence": encode_dna(request.form["message"]),
        "message": "Message encoded as a DNA base sequence.",
    })


@app.route("/api/stego/download/<filename>")
def download(filename):
    return send_from_directory(
        app.config["UPLOAD_FOLDER"], filename, as_attachment=True
    )


if __name__ == "__main__":
    app.run(host="0.0.0.0", port=5001, debug=False)
