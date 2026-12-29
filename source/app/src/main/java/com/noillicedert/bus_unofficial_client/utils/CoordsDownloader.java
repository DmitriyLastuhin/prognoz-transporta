package com.noillicedert.bus_unofficial_client.utils;

import android.content.Context;
import com.noillicedert.bus_unofficial_client.entities.RouteId;
import com.noillicedert.bus_unofficial_client.utils.db.CityDatabaseHelper;
import com.noillicedert.bus_unofficial_client.utils.db.GlobalDatabaseHelper;
import java.io.IOException;
import java.net.URL;
/* loaded from: classes.dex */
public class CoordsDownloader {
    public static String fetchOrDownload(Context context, RouteId routeId) {
        String coords = CityDatabaseHelper.getInstance(context, GlobalDatabaseHelper.getCurrentCityId(context)).getCoords(routeId);
        return RouteCoords.usable(coords);
    }

    public static String getRunnableForDownload(Context context, RouteId routeId) {
        return getRunnableForDownload(context, routeId, null);
    }

    public static String getRunnableForDownload(Context context, RouteId routeId,
                                                WamHttpCancel cancel) {
        String str;
        GlobalDatabaseHelper globalDatabaseHelper = new GlobalDatabaseHelper(context);
        String currentCityId = GlobalDatabaseHelper.getCurrentCityId(context);
        try {
            str = HtmlHelper.getResponse(new URL(globalDatabaseHelper.getCityInfo(currentCityId).getRouteNodesUrl(routeId)), false, cancel);
        } catch (IOException e) {
            str = null;
        }
        if (cancel != null && cancel.isCancelled()) {
            return null;
        }
        try {
            CityDatabaseHelper.getInstance(context, currentCityId).insertRouteCoordinates(routeId, str);
        } catch (Exception e2) {
            e2.printStackTrace();
            return str;
        }
        return str;
    }
}
