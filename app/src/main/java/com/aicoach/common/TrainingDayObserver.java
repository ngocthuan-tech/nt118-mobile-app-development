package com.aicoach.common;

import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Refresh a visible screen at Vietnamese midnight or when returning on a new date. */
public final class TrainingDayObserver implements DefaultLifecycleObserver {
    private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final long MIDNIGHT_MARGIN_MS = 3_000;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh;
    private final Runnable tick = this::checkDate;
    public static LocalDate today() {
        return LocalDate.now(VN);
    }

    public TrainingDayObserver(Runnable refresh) {
        this.refresh = refresh;
    }

    @Override public void onResume(@NonNull LifecycleOwner owner) {
        checkDate();
    }

    @Override public void onPause(@NonNull LifecycleOwner owner) {
        handler.removeCallbacks(tick);
    }

    private void checkDate() {
        ZonedDateTime now = ZonedDateTime.now(VN);
        LocalDate date = now.toLocalDate();
        refresh.run();
        long delay = Duration.between(now, date.plusDays(1).atStartOfDay(VN)).toMillis();
        // "Hôm nay" do đồng hồ SERVER quyết định: chờ dư vài giây để máy lệch giờ một chút
        // không gọi API trước khi server sang ngày mới (sẽ nhận lại dữ liệu của hôm qua).
        handler.postDelayed(tick, delay + MIDNIGHT_MARGIN_MS);
    }
}
