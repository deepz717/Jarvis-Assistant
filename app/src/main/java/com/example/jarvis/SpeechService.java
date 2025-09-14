package com.example.jarvis;

import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.core.content.ContextCompat;

import org.vosk.Recognizer;

import java.io.IOException;

import static android.Manifest.permission.RECORD_AUDIO;

public class SpeechService {
    private static final String TAG = "SpeechService";

    private final Recognizer recognizer;
    private final int sampleRate;
    private AudioRecord audioRecord;
    private Thread audioThread;
    private volatile boolean isListening = false;
    private final Handler mainHandler;

    /**
     * Constructs the SpeechService.
     *
     * @param recognizer  Vosk Recognizer instance (must be non-null).
     * @param sampleRate  Audio sample rate, e.g., 16000.
     * @throws IOException if RECORD_AUDIO permission is not granted or AudioRecord init fails.
     */
    public SpeechService(Recognizer recognizer, float sampleRate) throws IOException {
        if (recognizer == null) {
            throw new IOException("Recognizer cannot be null");
        }
        this.recognizer = recognizer;
        this.sampleRate = (int) sampleRate;
        this.mainHandler = new Handler(Looper.getMainLooper());
        Log.d(TAG, "SpeechService created with sampleRate=" + this.sampleRate);
    }

    /**
     * Starts listening and processing audio. Results callbacks are posted to the given listener.
     *
     * @param listener RecognitionListener to receive results, errors, and timeouts.
     */
    public void startListening(RecognitionListener listener) {
        if (isListening) {
            Log.w(TAG, "Already listening");
            return;
        }

        // Check permission
        if (ContextCompat.checkSelfPermission(
                listenerContext(listener), RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            mainHandler.post(() -> listener.onError(
                    new SecurityException("RECORD_AUDIO permission denied")));
            return;
        }

        try {
            int minBufferSize = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT);

            if (minBufferSize == AudioRecord.ERROR_BAD_VALUE ||
                    minBufferSize == AudioRecord.ERROR) {
                throw new IOException("Invalid audio parameters");
            }

            audioRecord = new AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minBufferSize, 8192));

            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new IOException("AudioRecord initialization failed");
            }

            audioRecord.startRecording();
            isListening = true;
            Log.d(TAG, "AudioRecord started");

            audioThread = new Thread(() -> {
                byte[] buffer = new byte[4096];
                try {
                    while (isListening && !Thread.currentThread().isInterrupted()) {
                        int bytesRead = audioRecord.read(buffer, 0, buffer.length);
                        if (bytesRead > 0) {
                            boolean isFinal = recognizer.acceptWaveForm(buffer, bytesRead);
                            if (isFinal) {
                                String result = recognizer.getResult();
                                mainHandler.post(() -> listener.onResult(result));
                            } else {
                                String partial = recognizer.getPartialResult();
                                mainHandler.post(() -> listener.onPartialResult(partial));
                            }
                        }
                    }
                    // Final result after stop
                    String finalResult = recognizer.getFinalResult();
                    if (finalResult != null && !finalResult.isEmpty()) {
                        mainHandler.post(() -> listener.onFinalResult(finalResult));
                    }
                } catch (Exception e) {
                    mainHandler.post(() -> listener.onError(e));
                }
            }, "VoskAudioThread");

            audioThread.start();

        } catch (IOException | SecurityException e) {
            Log.e(TAG, "Failed to start listening", e);
            mainHandler.post(() -> listener.onError(e));
        }
    }

    /**
     * Stops listening. After this call, no further callbacks will be invoked.
     */
    public void stop() {
        isListening = false;
        Log.d(TAG, "Stopping SpeechService");

        if (audioThread != null) {
            audioThread.interrupt();
            try {
                audioThread.join(1000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            audioThread = null;
        }

        if (audioRecord != null) {
            try {
                audioRecord.stop();
                audioRecord.release();
                Log.d(TAG, "AudioRecord stopped and released");
            } catch (Exception e) {
                Log.e(TAG, "Error stopping AudioRecord", e);
            }
            audioRecord = null;
        }
    }

    /**
     * Equivalent to stop(), kept for compatibility.
     */
    public void cancel() {
        stop();
    }

    /**
     * Shuts down the service, same as stop().
     */
    public void shutdown() {
        stop();
    }

    /**
     * Extracts Context from listener for permission checks.
     */
    private Context listenerContext(RecognitionListener listener) {
        if (listener instanceof Context) {
            return (Context) listener;
        } else {
            throw new RuntimeException("RecognitionListener must be an Android Context");
        }
    }
}
