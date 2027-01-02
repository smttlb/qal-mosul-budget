package com.qal.mosulbudget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.util.SizeF;
import android.widget.RemoteViews;

import java.util.HashMap;
import java.util.Map;

public class QalWidgetProvider extends AppWidgetProvider {

    public static final String EXTRA_WIDGET_ACTION = "com.qal.mosulbudget.WIDGET_ACTION";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, appWidgetId, appWidgetManager.getAppWidgetOptions(appWidgetId));
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions);
        updateSingleWidget(context, appWidgetManager, appWidgetId, newOptions);
    }

    private void updateSingleWidget(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle options) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews verticalViews = buildViews(context, R.layout.widget_quick_access);
            RemoteViews horizontalViews = buildViews(context, R.layout.widget_quick_access_wide);

            Map<SizeF, RemoteViews> sizeMap = new HashMap<>();
            sizeMap.put(new SizeF(40f, 100f), verticalViews);
            sizeMap.put(new SizeF(110f, 180f), verticalViews);
            sizeMap.put(new SizeF(110f, 40f), horizontalViews);
            sizeMap.put(new SizeF(200f, 100f), horizontalViews);
            appWidgetManager.updateAppWidget(appWidgetId, new RemoteViews(sizeMap));
            return;
        }

        boolean isWide = false;
        if (options != null) {
            int minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 56);
            int minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 160);
            isWide = minW > (minH * 1.15f);
        }
        RemoteViews views = buildViews(context, isWide ? R.layout.widget_quick_access_wide : R.layout.widget_quick_access);
        appWidgetManager.updateAppWidget(appWidgetId, views);
    }

    private RemoteViews buildViews(Context context, int layoutResId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), layoutResId);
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
        return views;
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
