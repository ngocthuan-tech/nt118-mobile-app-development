package com.aicoach.ui.workout;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.View;

import androidx.annotation.NonNull;

import com.aicoach.R;
import com.google.android.material.snackbar.Snackbar;

/**
 * Báo cho người tập vì sao KHÔNG nghe thấy AI nói, kèm nút sửa ngay:
 *  - Máy chưa có giọng tiếng Việt → nút "Cài giọng" mở trang tải dữ liệu giọng nói của bộ đọc.
 *  - Âm lượng media đang về 0 → nhắc tăng âm lượng.
 */
public final class VoiceSetupHint {

    private VoiceSetupHint() {
    }

    /** Snackbar "chưa có giọng tiếng Việt" + nút mở trang cài giọng. Gọi trên main thread. */
    public static void showUnavailable(@NonNull View root) {
        Snackbar.make(root, R.string.ai_voice_unavailable, 8000)
                .setAction(R.string.ai_voice_install, v -> openVoiceInstall(v.getContext()))
                .show();
    }

    /** Snackbar nhắc tăng âm lượng media (giọng AI phát qua luồng media, không phải chuông). */
    public static void showMediaMuted(@NonNull View root) {
        Snackbar.make(root, R.string.ai_voice_volume_muted, Snackbar.LENGTH_LONG).show();
    }

    private static void openVoiceInstall(@NonNull Context context) {
        Intent install = new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(install);
        } catch (ActivityNotFoundException e) {
            // Máy không có trang cài dữ liệu → mở Cài đặt chung để người dùng tự tìm "Chuyển văn bản thành giọng nói"
            try {
                context.startActivity(new Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (ActivityNotFoundException ignored) {
                // không còn cách nào khác, bỏ qua
            }
        }
    }
}
