package io.github.idklevi.maasam;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.provider.CalendarContract;

/** Redraws the widgets when an event is added, moved or deleted. */
public class CalendarWatch extends JobService {
    private static final int JOB = 1;

    static void start(Context context) {
        JobScheduler jobs = context.getSystemService(JobScheduler.class);
        if (jobs.getPendingJob(JOB) != null) return;
        jobs.schedule(new JobInfo.Builder(JOB, new ComponentName(context, CalendarWatch.class))
                .addTriggerContentUri(new JobInfo.TriggerContentUri(CalendarContract.CONTENT_URI, JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS))
                .setTriggerContentUpdateDelay(1000).setTriggerContentMaxDelay(5000).build());
    }

    static void stop(Context context) { context.getSystemService(JobScheduler.class).cancel(JOB); }

    @Override public boolean onStartJob(JobParameters params) {
        new Thread(() -> {
            try {
                Widgets.updateAll(this);
            } finally {
                jobFinished(params, false);
                // A content trigger fires once, so set the next one.
                getSystemService(JobScheduler.class).cancel(JOB);
                start(this);
            }
        }).start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) { return true; }
}
