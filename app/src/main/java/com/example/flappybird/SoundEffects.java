package com.example.flappybird;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;

public class SoundEffects {

    private boolean isMuted = false;

    public void setMuted(boolean muted) {
        this.isMuted = muted;
    }

    public boolean isMuted() {
        return isMuted;
    }

    public void playJump() {
        if (isMuted) return;
        playSweepTone(340, 680, 95, 0.35);
    }

    public void playScore() {
        if (isMuted) return;
        new Thread(() -> {
            generateAndPlay(987.77, 70, 0.35);  // B5
            generateAndPlay(1318.51, 130, 0.35); // E6
        }).start();
    }

    public void playCrash() {
        if (isMuted) return;
        playNoiseBurst(220, 0.45);
    }

    private void playSweepTone(double startFreq, double endFreq, int durationMs, double volume) {
        new Thread(() -> {
            int sampleRate = 22050;
            int numSamples = (durationMs * sampleRate) / 1000;
            short[] buffer = new short[numSamples];

            double phase = 0;
            for (int i = 0; i < numSamples; i++) {
                double progress = (double) i / numSamples;
                double freq = startFreq + (endFreq - startFreq) * progress;
                phase += (2.0 * Math.PI * freq) / sampleRate;
                double envelope = 1.0 - progress;
                buffer[i] = (short) (Math.sin(phase) * Short.MAX_VALUE * volume * envelope);
            }
            writeAudio(buffer, sampleRate);
        }).start();
    }

    private void generateAndPlay(double freq, int durationMs, double volume) {
        int sampleRate = 22050;
        int numSamples = (durationMs * sampleRate) / 1000;
        short[] buffer = new short[numSamples];

        for (int i = 0; i < numSamples; i++) {
            double progress = (double) i / numSamples;
            double envelope = Math.min(1.0, (1.0 - progress) * 1.5);
            double wave = Math.sin(2.0 * Math.PI * i * freq / sampleRate);
            buffer[i] = (short) (wave * Short.MAX_VALUE * volume * envelope);
        }
        writeAudio(buffer, sampleRate);
    }

    private void playNoiseBurst(int durationMs, double volume) {
        new Thread(() -> {
            int sampleRate = 22050;
            int numSamples = (durationMs * sampleRate) / 1000;
            short[] buffer = new short[numSamples];
            java.util.Random r = new java.util.Random();

            for (int i = 0; i < numSamples; i++) {
                double progress = (double) i / numSamples;
                double envelope = Math.pow(1.0 - progress, 1.8);
                double noise = (r.nextDouble() * 2.0 - 1.0);
                double lowFreq = Math.sin(2.0 * Math.PI * i * (140 * (1.0 - progress * 0.6)) / sampleRate);
                buffer[i] = (short) ((noise * 0.6 + lowFreq * 0.4) * Short.MAX_VALUE * volume * envelope);
            }
            writeAudio(buffer, sampleRate);
        }).start();
    }

    private void writeAudio(short[] buffer, int sampleRate) {
        try {
            AudioTrack track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(buffer.length * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build();

            track.write(buffer, 0, buffer.length);
            track.play();
            Thread.sleep((buffer.length * 1000L) / sampleRate + 20);
            track.release();
        } catch (Exception ignored) {
        }
    }
}
