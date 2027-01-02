package com.qal.mosulbudget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.widget.RemoteViews;

public class QalWidgetProvider extends AppWidgetProvider {

    public static final String EXTRA_WIDGET_ACTION = "com.qal.mosulbudget.WIDGET_ACTION";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions);
        updateSingleWidget(context, appWidgetManager, appWidgetId);
    }

    private void updateSingleWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_quick_access);
        views.setOnClickPendingIntent(
            R.id.widget_btn_voice,
            createActionPendingIntent(context, "voice", 101)
        );
        views.setOnClickPendingIntent(
            R.id.widget_btn_add,
            createActionPendingIntent(context, "add", 102)
        );
        views.setOnClickPendingIntent(
            R.id.widget_btn_open,
            createActionPendingIntent(context, "open", 103)
        );
        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    private PendingIntent createActionPendingIntent(Context context, String actionType, int requestCode) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.setAction("com.qal.mosulbudget.ACTION_" + actionType.toUpperCase());
        intent.putExtra(EXTRA_WIDGET_ACTION, actionType);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(context, requestCode, intent, flags);
    }
}
