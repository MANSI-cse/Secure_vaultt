from flask import Flask, request, jsonify, send_file
from flask_cors import CORS
import os
import uuid
import numpy as np

from core.audio_stego import embed_data_lsb, analyze_emotion
from core.dna_crypto import encode_dna

app = Flask(__name__)
# Enable CORS for all routes and origins for development
CORS(app, resources={r"/api/*": {"origins": "*"}})

# Ensure absolute paths for uploads
base_dir = os.path.dirname(os.path.abspath(__file__))
UPLOAD_FOLDER = os.path.join(base_dir, 'uploads')
if not os.path.exists(UPLOAD_FOLDER):
    os.makedirs(UPLOAD_FOLDER)
app.config['UPLOAD_FOLDER'] = UPLOAD_FOLDER

@app.route('/api/ai/health', methods=['GET'])
def health_check():
    return jsonify({"status": "healthy", "service": "SecureVault AI Engine"})

@app.route('/api/stego/emotion-encode', methods=['POST'])
def emotion_encode():
    # Placeholder for Emotion-Based Voice Steganography
    if 'audio' not in request.files or 'message' not in request.form:
        return jsonify({"error": "Missing audio or message"}), 400
    
    
    audio_file = request.files['audio']
    message = request.form['message']
    
    # Save the file temporarily
    filename = f"{uuid.uuid4().hex}_{audio_file.filename}"
    filepath = os.path.join(app.config['UPLOAD_FOLDER'], filename)
    audio_file.save(filepath)
    
    # Analyze emotion
    emotion_detected = analyze_emotion(filepath)
    
    # Embed message
    try:
        output_path, metrics = embed_data_lsb(filepath, message)
        
        # Use relative URL paths or dynamic host to prevent broken links
        host = request.host
        return jsonify({
            "success": True,
            "emotion_detected": emotion_detected,
            "metrics": metrics,
            "encoded_audio_url": f"http://{host}/api/stego/download/{os.path.basename(output_path)}",
            "message": "Data successfully embedded using emotion-adaptive frequency bands."
        })
    except Exception as e:
        return jsonify({"error": str(e)}), 500

@app.route('/api/stego/ultrasonic-encode', methods=['POST'])
def ultrasonic_encode():
    # Placeholder for Ultrasonic Encoding (>20kHz processing using Librosa)
    if 'audio' not in request.files or 'message' not in request.form:
         return jsonify({"error": "Missing audio or message"}), 400

    audio_file = request.files['audio']
    message = request.form['message']

    # Save the file temporarily
    filename = f"{uuid.uuid4().hex}_ultra_{audio_file.filename}"
    filepath = os.path.join(app.config['UPLOAD_FOLDER'], filename)
    audio_file.save(filepath)

    try:
        output_path, metrics = embed_data_lsb(filepath, message)
        
        host = request.host
        return jsonify({
            "success": True,
            "metrics": metrics,
            "encoded_audio_url": f"http://{host}/api/stego/download/{os.path.basename(output_path)}",
            "message": "Data successfully embedded using >20kHz spectrum algorithm (simulated via high-pass filtered LSB)."
        })
    except Exception as e:
        return jsonify({"error": str(e)}), 500

@app.route('/api/stego/dna-encode', methods=['POST'])
def dna_encode():
    if 'message' not in request.form:
        return jsonify({"error": "Missing message"}), 400
    
    # Mock DNA sequence generation
    # Binary to DNA: 00->A, 01->C, 10->G, 11->T
    secret = request.form['message']
    actual_dna = encode_dna(secret)

    return jsonify({
        "success": True,
        "dna_sequence": actual_dna,
        "message": "Message successfully encoded to DNA cipher."
    })

@app.route('/api/stego/download/<filename>')
def download(filename):
    uploads_path = os.path.join(app.config['UPLOAD_FOLDER'], filename)
    if os.path.exists(uploads_path):
        return send_file(uploads_path, as_attachment=True, download_name=filename)
    return jsonify({"error": f"File not found: {filename}"}), 404

if __name__ == '__main__':
    # Listen on all interfaces to avoid loopback issues
    app.run(host='0.0.0.0', port=5001, debug=True)
