package com.noillicedert.bus_unofficial_client.activities;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.os.PowerManager;
import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TabHost;
import android.widget.TabWidget;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.AccessibilityDelegateCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat;
import androidx.fragment.app.FragmentTransaction;
import androidx.recyclerview.widget.DividerItemDecoration;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.noillicedert.bus_unofficial_client.R;
import com.noillicedert.bus_unofficial_client.StopWatchService;
import com.noillicedert.bus_unofficial_client.WamPermissions;
import com.noillicedert.bus_unofficial_client.WamA11yFocus;
import com.noillicedert.bus_unofficial_client.WamA11yScreens;
import com.noillicedert.bus_unofficial_client.WamSettings;
import com.noillicedert.bus_unofficial_client.WamSpeech;
import com.noillicedert.bus_unofficial_client.WamHeaderA11y;
import com.noillicedert.bus_unofficial_client.WamMapA11y;
import com.noillicedert.bus_unofficial_client.WamReminder;
import com.noillicedert.bus_unofficial_client.WamReminderService;
import com.noillicedert.bus_unofficial_client.WamReminderStore;
import com.noillicedert.bus_unofficial_client.WamVehicleCardA11y;
import com.noillicedert.bus_unofficial_client.activities.ForecastActivity;
import com.noillicedert.bus_unofficial_client.entities.FavoriteStop;
import com.noillicedert.bus_unofficial_client.entities.MergedRoutesList;
import com.noillicedert.bus_unofficial_client.entities.NewCity;
import com.noillicedert.bus_unofficial_client.entities.NewRoute;
import com.noillicedert.bus_unofficial_client.entities.NewStop;
import com.noillicedert.bus_unofficial_client.entities.RoutesList;
import com.noillicedert.bus_unofficial_client.entities.StopId;
import com.noillicedert.bus_unofficial_client.entities.Transport;
import com.noillicedert.bus_unofficial_client.entities.TransportMarkerInfo;
import com.noillicedert.bus_unofficial_client.fragments.TransportMapFragment;
import com.noillicedert.bus_unofficial_client.recycler.ForecastListAdapter;
import com.noillicedert.bus_unofficial_client.recycler.WamForecastA11y;
import com.noillicedert.bus_unofficial_client.recycler.WamTripDetails;
import com.noillicedert.bus_unofficial_client.trip.TripPrefs;
import com.noillicedert.bus_unofficial_client.trip.TripService;
import com.noillicedert.bus_unofficial_client.trip.WamTripSpeech;
import com.noillicedert.bus_unofficial_client.utils.ForecastCache;
import com.noillicedert.bus_unofficial_client.utils.HtmlHelper;
import com.noillicedert.bus_unofficial_client.utils.MenuTintUtils;
import com.noillicedert.bus_unofficial_client.utils.PreferenceStorage;
import com.noillicedert.bus_unofficial_client.utils.Storage;
import com.noillicedert.bus_unofficial_client.utils.WamEta;
import com.noillicedert.bus_unofficial_client.utils.WamHttpCancel;
import com.noillicedert.bus_unofficial_client.utils.db.CityDatabaseHelper;
import com.noillicedert.bus_unofficial_client.utils.db.GlobalDatabaseHelper;
import java.net.URL;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.GregorianCalendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import org.json.JSONArray;
import org.json.JSONObject;
/* loaded from: classes.dex */
public class ForecastActivity extends WamLowVisionActivity implements TransportMapFragment.OnFragmentInteractionListener, WamMapA11y.VehicleMapHost {
    private static final String TAG = "ForecastActivity";
    private static final ExecutorService FORECAST_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "wam-forecast");
        thread.setDaemon(true);
        return thread;
    });
    private final int REQUEST_CODE_STORAGE_PERMISSION = 123;
    private static final int REQUEST_TRIP_LOCATION = 301;
    private static final int REQUEST_TRIP_NOTIFICATIONS = 302;
    private static final int REQUEST_STOPWATCH_NOTIFICATIONS = 303;
    private static final int REQUEST_REMINDER_NOTIFICATIONS = 304;
    private NewCity cityConfig;
    private CityDatabaseHelper cityDB;
    private RoutesList filter;
    private Button directionFilterButton;
    private String directionFilter;
    private ArrayList<ArrayList<Transport>> allForecast = new ArrayList<>();
    private ArrayList<String> directionOptions = new ArrayList<>();
    private final Handler forecastHandler = new Handler(Looper.getMainLooper());
    private Future<?> forecastFuture;
    private WamHttpCancel forecastCancel;
    private long forecastRequestGeneration;
    private final Handler autoUpdateHandler = new Handler(Looper.getMainLooper());
    private final Runnable autoUpdateTick = new Runnable() {
        @Override
        public void run() {
            if (isFinishing() || isDestroyed()
                    || !PreferenceStorage.isForecastAutoUpdateEnabled(ForecastActivity.this)) {
                return;
            }
            if (ForecastActivity.this.forecastFuture == null) {
                ForecastActivity.this.startForecastLoad();
            }
            autoUpdateHandler.postDelayed(this, updateIntervalSec * 1000L);
        }
    };
    private ForecastListAdapter mAdapter;
    private BottomSheetBehavior mBottomSheetBehavior;
    private Calendar mCalendar;
    private TextView mLastUpdate;
    private TextView mNoTransport;
    private TextView mOfflineBanner;
    private RecyclerView mRecyclerView;
    private SwipeRefreshLayout mSwipeLayout;
    private Toolbar mToolbar;
    private TextView mToolbarSubtitle;
    private TextView mToolbarTitle;
    private TransportMapFragment mapFragment;
    private boolean progressIsShow;
    private TextView rGos;
    private TextView rName;
    private TextView rStop;
    private TextView rTime;
    private Button routeStopsButton;
    private Transport selectedMapTrip;
    private NewStop stop;
    private TabHost tabs;
    private ArrayList<Transport> transportForMap;
    private int updateIntervalSec;
    public boolean wamAnnounceResult;
    private long lastCacheAnnouncedAt = -1L;
    private WamTripSpeech announcementSpeech;
    private String announcementSpeechEngine = "";
    private float announcementSpeechRate = -1.0f;

    /** Крупная кнопка «Начать поездку» внизу экрана прогноза остановки. */
    private Button tripButton;
    private Button tripDestinationButton;
    private TextView tripStatus;
    private NewStop pendingDestination;
    private WamReminder pendingReminder;
    private boolean tripNotificationAsked;
    private final Handler tripHandler = new Handler(Looper.getMainLooper());
    private final Runnable tripPoll = new Runnable() {
        @Override
        public void run() {
            try {
                updateTripButton();
            } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
            tripHandler.postDelayed(this, 1500L);
        }
    };

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$showAdditionalTransportDialog$3(DialogInterface dialogInterface, int i) {
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$showAdditionalTransportDialog$4(DialogInterface dialogInterface, int i) {
    }

    @Override // com.noillicedert.bus_unofficial_client.fragments.TransportMapFragment.OnFragmentInteractionListener
    public void markerClicked(NewStop newStop) {
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // androidx.appcompat.app.AppCompatActivity, androidx.fragment.app.FragmentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    public void onCreate(Bundle bundle) {
        if (WamSettings.isNightNow(this)) {
            setTheme(R.style.DarkAppTheme);
        }
        super.onCreate(bundle);
        installBackHandler();
        if (bundle != null) {
            String savedDirection = bundle.getString("wam_direction_filter");
            if (savedDirection != null && savedDirection.length() > 0) {
                this.directionFilter = savedDirection;
            }
        }
        String forecastCityId = getIntent().getStringExtra("cityId");
        GlobalDatabaseHelper globalDatabase = new GlobalDatabaseHelper(this);
        if (forecastCityId == null || forecastCityId.length() == 0
                || !globalDatabase.isCityInDB(forecastCityId)) {
            forecastCityId = GlobalDatabaseHelper.getCurrentCityId(this);
        }
        this.cityDB = CityDatabaseHelper.getInstance(this, forecastCityId);
        this.cityConfig = globalDatabase.getCityInfo(forecastCityId);
        initUI();
        Toolbar.OnMenuItemClickListener onMenuItemClickListener = getOnMenuItemClickListener();
        this.mCalendar = GregorianCalendar.getInstance();
        this.mToolbar.setOnMenuItemClickListener(onMenuItemClickListener);
        this.transportForMap = new ArrayList<>();
        int intExtra = getIntent().getIntExtra(" stId", 88);
        String stringExtra = getIntent().getStringExtra("stType");
        boolean booleanExtra = getIntent().getBooleanExtra("isFav", false);
        this.updateIntervalSec = PreferenceStorage.getAutoUpdateInterval(this);
        if (booleanExtra) {
            FavoriteStop favoriteStation = this.cityDB.getFavoriteStation(new StopId(intExtra, stringExtra));
            this.stop = favoriteStation;
            this.filter = favoriteStation.getFilter();
        } else {
            this.stop = this.cityDB.getStation(intExtra, Integer.parseInt(stringExtra));
            this.filter = null;
        }
        this.mToolbarTitle.setText(this.stop.getName());
        this.mToolbarSubtitle.setText(this.stop.getDescr());
        WamHeaderA11y.installStopHeader(this);
        updateTripButton();
        focusUpButtonForTalkBack();
        announceStopForTalkBack();
    }

    /** При открытии остановки TalkBack называет, на какую остановку зашли. */
    private void announceStopForTalkBack() {
        try {
            if (this.stop == null) {
                return;
            }
            String name = this.stop.getName();
            String descr = this.stop.getDescr();
            StringBuilder message = new StringBuilder();
            if (name != null && name.trim().length() > 0) {
                message.append("Остановка: ").append(name.trim());
            }
            if (descr != null && descr.trim().length() > 0) {
                if (message.length() > 0) {
                    message.append(", ");
                }
                message.append(descr.trim());
            }
            if (message.length() == 0) {
                return;
            }
            final String text = message.toString();
            final View decor = getWindow().getDecorView();
            decor.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!isFinishing() && !isDestroyed()) {
                            decor.announceForAccessibility(text);
                        }
                    } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
                }
            }, 950L);
        } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
    }

    /** При открытии остановки TalkBack начинает с кнопки «Перейти вверх». */
    private void focusUpButtonForTalkBack() {
        try {
            final View up = findViewWithDescription(this.mToolbar, "Перейти вверх");
            if (up == null) {
                return;
            }
            up.postDelayed(new Runnable() {
                @Override
                public void run() {
                    try {
                        if (!isFinishing() && !isDestroyed() && up.isAttachedToWindow()
                                && !up.isAccessibilityFocused()) {
                            up.performAccessibilityAction(
                                    AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                        }
                    } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
                }
            }, 450L);
        } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
    }

    private static View findViewWithDescription(View view, String description) {
        if (view == null) {
            return null;
        }
        CharSequence own = view.getContentDescription();
        if (own != null && description.contentEquals(own)) {
            return view;
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                View found = findViewWithDescription(group.getChildAt(i), description);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private Toolbar.OnMenuItemClickListener getOnMenuItemClickListener() {
        return new Toolbar.OnMenuItemClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$QG9B7gYAt-J9dayaob_Xmi4mbNQ
            @Override // androidx.appcompat.widget.Toolbar.OnMenuItemClickListener
            public final boolean onMenuItemClick(MenuItem menuItem) {
                return ForecastActivity.lambda$getOnMenuItemClickListener$0(ForecastActivity.this, menuItem);
            }
        };
    }

    public static /* synthetic */ boolean lambda$getOnMenuItemClickListener$0(ForecastActivity forecastActivity, MenuItem menuItem) {
        int itemId = menuItem.getItemId();
        if (itemId == R.id.action_add_transport) {
            forecastActivity.showAdditionalTransportDialog();
        } else if (itemId == R.id.action_autorefresh) {
            boolean z = !menuItem.isChecked();
            PreferenceStorage.setForecastAutoUpdateEnabled(forecastActivity, z);
            menuItem.setChecked(z);
            if (menuItem.isChecked()) {
                forecastActivity.refreshData();
            } else {
                forecastActivity.stopAutoUpdateSchedule();
            }
        } else if (itemId == R.id.action_favorite) {
            if (forecastActivity.cityDB.isFavoriteStop(forecastActivity.stop)) {
                forecastActivity.cityDB.deleteFavoriteStop(forecastActivity.stop);
                Toast.makeText(forecastActivity, forecastActivity.getString(R.string.fav_stop_deleted, new Object[]{forecastActivity.stop.getName()}), android.widget.Toast.LENGTH_SHORT).show();
                menuItem.setIcon(Storage.getColoredDrawable(forecastActivity, R.drawable.all_staroutlined_24dp, R.color.icons));
                menuItem.setTitle(R.string.add_to_fav);
            } else {
                forecastActivity.cityDB.insertFavoriteStop(forecastActivity.stop);
                Toast.makeText(forecastActivity, forecastActivity.getString(R.string.fav_stop_added, new Object[]{forecastActivity.stop.getName()}), android.widget.Toast.LENGTH_SHORT).show();
                menuItem.setIcon(Storage.getColoredDrawable(forecastActivity, R.drawable.all_starfilled_24dp, R.color.favorite));
                menuItem.setTitle(R.string.delete_from_fav);
            }
        } else if (itemId == R.id.action_filter) {
            forecastActivity.showFilterDialog();
        } else if (itemId == R.id.action_refresh) {
            forecastActivity.wamAnnounceResult = true;
            forecastActivity.refreshData();
        } else {
            forecastActivity.finish();
        }
        return false;
    }

    private void showAdditionalTransportDialog() {
        final ArrayList<RoutesList> routesTypesAmountInRList = this.cityDB.getRoutesTypesAmountInRList();
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        if (routesTypesAmountInRList.size() > 0) {
            final MergedRoutesList mergedRoutesListForStop = this.cityDB.getMergedRoutesListForStop(this.stop.getStopId());
            String[] strArr = new String[routesTypesAmountInRList.size()];
            final boolean[] zArr = new boolean[routesTypesAmountInRList.size()];
            for (int i = 0; i < routesTypesAmountInRList.size(); i++) {
                strArr[i] = routesTypesAmountInRList.get(i).getName();
                zArr[i] = mergedRoutesListForStop.containsRoutesList(routesTypesAmountInRList.get(i).getId());
            }
            builder.setTitle("Выберите список для добавления маршрутов");
            builder.setMultiChoiceItems(strArr, zArr, new DialogInterface.OnMultiChoiceClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$44SvxmfROkg_0l9pBGwAK9BYgMk
                @Override // android.content.DialogInterface.OnMultiChoiceClickListener
                public final void onClick(DialogInterface dialogInterface, int i2, boolean z) {
                    ForecastActivity.lambda$showAdditionalTransportDialog$1(zArr, dialogInterface, i2, z);
                }
            });
            builder.setPositiveButton("ОК", new DialogInterface.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$SHT57AHt_TKnzC6k6c72JpymCLc
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i2) {
                    ForecastActivity.lambda$showAdditionalTransportDialog$2(ForecastActivity.this, routesTypesAmountInRList, zArr, mergedRoutesListForStop, dialogInterface, i2);
                }
            });
            builder.setNegativeButton("Отмена", new DialogInterface.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$BxLPtAQupEbWtBP9FYGIJBMx3GM
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i2) {
                    ForecastActivity.lambda$showAdditionalTransportDialog$3(dialogInterface, i2);
                }
            });
        } else {
            builder.setTitle("Списки маршрутов не найдены");
            builder.setMessage("Для отображения на карте дополнительного транспорта необходимо создать список маршрутов.");
            builder.setPositiveButton("ОК", new DialogInterface.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$OR_LTU4xh-esDLPtxCczac4aI2I
                @Override // android.content.DialogInterface.OnClickListener
                public final void onClick(DialogInterface dialogInterface, int i2) {
                    ForecastActivity.lambda$showAdditionalTransportDialog$4(dialogInterface, i2);
                }
            });
        }
        builder.create().show();
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$showAdditionalTransportDialog$1(boolean[] zArr, DialogInterface dialogInterface, int i, boolean z) {
        zArr[i] = z;
    }

    public static /* synthetic */ void lambda$showAdditionalTransportDialog$2(ForecastActivity forecastActivity, ArrayList arrayList, boolean[] zArr, MergedRoutesList mergedRoutesList, DialogInterface dialogInterface, int i) {
        for (int i2 = 0; i2 < arrayList.size(); i2++) {
            RoutesList routesList = (RoutesList) arrayList.get(i2);
            if (zArr[i2] && !mergedRoutesList.containsRoutesList(routesList.getId())) {
                forecastActivity.cityDB.bindRoutesListToFavoriteStop(forecastActivity.stop.getStopId(), routesList.getId());
            } else if (!zArr[i2] && mergedRoutesList.containsRoutesList(routesList.getId())) {
                forecastActivity.cityDB.unbindRoutesListFromFavoriteStop(forecastActivity.stop.getStopId(), routesList.getId());
            }
        }
        Toast.makeText(forecastActivity, "Добавленные маршруты появятся на карте после получения следующего прогноза.", android.widget.Toast.LENGTH_LONG).show();
    }

    private void showFilterDialog() {
        final ArrayList<RoutesList> routesTypesAmountInRList = this.cityDB.getRoutesTypesAmountInRList();
        String[] strArr = new String[routesTypesAmountInRList.size() + 1];
        int i = 0;
        strArr[0] = "Без фильтрации";
        while (i < routesTypesAmountInRList.size()) {
            int i2 = i + 1;
            strArr[i2] = routesTypesAmountInRList.get(i).getName();
            i = i2;
        }
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Выберите фильтр");
        builder.setItems(strArr, new DialogInterface.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$NUUjZz5y5rFRVKmG6ILomwxrzb4
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i3) {
                ForecastActivity.lambda$showFilterDialog$5(ForecastActivity.this, routesTypesAmountInRList, dialogInterface, i3);
            }
        });
        builder.create().show();
    }

    public static /* synthetic */ void lambda$showFilterDialog$5(ForecastActivity forecastActivity, ArrayList arrayList, DialogInterface dialogInterface, int i) {
        long j;
        int i2 = i - 1;
        if (i2 >= 0) {
            j = ((RoutesList) arrayList.get(i2)).getId();
            forecastActivity.filter = forecastActivity.cityDB.getRoutesList(j);
        } else {
            j = -1;
            forecastActivity.filter = null;
        }
        forecastActivity.cityDB.bindFilterToFavoriteStop(forecastActivity.stop.getStopId(), j);
        if (forecastActivity.filter != null) {
            Toast.makeText(forecastActivity, "Фильтр " + forecastActivity.filter.getName() + " будет применён при следующем получении прогноза", android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(forecastActivity, "Следующий полученный прогноз будет отображён без фильтрации", android.widget.Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (this.directionFilter != null) {
            outState.putString("wam_direction_filter", this.directionFilter);
        }
    }

    /**
     * Оставляет в прогнозе только рейсы выбранного направления. Направление
     * берётся из ответа сервера (поле where); если оно не пришло, фильтр не
     * показывается.
     */
    private ArrayList<ArrayList<Transport>> filterForecastByDirection(
            ArrayList<ArrayList<Transport>> data) {
        if (this.directionFilter == null || data == null) {
            return data;
        }
        ArrayList<ArrayList<Transport>> result = new ArrayList<>();
        for (int i = 0; i < data.size(); i++) {
            ArrayList<Transport> group = data.get(i);
            if (group == null) {
                continue;
            }
            ArrayList<Transport> visible = new ArrayList<>();
            for (int j = 0; j < group.size(); j++) {
                Transport transport = group.get(j);
                String direction = transport == null || transport.direction == null
                        ? "" : transport.direction.trim();
                if (this.directionFilter.equals(direction)) {
                    visible.add(transport);
                }
            }
            if (!visible.isEmpty()) {
                result.add(visible);
            }
        }
        return result;
    }

    private void updateDirectionFilterUi(ArrayList<ArrayList<Transport>> data) {
        TreeSet<String> values = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        if (data != null) {
            for (int i = 0; i < data.size(); i++) {
                ArrayList<Transport> group = data.get(i);
                if (group == null) {
                    continue;
                }
                for (int j = 0; j < group.size(); j++) {
                    Transport transport = group.get(j);
                    String direction = transport == null || transport.direction == null
                            ? "" : transport.direction.trim();
                    if (direction.length() > 0) {
                        values.add(direction);
                    }
                }
            }
        }
        this.directionOptions = new ArrayList<>(values);
        if (this.directionFilterButton == null) {
            return;
        }
        boolean show = this.directionOptions.size() >= 2 || this.directionFilter != null;
        this.directionFilterButton.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            String label = this.directionFilter == null
                    ? "Направление: все"
                    : "Направление: " + this.directionFilter;
            if (!label.contentEquals(this.directionFilterButton.getText())) {
                this.directionFilterButton.setText(label);
            }
        }
    }

    private void showDirectionDialog() {
        final ArrayList<String> labels = new ArrayList<>();
        final ArrayList<String> values = new ArrayList<>();
        labels.add("Все направления");
        values.add(null);
        for (int i = 0; i < this.directionOptions.size(); i++) {
            labels.add(this.directionOptions.get(i));
            values.add(this.directionOptions.get(i));
        }
        if (this.directionFilter != null && !this.directionOptions.contains(this.directionFilter)) {
            labels.add(this.directionFilter + " (сейчас нет в прогнозе)");
            values.add(this.directionFilter);
        }
        int checked = 0;
        if (this.directionFilter != null) {
            for (int i = 0; i < values.size(); i++) {
                if (this.directionFilter.equals(values.get(i))) {
                    checked = i;
                    break;
                }
            }
        }
        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Направление")
                .setSingleChoiceItems(labels.toArray(new String[0]), checked,
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialogInterface, int which) {
                                applyDirectionFilter(values.get(which));
                                dialogInterface.dismiss();
                            }
                        })
                .setNegativeButton("Отмена", null)
                .create();
        dialog.show();
    }

    private void applyDirectionFilter(String direction) {
        this.directionFilter = direction;
        ArrayList<ArrayList<Transport>> visible = filterForecastByDirection(this.allForecast);
        if (this.mAdapter != null) {
            Parcelable savedState = this.mRecyclerView.getLayoutManager()
                    .onSaveInstanceState();
            this.mAdapter.updateData(visible);
            this.mRecyclerView.getLayoutManager().onRestoreInstanceState(savedState);
        }
        updateDirectionFilterUi(this.allForecast);
        if (!this.allForecast.isEmpty() && (visible == null || visible.isEmpty())) {
            this.mNoTransport.setVisibility(View.VISIBLE);
            this.mNoTransport.setText("В выбранном направлении транспорта сейчас нет. "
                    + "Нажмите «Направление», чтобы показать все.");
        } else if (!this.allForecast.isEmpty()) {
            this.mNoTransport.setVisibility(View.GONE);
        }
        String message = direction == null
                ? "Показаны все направления"
                : "Показаны маршруты в направлении «" + direction + "»";
        if (this.mSwipeLayout != null) {
            this.mSwipeLayout.announceForAccessibility(message);
        }
    }

    private void initUI() {
        setContentView(R.layout.activity_forecast);
        this.mToolbar = (Toolbar) findViewById(R.id.toolbarF);
        this.mToolbarTitle = (TextView) this.mToolbar.findViewById(R.id.forecast_toolbar_title);
        this.mToolbarSubtitle = (TextView) this.mToolbar.findViewById(R.id.forecast_toolbar_subtitle);
        this.mLastUpdate = (TextView) findViewById(R.id.update_time);
        this.mNoTransport = (TextView) findViewById(R.id.no_transport);
        this.mOfflineBanner = (TextView) findViewById(R.id.forecast_offline_banner);
        this.tripStatus = (TextView) findViewById(R.id.trip_start_status);
        this.tripButton = (Button) findViewById(R.id.trip_start_button);
        this.tripDestinationButton = (Button) findViewById(R.id.trip_destination_button);
        this.directionFilterButton = (Button) findViewById(R.id.forecast_direction_filter);
        if (this.directionFilterButton != null) {
            this.directionFilterButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    showDirectionDialog();
                }
            });
        }
        if (this.tripButton != null) {
            this.tripButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    pendingDestination = null;
                    onTripButtonClicked();
                }
            });
        }
        if (this.tripDestinationButton != null) {
            this.tripDestinationButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    onDestinationButtonClicked();
                }
            });
        }
        setSupportActionBar(this.mToolbar);
        ActionBar supportActionBar = getSupportActionBar();
        if (supportActionBar != null) {
            supportActionBar.setDisplayHomeAsUpEnabled(true);
        }
        initializeTabs();
        this.mSwipeLayout = (SwipeRefreshLayout) findViewById(R.id.swipe_refresh);
        this.mSwipeLayout.setColorSchemeResources(R.color.primary, R.color.accent);
        this.mSwipeLayout.setOnRefreshListener(new SwipeRefreshLayout.OnRefreshListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$HXiRpccLZ2ZQNM5F_0nNnlzGMMw
            @Override // androidx.swiperefreshlayout.widget.SwipeRefreshLayout.OnRefreshListener
            public final void onRefresh() {
                ForecastActivity forecastActivity = ForecastActivity.this;
                forecastActivity.wamAnnounceResult = true;
                forecastActivity.refreshData();
            }
        });
        this.mBottomSheetBehavior = BottomSheetBehavior.from(findViewById(R.id.bottom_sheet));
        this.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
        this.mBottomSheetBehavior.setBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() { // from class: com.noillicedert.bus_unofficial_client.activities.ForecastActivity.1
            @Override // com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
            public void onSlide(View view, float f) {
            }

            @Override // com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
            public void onStateChanged(View view, int i) {
                if (i == 5) {
                    ForecastActivity.this.mapFragment.clearRoutesCoordinates();
                    ForecastActivity.this.getSupportActionBar().setHomeAsUpIndicator(0);
                }
                if (i == 3 || i == 4) {
                    ForecastActivity.this.getSupportActionBar().setHomeAsUpIndicator(Storage.getColoredDrawable(ForecastActivity.this, R.drawable.all_close_24dp, R.color.icons));
                }
            }
        });
        this.rName = (TextView) findViewById(R.id.route_name);
        this.rStop = (TextView) findViewById(R.id.route_stop);
        this.rTime = (TextView) findViewById(R.id.route_time);
        this.rGos = (TextView) findViewById(R.id.route_gos);
        this.routeStopsButton = (Button) findViewById(R.id.route_stops_button);
        if (this.routeStopsButton != null) {
            this.routeStopsButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (ForecastActivity.this.selectedMapTrip != null) {
                        TripStopsActivity.start(ForecastActivity.this,
                                ForecastActivity.this.selectedMapTrip,
                                ForecastActivity.this.cityConfig.getId());
                    }
                }
            });
        }
        ((FloatingActionButton) findViewById(R.id.fh_fab_zoom_in)).setOnClickListener(new View.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$M7hNA-FodYWs0C655byWWqQPmn4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ForecastActivity.lambda$initUI$6(ForecastActivity.this, view);
            }
        });
        ((FloatingActionButton) findViewById(R.id.fh_fab_zoom_out)).setOnClickListener(new View.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$SPYfFl63b2_pVdtru3ScmCPfEPk
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                ForecastActivity.lambda$initUI$7(ForecastActivity.this, view);
            }
        });
    }

    public static /* synthetic */ void lambda$initUI$6(ForecastActivity forecastActivity, View view) {
        if (forecastActivity.mapFragment != null) {
            forecastActivity.mapFragment.zoomIn();
        }
    }

    public static /* synthetic */ void lambda$initUI$7(ForecastActivity forecastActivity, View view) {
        if (forecastActivity.mapFragment != null) {
            forecastActivity.mapFragment.zoomOut();
        }
    }

    @Override // android.app.Activity
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.forecast, menu);
        MenuItem findItem = menu.findItem(R.id.action_favorite);
        if (this.tabs != null && this.tabs.getCurrentTabTag().equals("map")) {
            menu.removeItem(findItem.getItemId());
            menu.removeItem(R.id.action_filter);
        } else if (this.cityDB.isFavoriteStop(this.stop)) {
            findItem.setIcon(Storage.getColoredDrawable(this, R.drawable.all_starfilled_24dp, R.color.favorite));
            findItem.setTitle(R.string.delete_from_fav);
        }
        getMenuInflater().inflate(R.menu.auto_refresh_item, menu);
        menu.findItem(R.id.action_autorefresh).setChecked(PreferenceStorage.isForecastAutoUpdateEnabled(this));
        MenuTintUtils.tintAllIcons(menu);
        getWindow().getDecorView().post(new Runnable() {
            @Override
            public void run() {
                WamA11yScreens.fixTree(getWindow().getDecorView());
            }
        });
        return super.onCreateOptionsMenu(menu);
    }

    @Override // android.app.Activity
    public void finish() {
        setResult(-1);
        super.finish();
    }

    @Override // android.app.Activity
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        if (this.mBottomSheetBehavior.getState() == com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN) {
            finish();
        } else {
            this.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
        }
        return super.onOptionsItemSelected(menuItem);
    }

    private void installBackHandler() {
        getOnBackPressedDispatcher().addCallback(this,
                new androidx.activity.OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        if (mBottomSheetBehavior.getState()
                                != com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN) {
                            mBottomSheetBehavior.setState(
                                    com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
                        } else {
                            setEnabled(false);
                            ForecastActivity.this.getOnBackPressedDispatcher().onBackPressed();
                        }
                    }
                });
    }

    public void refreshData() {
        if (!this.mSwipeLayout.isRefreshing()) {
            this.mSwipeLayout.setRefreshing(true);
        }
        if (PreferenceStorage.isForecastAutoUpdateEnabled(this)) {
            scheduleAutoUpdate();
            return;
        }
        startForecastLoad();
    }

    /** Запускает загрузку без ссылки на Activity в фоновой задаче. */
    private void startForecastLoad() {
        cancelForecastLoad();
        final long generation = forecastRequestGeneration;
        final WamHttpCancel cancel = new WamHttpCancel();
        forecastCancel = cancel;
        final ForecastLoader.Request request = new ForecastLoader.Request(
                getApplicationContext(), cityDB, cityConfig, stop, snapshotFilter(filter), cancel);
        try {
            forecastFuture = FORECAST_EXECUTOR.submit(new Runnable() {
                @Override
                public void run() {
                    final ForecastLoader.Result result = ForecastLoader.load(request);
                    if (Thread.currentThread().isInterrupted()) {
                        return;
                    }
                    forecastHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (generation != forecastRequestGeneration
                                    || isFinishing() || isDestroyed()) {
                                return;
                            }
                            forecastFuture = null;
                            forecastCancel = null;
                            applyForecastResult(result);
                        }
                    });
                }
            });
        } catch (RejectedExecutionException error) {
            forecastFuture = null;
            Log.e(TAG, "forecast executor rejected task", error);
            if (mSwipeLayout != null && mSwipeLayout.isRefreshing()) {
                mSwipeLayout.setRefreshing(false);
            }
        }
    }

    private static RoutesList snapshotFilter(RoutesList source) {
        if (source == null) {
            return null;
        }
        RoutesList copy = new RoutesList(source.getId(), source.getName());
        copy.addAll(source);
        copy.setDescription(source.getDescription());
        return copy;
    }

    /** Отменяет ожидающий и уже выполняющийся запрос; ответ после отмены игнорируется. */
    private void cancelForecastLoad() {
        forecastRequestGeneration++;
        forecastHandler.removeCallbacksAndMessages(null);
        WamHttpCancel cancel = forecastCancel;
        forecastCancel = null;
        if (cancel != null) {
            cancel.cancel();
        }
        Future<?> running = forecastFuture;
        forecastFuture = null;
        if (running != null) {
            running.cancel(true);
        }
    }

    private void scheduleAutoUpdate() {
        autoUpdateHandler.removeCallbacks(autoUpdateTick);
        int autoUpdateInterval = PreferenceStorage.getAutoUpdateInterval(this);
        if (autoUpdateInterval > 0) {
            autoUpdateInterval = 15;
        }
        if (autoUpdateInterval <= 0) {
            autoUpdateInterval = 15;
        }
        this.updateIntervalSec = autoUpdateInterval;
        autoUpdateHandler.postDelayed(autoUpdateTick, 0L);
    }

    private void stopAutoUpdateSchedule() {
        autoUpdateHandler.removeCallbacks(autoUpdateTick);
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    public void onResume() {
        super.onResume();
        StopWatchService.stop(this);
        requestStopWatchNotificationIfNeeded();
        refreshData();
        tripHandler.removeCallbacks(tripPoll);
        tripHandler.post(tripPoll);
    }

    /**
     * Фоновые объявления при заблокированном экране используют постоянное
     * уведомление. Спрашиваем разрешение при открытии остановки, пока экран
     * ещё разблокирован; один раз на установку.
     */
    private void requestStopWatchNotificationIfNeeded() {
        if (!PreferenceStorage.isForecastAutoUpdateEnabled(this)
                || WamPermissions.hasNotifications(this)) {
            return;
        }
        if (WamPermissions.markAskedOnce(this, "stop_watch_notifications")) {
            WamPermissions.requestNotifications(this, REQUEST_STOPWATCH_NOTIFICATIONS);
        }
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    public void onPause() {
        super.onPause();
        tripHandler.removeCallbacks(tripPoll);
        boolean screenOff = false;
        try {
            PowerManager powerManager = (PowerManager) getSystemService(POWER_SERVICE);
            screenOff = powerManager != null && !powerManager.isInteractive();
        } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
        if (screenOff && PreferenceStorage.isForecastAutoUpdateEnabled(this)) {
            // Экран заблокирован: не прекращаем обновление остановки, а
            // уведомление и wake lock не дают процессу уснуть.
            if (this.stop != null && this.cityConfig != null && this.stop.getStopId() != null) {
                StopWatchService.start(this, this.cityConfig.getId(),
                        this.stop.getStopId().getId(), this.stop.getStopId().getType(),
                        this.stop.getName());
            }
        } else {
            stopForecastUpdates();
            StopWatchService.stop(this);
        }
    }

    private void stopForecastUpdates() {
        stopAutoUpdateSchedule();
        cancelForecastLoad();
    }

    @Override
    public void onDestroy() {
        StopWatchService.stop(this);
        stopForecastUpdates();
        if (this.announcementSpeech != null) {
            this.announcementSpeech.shutdown();
            this.announcementSpeech = null;
        }
        super.onDestroy();
    }

    private WamTripSpeech announcementSpeech() {
        String engine = WamSpeech.selectedEngine(this);
        float rate = TripPrefs.speechRate(this);
        if (this.announcementSpeech == null
                || !engine.equals(this.announcementSpeechEngine)
                || rate != this.announcementSpeechRate) {
            if (this.announcementSpeech != null) {
                this.announcementSpeech.shutdown();
                this.announcementSpeech = null;
            }
            this.announcementSpeech = new WamTripSpeech(this, rate, engine);
            this.announcementSpeechEngine = engine;
            this.announcementSpeechRate = rate;
        }
        return this.announcementSpeech;
    }

    // ------------------------------------------------------------------
    // Большая кнопка «Начать поездку» внизу прогноза остановки
    // ------------------------------------------------------------------

    private void onTripButtonClicked() {
        if (TripService.isRunning()) {
            pendingDestination = null;
            sendTripAction(TripService.ACTION_STOP);
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED) {
                showTripApproximateDialog();
                return;
            }
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_TRIP_LOCATION);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && !tripNotificationAsked
                && ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED) {
            tripNotificationAsked = true;
            ActivityCompat.requestPermissions(this,
                    new String[]{"android.permission.POST_NOTIFICATIONS"}, REQUEST_TRIP_NOTIFICATIONS);
            return;
        }
        continueTripStart();
    }

    private void continueTripStart() {
        NewStop destination = pendingDestination;
        pendingDestination = null;
        launchTripService(destination);
    }

    private void onDestinationButtonClicked() {
        if (TripService.isRunning()) {
            pendingDestination = null;
            sendTripAction(TripService.ACTION_STOP);
            return;
        }
        pendingDestination = stop;
        onTripButtonClicked();
    }

    /** Запускает поездку только по расстоянию до выбранной остановки. */
    private void launchTripService(NewStop destination) {
        try {
            Intent intent = new Intent(this, TripService.class);
            intent.setAction(TripService.ACTION_START);
            if (destination != null) {
                intent.putExtra(TripService.EXTRA_DEST_NAME, destination.getName());
                intent.putExtra(TripService.EXTRA_DEST_LAT,
                        destination.getCoord().getLatitudeE6() / 1000000.0d);
                intent.putExtra(TripService.EXTRA_DEST_LON,
                        destination.getCoord().getLongitudeE6() / 1000000.0d);
            }
            ContextCompat.startForegroundService(this, intent);
            Toast.makeText(this, destination != null
                            ? "Поездка до «" + destination.getName() + "» включена. Слежу за расстоянием до цели."
                            : "Объявление остановок включено. Экран можно погасить.",
                    Toast.LENGTH_SHORT).show();
            tripHandler.removeCallbacks(tripPoll);
            tripHandler.postDelayed(tripPoll, 500L);
        } catch (Exception | LinkageError error) {
            Toast.makeText(this, "Не удалось запустить поездку: "
                    + error.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }
    private void sendTripAction(String action) {
        try {
            Intent intent = new Intent(this, TripService.class);
            intent.setAction(action);
            startService(intent);
            Toast.makeText(this, "Объявление остановок выключено", Toast.LENGTH_SHORT).show();
            tripHandler.removeCallbacks(tripPoll);
            tripHandler.postDelayed(tripPoll, 400L);
        } catch (Exception | LinkageError error) {
            Toast.makeText(this, "Не удалось остановить объявления: "
                    + error.getClass().getSimpleName(), Toast.LENGTH_LONG).show();
        }
    }

    /** Обновляет подпись кнопки и строку состояния над ней. */
    private void updateTripButton() {
        if (this.tripButton == null) {
            return;
        }
        boolean running = TripService.isRunning();
        String label = getString(running ? R.string.trip_stop : R.string.trip_start);
        if (!label.contentEquals(this.tripButton.getText())) {
            this.tripButton.setText(label);
        }
        if (this.tripDestinationButton != null) {
            this.tripDestinationButton.setVisibility(running ? View.GONE : View.VISIBLE);
        }
        if (this.tripStatus == null) {
            return;
        }
        if (running) {
            TripService.Snapshot snapshot = TripService.snapshot();
            String tripState = TripService.statusText(snapshot.status);
            String text = snapshot.destinationName != null && snapshot.destinationName.length() > 0
                    ? "Поездка до «" + snapshot.destinationName + "» включена"
                    : "Объявление остановок включено";
            if (snapshot.destinationName == null
                    && tripState != null && tripState.length() > 0 && !"В пути".equals(tripState)) {
                text = text + " · " + tripState;
            }
            if (!text.contentEquals(this.tripStatus.getText())) {
                this.tripStatus.setText(text);
            }
            this.tripStatus.setVisibility(View.VISIBLE);
        } else {
            this.tripStatus.setVisibility(View.GONE);
        }
    }

    private void showTripLocationDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Нужен доступ к геолокации")
                .setMessage("Без геолокации приложение не знает, где вы находитесь, "
                        + "и не может объявлять остановки. Разрешите доступ в настройках приложения.")
                .setPositiveButton("Открыть настройки", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openAppSettings();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showTripApproximateDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Нужен точный доступ")
                .setMessage("Остановки объявляются за 250 метров, поэтому нужен точный доступ "
                        + "к геолокации, а не приблизительный. Разрешите «Точно» в настройках приложения.")
                .setPositiveButton("Открыть настройки", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        openAppSettings();
                    }
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void openAppSettings() {
        try {
            Intent intent = new Intent("android.settings.APPLICATION_DETAILS_SETTINGS",
                    Uri.parse("package:" + getPackageName()));
            intent.addCategory("android.intent.category.DEFAULT");
            intent.setFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
    }

    private void initializeTabs() {
        this.tabs = (TabHost) findViewById(R.id.TabHost02);
        this.tabs.setup();
        // Корневой TabHost иначе получает начальный фокус TalkBack, но не имеет
        // подписи и ничего не озвучивает. Детям фокус по-прежнему доступен.
        this.tabs.setFocusable(false);
        this.tabs.setFocusableInTouchMode(false);
        this.tabs.setDescendantFocusability(android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS);
        TabHost.TabSpec newTabSpec = this.tabs.newTabSpec("list");
        newTabSpec.setIndicator("Список");
        this.mRecyclerView = (RecyclerView) findViewById(R.id.forecast_list);
        this.mRecyclerView.setHasFixedSize(true);
        this.mRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        this.mRecyclerView.addItemDecoration(new DividerItemDecoration(this, 1));
        // Автообновление прогноза перерисовывает строки сразу. Аниматор
        // RecyclerView на промежуточных кадрах делает текст полупрозрачным,
        // и Accessibility Scanner успевает зафиксировать ложное замечание
        // о контрасте. Анимация обновления здесь не нужна.
        this.mRecyclerView.setItemAnimator(null);
        newTabSpec.setContent(R.id.first_tab);
        TabHost.TabSpec newTabSpec2 = this.tabs.newTabSpec("map");
        this.tabs.setOnTabChangedListener(new TabHost.OnTabChangeListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$1NcZvIeYwSyBU0WWFmAJHX_bZM0
            @Override // android.widget.TabHost.OnTabChangeListener
            public final void onTabChanged(String str) {
                ForecastActivity.lambda$initializeTabs$9(ForecastActivity.this, str);
            }
        });
        newTabSpec2.setIndicator("Карта");
        newTabSpec2.setContent(R.id.map_tab);
        ((FrameLayout) findViewById(R.id.layout_for_map)).removeAllViews();
        this.tabs.addTab(newTabSpec);
        this.tabs.addTab(newTabSpec2);
        this.tabs.setCurrentTabByTag("list");
        decorateForecastTabs();
    }

    private void decorateForecastTabs() {
        try {
            TabWidget tabWidget = findViewById(android.R.id.tabs);
            if (tabWidget == null) {
                return;
            }
            allowForecastTabsToGrow(tabWidget);
            int count = tabWidget.getChildCount();
            for (int i = 0; i < count; i++) {
                View tab = tabWidget.getChildAt(i);
                if (tab == null) {
                    continue;
                }
                final String label = i == 0 ? "Список"
                        : (i == 1 ? "Карта" : "Вкладка " + (i + 1));
                tab.setContentDescription(label);
                if (tab instanceof android.view.ViewGroup) {
                    android.view.ViewGroup group = (android.view.ViewGroup) tab;
                    for (int j = 0; j < group.getChildCount(); j++) {
                        View child = group.getChildAt(j);
                        if (child instanceof TextView) {
                            child.setImportantForAccessibility(
                                    View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                        }
                    }
                }
                ViewCompat.setAccessibilityDelegate(tab,
                        new AccessibilityDelegateCompat() {
                            @Override
                            public void onInitializeAccessibilityNodeInfo(
                                    View host, AccessibilityNodeInfoCompat info) {
                                super.onInitializeAccessibilityNodeInfo(host, info);
                                info.setRoleDescription("Вкладка");
                            }
                        });
            }
        } catch (Exception | LinkageError ignored) { android.util.Log.w("Wam", "suppressed exception", ignored); }
    }

    /**
     * Платформа задаёт вкладкам TabWidget точную высоту. При крупном шрифте
     * подписи должны переноситься без обрезки, поэтому высота — wrap_content,
     * а минимальная сенсорная цель 56 dp сохраняется.
     */
    private void allowForecastTabsToGrow(TabWidget tabWidget) {
        ViewGroup.LayoutParams widgetParams = tabWidget.getLayoutParams();
        if (widgetParams != null
                && widgetParams.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
            widgetParams.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            tabWidget.setLayoutParams(widgetParams);
        }
        int minHeight = Math.round(56.0f * getResources().getDisplayMetrics().density);
        int count = tabWidget.getChildCount();
        for (int i = 0; i < count; i++) {
            View tab = tabWidget.getChildAt(i);
            if (tab == null) {
                continue;
            }
            ViewGroup.LayoutParams params = tab.getLayoutParams();
            if (params != null && params.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
                params.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                tab.setLayoutParams(params);
            }
            if (tab.getMinimumHeight() < minHeight) {
                tab.setMinimumHeight(minHeight);
            }
        }
    }

    public static /* synthetic */ void lambda$initializeTabs$9(final ForecastActivity forecastActivity, String str) {
        forecastActivity.invalidateOptionsMenu();
        forecastActivity.decorateForecastTabs();
        if (str.equals("map")) {
            if (0 != 0) {
                new AlertDialog.Builder(forecastActivity).setMessage("Для отображения карты необходим доступ к накопителю.").setPositiveButton("Ок", new DialogInterface.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$MZLQ8rzBrXZE8KAga1qo1GIDT0M
                    @Override // android.content.DialogInterface.OnClickListener
                    public final void onClick(DialogInterface dialogInterface, int i) {
                        ActivityCompat.requestPermissions(forecastActivity, new String[]{"android.permission.WRITE_EXTERNAL_STORAGE"}, 123);
                    }
                }).show();
            } else if (forecastActivity.mapFragment != null) {
                forecastActivity.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
                forecastActivity.mapFragment.setStopPosition(forecastActivity.stop.getCoord());
                WamMapA11y.installStopMap(forecastActivity);
            } else {
                forecastActivity.mapFragment = new TransportMapFragment();
                FragmentTransaction beginTransaction = forecastActivity.getSupportFragmentManager().beginTransaction();
                beginTransaction.replace(R.id.layout_for_map, forecastActivity.mapFragment);
                beginTransaction.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN);
                beginTransaction.commitNowAllowingStateLoss();
                forecastActivity.mapFragment.setVehicles(forecastActivity.transportForMap);
                forecastActivity.mapFragment.setCenter(forecastActivity.stop.getCoord());
                forecastActivity.mapFragment.setStopPosition(forecastActivity.stop.getCoord());
                WamMapA11y.installStopMap(forecastActivity);
            }
        } else if (!str.equals("list") || forecastActivity.mBottomSheetBehavior == null) {
        } else {
            forecastActivity.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity, androidx.core.app.ActivityCompat.OnRequestPermissionsResultCallback
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        if (i == REQUEST_TRIP_LOCATION) {
            if (iArr.length > 0 && iArr[0] == PackageManager.PERMISSION_GRANTED) {
                continueTripStart();
            } else {
                pendingDestination = null;
                showTripLocationDialog();
            }
            return;
        }
        if (i == REQUEST_TRIP_NOTIFICATIONS) {
            continueTripStart();
            return;
        }
        if (i == REQUEST_STOPWATCH_NOTIFICATIONS) {
            if (!WamPermissions.hasNotifications(this)) {
                Toast.makeText(this,
                        "Фоновые объявления будут без уведомления: разрешите уведомления в настройках",
                        Toast.LENGTH_LONG).show();
            }
            return;
        }
        if (i == REQUEST_REMINDER_NOTIFICATIONS) {
            WamReminder reminder = pendingReminder;
            pendingReminder = null;
            if (reminder != null) {
                enableReminder(reminder);
                if (!WamPermissions.hasNotifications(this)) {
                    Toast.makeText(this,
                            "Напоминание включено, но уведомление будет скрыто без разрешения",
                            Toast.LENGTH_LONG).show();
                }
            }
            return;
        }
        if (i == 123) {
            if (iArr[0] != 0) {
                Toast.makeText(this, "Нет доступа к накопителю", android.widget.Toast.LENGTH_SHORT).show();
                this.tabs.setCurrentTab(0);
                return;
            }
            this.tabs.setCurrentTab(0);
            this.tabs.setCurrentTab(1);
            return;
        }
        super.onRequestPermissionsResult(i, strArr, iArr);
    }

    @Override
    public List<Transport> wamGetMapVehicles() {
        if (this.mapFragment != null) {
            ArrayList<Transport> fromMap = this.mapFragment.getForecastTransport();
            if (fromMap != null && !fromMap.isEmpty()) {
                return fromMap;
            }
        }
        return this.transportForMap == null ? new ArrayList<>() : this.transportForMap;
    }

    @Override
    public String wamGetStopName() {
        return this.stop == null ? "" : this.stop.getName();
    }

    @Override
    public void wamOpenVehicle(Transport transport) {
        if (transport == null || transport.route == null) {
            return;
        }
        markerClicked(null, transport, transport.route);
    }

    public void markerClicked(TransportMarkerInfo transportMarkerInfo, Transport transport, NewRoute newRoute) {
        this.rName.setText(Storage.getRouteLongName(this, newRoute));
        if (transport.stop != null) {
            this.rStop.setText(transport.stop);
            TextView textView = this.rTime;
            textView.setText(transport.getTime() + " мин.");
        } else {
            this.rStop.setText("Время прибытия неизвестно");
            this.rTime.setText("");
        }
        this.rGos.setText(transport.gosNum);
        this.selectedMapTrip = transport;
        if (this.routeStopsButton != null) {
            String id = transport.vehicleId == null ? "" : transport.vehicleId.trim();
            this.routeStopsButton.setVisibility(id.length() > 0 ? View.VISIBLE : View.GONE);
            if (id.length() > 0) {
                this.routeStopsButton.setContentDescription(
                        "Следующие остановки этого рейса: " + WamTripDetails.tripTitle(transport));
            }
        }
        this.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_COLLAPSED);
        this.mapFragment.drawRoutesCoordinates(newRoute);
        WamVehicleCardA11y.update(this);
    }

    public static void startActivity(Context context, StopId stopId) {
        Intent intent = new Intent(context, ForecastActivity.class);
        intent.putExtra(" stId", stopId.getId());
        intent.putExtra("stType", stopId.getType());
        context.startActivity(intent);
    }

    public static void startActivityForResult(Activity activity, StopId stopId, int i) {
        startActivityForResult(activity, stopId, i, null);
    }

    public static void startActivityForResult(Activity activity, StopId stopId, int i, String cityId) {
        Intent intent = new Intent(activity, ForecastActivity.class);
        intent.putExtra(" stId", stopId.getId());
        intent.putExtra("stType", stopId.getType());
        if (cityId != null && cityId.length() > 0) {
            intent.putExtra("cityId", cityId);
        }
        activity.startActivityForResult(intent, i);
    }

    public static void startFavoriteStop(Context context, StopId stopId, boolean z) {
        Intent intent = new Intent(context, ForecastActivity.class);
        intent.putExtra("isFav", z);
        intent.putExtra(" stId", stopId.getId());
        intent.putExtra("stType", stopId.getType());
        context.startActivity(intent);
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* loaded from: classes.dex */
    private void showReminderDialog(final NewRoute route) {
        if (route == null || this.stop == null || this.cityConfig == null) {
            return;
        }
        final String routeLabel = WamForecastA11y.routeOf(route.getType() + "-" + route.getNum());
        final String label = routeLabel == null ? route.getType() + "-" + route.getNum() : routeLabel;
        final String key = this.cityConfig.getId() + ":" + this.stop.getStopId().getType()
                + ":" + this.stop.getStopId().getId() + ":" + route.getType() + ":" + route.getId();
        final boolean active = WamReminderStore.has(this, key, System.currentTimeMillis());

        float density = getResources().getDisplayMetrics().density;
        int padding = (int) (20.0f * density + 0.5f);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(padding, padding, padding, padding);

        final TextView explanation = new TextView(this);
        explanation.setText("Выберите время, в течение которого приложение будет в фоне сообщать о движении ближайшей машины выбранного маршрута. Или попросите один раз сообщить, когда по прогнозу сервера до прибытия останется выбранное число минут. Напоминание работает по данным сервера.");
        explanation.setTextSize(16.0f);
        explanation.setFocusable(true);
        explanation.setFocusableInTouchMode(true);
        content.addView(explanation, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Напоминание о маршруте " + label)
                .setView(content)
                .create();

        addReminderHeading(content, density, "Напоминать в течение:");
        final String[] durationLabels = new String[]{"15 минут", "30 минут", "1 час"};
        for (int i = 0; i < durationLabels.length; i++) {
            final int which = i;
            Button choice = addReminderButton(content, density, durationLabels[i]);
            choice.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    dialog.dismiss();
                    applyReminderChoice(route, label, which);
                }
            });
        }

        addReminderHeading(content, density, "Сообщить один раз, когда до прибытия останется:");
        final String[] thresholdLabels = new String[]{"За 10 минут", "За 5 минут", "За 3 минуты"};
        final int[] thresholds = new int[]{10, 5, 3};
        for (int i = 0; i < thresholdLabels.length; i++) {
            final int threshold = thresholds[i];
            Button choice = addReminderButton(content, density, thresholdLabels[i]);
            choice.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    dialog.dismiss();
                    applyArrivalReminderChoice(route, label, threshold);
                }
            });
        }

        if (active) {
            Button stop = addReminderButton(content, density, "Остановить напоминание");
            stop.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    dialog.dismiss();
                    stopReminder(key);
                }
            });
        }

        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override
            public void onShow(DialogInterface dialogInterface) {
                explanation.post(new Runnable() {
                    @Override
                    public void run() {
                        explanation.requestFocus();
                        explanation.performAccessibilityAction(
                                AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                    }
                });
            }
        });
        dialog.show();
    }

    private void addReminderHeading(LinearLayout content, float density, String text) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTextSize(16.0f);
        heading.setPadding(0, (int) (12.0f * density + 0.5f), 0, 0);
        content.addView(heading, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private Button addReminderButton(LinearLayout content, float density, String text) {
        Button choice = new Button(this);
        choice.setText(text);
        choice.setAllCaps(false);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = (int) (4.0f * density + 0.5f);
        choice.setLayoutParams(params);
        content.addView(choice);
        return choice;
    }

    private WamReminder createReminder(NewRoute route, String label) {
        WamReminder reminder = new WamReminder();
        reminder.cityId = this.cityConfig.getId();
        reminder.stopType = this.stop.getStopId().getType();
        reminder.stopId = this.stop.getStopId().getId();
        reminder.stopName = this.stop.getName();
        reminder.routeType = route.getType();
        reminder.routeId = route.getId();
        reminder.routeLabel = label;
        reminder.forecastUrl = this.cityConfig.getStationForecastUrl(this.stop.getStopId());
        return reminder;
    }

    private void applyReminderChoice(NewRoute route, String label, int which) {
        int[] durations = {15, 30, 60};
        int duration = durations[which];
        WamReminder reminder = createReminder(route, label);
        reminder.mode = WamReminder.MODE_DURATION;
        reminder.durationMinutes = duration;
        reminder.expiresAt = System.currentTimeMillis() + duration * 60000L;
        requestOrEnableReminder(reminder);
    }

    private void applyArrivalReminderChoice(NewRoute route, String label, int thresholdMinutes) {
        WamReminder reminder = createReminder(route, label);
        reminder.mode = WamReminder.MODE_ARRIVAL;
        reminder.thresholdMinutes = thresholdMinutes;
        reminder.durationMinutes = 60;
        reminder.expiresAt = System.currentTimeMillis() + 60 * 60000L;
        requestOrEnableReminder(reminder);
    }

    private void requestOrEnableReminder(WamReminder reminder) {
        if (!WamPermissions.hasNotifications(this)) {
            pendingReminder = reminder;
            WamPermissions.requestNotifications(this, REQUEST_REMINDER_NOTIFICATIONS);
            return;
        }
        enableReminder(reminder);
    }

    private void stopReminder(String key) {
        WamReminderStore.remove(this, key);
        WamReminderService.refresh(this);
        String message = "Напоминание остановлено";
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        if (this.mSwipeLayout != null) {
            this.mSwipeLayout.announceForAccessibility(message);
        }
    }

    private void enableReminder(WamReminder reminder) {
        WamReminderStore.put(this, reminder);
        WamReminderService.start(this);
        String message;
        if (reminder.mode == WamReminder.MODE_ARRIVAL) {
            message = "Напоминание о маршруте " + reminder.routeLabel
                    + " включено. Сообщу, когда по прогнозу до прибытия останется не больше "
                    + reminder.thresholdMinutes + " минут";
        } else {
            message = "Напоминание о маршруте " + reminder.routeLabel + " включено на "
                    + reminder.durationMinutes + " минут";
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        if (this.mSwipeLayout != null) {
            this.mSwipeLayout.announceForAccessibility(message);
        }
    }
    /** Публикует результат фоновой загрузки в главном потоке. */
    private void applyForecastResult(ForecastLoader.Result result) {
        if (result.replaceTransportForMap) {
            this.transportForMap = result.transportForMap;
        }
        this.mCalendar = GregorianCalendar.getInstance();
        this.mCalendar.setTimeInMillis(result.calendarTime);
        ArrayList<ArrayList<Transport>> allData = result.allForecast;
        this.allForecast = allData;
        ArrayList<ArrayList<Transport>> filtered = filterForecastByDirection(allData);
        updateDirectionFilterUi(allData);
        ArrayList<ArrayList<Transport>> arrayList = filtered;
        int count = filtered.size();
        ArrayList arrayList2 = null;
        if (progressIsShow) {
            progressIsShow = false;
        }
        if (mSwipeLayout.isRefreshing()) {
            mSwipeLayout.setRefreshing(false);
        }
        String time = new SimpleDateFormat("HH:mm:ss", Locale.US)
                .format(mCalendar.getTime());
        String cachedTime = new SimpleDateFormat("dd.MM HH:mm", Locale.US)
                .format(mCalendar.getTime());
        String staleMessage = "Нет сети. Показан сохранённый прогноз на " + cachedTime;
        String expiredMessage = "Данные устарели. Нужен интернет для свежего прогноза.";
        if (result.staleExpired) {
            // Устаревшие минуты не показываем; статус виден в баннере.
            mNoTransport.setVisibility(android.view.View.GONE);
        } else if (result.noInternet && !result.fromCache) {
            Toast.makeText(ForecastActivity.this, "Отсутствует подключение к интернету", android.widget.Toast.LENGTH_LONG).show();
            mNoTransport.setVisibility(android.view.View.VISIBLE);
            mNoTransport.setText("Нет сети. Сохранённого прогноза нет. Подключитесь к интернету и обновите.");
        } else if (result.loadFailed) {
            mNoTransport.setVisibility(android.view.View.VISIBLE);
            mNoTransport.setText("Не удалось загрузить прогноз. Потяните список вниз, чтобы повторить.");
        } else if (arrayList.isEmpty() && !allData.isEmpty()
                && directionFilter != null) {
            mNoTransport.setVisibility(android.view.View.VISIBLE);
            mNoTransport.setText("В выбранном направлении транспорта сейчас нет. "
                    + "Нажмите «Направление», чтобы показать все.");
        } else if (arrayList.size() == 0) {
            mNoTransport.setVisibility(android.view.View.VISIBLE);
            mNoTransport.setText(result.fromCache
                    ? "Нет сети. В сохранённом прогнозе транспорта нет."
                    : getString(R.string.no_transport_message, new Object[]{cityConfig.getUrl()}));
        } else if (result.fromCache) {
            // Статус выводится отдельной строкой над списком, чтобы его
            // было легко найти и чтобы он не перекрывал элементы прогноза.
            mNoTransport.setVisibility(android.view.View.GONE);
        } else {
            mNoTransport.setVisibility(android.view.View.GONE);
        }
        if (result.staleExpired) {
            mOfflineBanner.setText(expiredMessage);
            mOfflineBanner.setVisibility(android.view.View.VISIBLE);
        } else if (result.fromCache) {
            mOfflineBanner.setText(staleMessage);
            mOfflineBanner.setVisibility(android.view.View.VISIBLE);
        } else if (result.noInternet) {
            mOfflineBanner.setText("Нет сети. Сохранённого прогноза нет");
            mOfflineBanner.setVisibility(android.view.View.VISIBLE);
        } else {
            mOfflineBanner.setVisibility(android.view.View.GONE);
        }
        if (mAdapter == null) {
            mAdapter = new ForecastListAdapter(arrayList, new ForecastListAdapter.ViewHolder.RecyclerItemClicks() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$ForecastActivity$GetVehicles$_3Tj7JvDzdTGu1PlobLfNi5m1QY
                @Override // com.noillicedert.bus_unofficial_client.recycler.ForecastListAdapter.ViewHolder.RecyclerItemClicks
                public final void onItemClick(NewRoute newRoute) {
                    openForecastRoute(newRoute);
                }

                @Override
                public void onReminderClick(NewRoute newRoute) {
                    showReminderDialog(newRoute);
                }
            }, ForecastActivity.this, WamSettings.isNightNow(ForecastActivity.this),
                    cityConfig.getId());
            mRecyclerView.setAdapter(mAdapter);
        } else {
            Parcelable onSaveInstanceState = mRecyclerView.getLayoutManager().onSaveInstanceState();
            ForecastListAdapter forecastListAdapter = mAdapter;
            arrayList2 = forecastListAdapter.getDataset();
            WamA11yFocus.Focus focused = WamA11yFocus.capture(mRecyclerView);
            forecastListAdapter.updateData(arrayList);
            mRecyclerView.getLayoutManager().onRestoreInstanceState(onSaveInstanceState);
            WamA11yFocus.restore(mRecyclerView, focused);
        }
        if (!result.fromCache && !result.staleExpired && !result.noInternet && !result.loadFailed) {
            String etaMessage = WamEta.announceChanges(mSwipeLayout,
                    announcementSpeech(), arrayList2, arrayList);
            if (etaMessage != null) {
                StopWatchService.updateAnnouncement(etaMessage);
            }
        }
        if (result.staleExpired) {
            mLastUpdate.setText("Сохранённый прогноз устарел (на " + cachedTime + ")");
        } else if (result.fromCache) {
            mLastUpdate.setText("Сохранённый прогноз на " + cachedTime + " (нет сети)");
        } else {
            lastCacheAnnouncedAt = -1L;
            mLastUpdate.setText(
                    getString(R.string.last_update, new Object[]{time}));
        }
        ForecastActivity forecastActivity = ForecastActivity.this;
        boolean manualAnnounce = forecastActivity.wamAnnounceResult;
        if (manualAnnounce) {
            forecastActivity.wamAnnounceResult = false;
        }
        if (result.staleExpired) {
            if (manualAnnounce || result.cacheTime != lastCacheAnnouncedAt) {
                lastCacheAnnouncedAt = result.cacheTime;
                mSwipeLayout.announceForAccessibility(expiredMessage);
            }
        } else if (result.fromCache) {
            if (manualAnnounce || result.cacheTime != lastCacheAnnouncedAt) {
                lastCacheAnnouncedAt = result.cacheTime;
                mSwipeLayout.announceForAccessibility(staleMessage);
            }
        } else if (manualAnnounce) {
            StringBuilder sb = new StringBuilder();
            if (result.noInternet) {
                sb.append("Нет сети. Сохранённого прогноза нет");
            } else if (result.loadFailed) {
                sb.append("Не удалось загрузить прогноз");
            } else if (count == 0) {
                if (!allData.isEmpty() && directionFilter != null) {
                    sb.append("В выбранном направлении транспорта нет");
                } else {
                    sb.append("Транспорта нет");
                }
            } else {
                sb.append("Обновлено, маршрутов: ");
                sb.append(count);
            }
            mSwipeLayout.announceForAccessibility(sb.toString());
        }
        if (mapFragment != null) {
            mapFragment.clearRoutesCoordinates();
            mapFragment.clearVehicles();
            mapFragment.setVehicles(transportForMap);
            mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
            mapFragment.setStopPosition(stop.getCoord());
        }
    }

    private void openForecastRoute(NewRoute newRoute) {
        if (newRoute.getNum().equals("Неизвестный")) {
            Intent intent = new Intent(this, UnknownRouteActivity.class);
            intent.putExtra("routeId", newRoute.getId());
            intent.putExtra("routeType", newRoute.getIntType());
            startActivity(intent);
            return;
        }
        TransportLocationActivity.start(this, newRoute.getRouteId(), true);
    }
}
