package com.noillicedert.bus_unofficial_client.activities;

import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.location.Location;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.FragmentTransaction;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.api.GoogleApiClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.noillicedert.bus_unofficial_client.R;
import com.noillicedert.bus_unofficial_client.WamPermissions;
import com.noillicedert.bus_unofficial_client.WamSettings;
import com.noillicedert.bus_unofficial_client.WamMapA11y;
import com.noillicedert.bus_unofficial_client.WamTripStops;
import com.noillicedert.bus_unofficial_client.WamVehicleCardA11y;
import com.noillicedert.bus_unofficial_client.activities.TransportMapLocationActivity;
import com.noillicedert.bus_unofficial_client.entities.NewCity;
import com.noillicedert.bus_unofficial_client.entities.NewRoute;
import com.noillicedert.bus_unofficial_client.entities.NewStop;
import com.noillicedert.bus_unofficial_client.entities.RouteId;
import com.noillicedert.bus_unofficial_client.entities.RoutesList;
import com.noillicedert.bus_unofficial_client.entities.Transport;
import com.noillicedert.bus_unofficial_client.entities.TransportMarkerInfo;
import com.noillicedert.bus_unofficial_client.fragments.TransportMapFragment;
import com.noillicedert.bus_unofficial_client.recycler.WamForecastA11y;
import com.noillicedert.bus_unofficial_client.utils.HtmlHelper;
import com.noillicedert.bus_unofficial_client.utils.MenuTintUtils;
import com.noillicedert.bus_unofficial_client.utils.PreferenceStorage;
import com.noillicedert.bus_unofficial_client.utils.Storage;
import com.noillicedert.bus_unofficial_client.utils.db.CityDatabaseHelper;
import com.noillicedert.bus_unofficial_client.utils.db.GlobalDatabaseHelper;
import java.net.URL;
import java.net.UnknownHostException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Timer;
import java.util.TimerTask;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.util.GeoPoint;
/* loaded from: classes.dex */
public class TransportMapLocationActivity extends WamLowVisionActivity implements GoogleApiClient.ConnectionCallbacks, TransportMapFragment.OnFragmentInteractionListener {
    private static final String TAG = "TransportMapLocation";
    private static final ExecutorService MARKERS_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "wam-map-markers");
        thread.setDaemon(true);
        return thread;
    });
    private Timer autoUpdateTimer;
    private LinearLayout bottomView;
    private NewCity cityConfig;
    private CityDatabaseHelper cityDB;
    private TransportMapFragment current;
    private FloatingActionButton fabLocation;
    private Calendar lastUpdateTime;
    private final Handler markersHandler = new Handler(Looper.getMainLooper());
    private Future<?> markersFuture;
    private long markersGeneration;
    private View.OnClickListener locationButtonListener;
    private BottomSheetBehavior mBottomSheetBehavior;
    private GoogleApiClient mGoogleApiClient;
    private VehicleForecast mVehForecastTask;
    private boolean noRoutes;
    private int navBottomInset;
    private TextView noRoutesTV;
    private int previousCurk;
    private TextView rFrom;
    private TextView rGos;
    private TextView rLast;
    private TextView rName;
    private TextView rTo;
    private Button routeStopsButton;
    private TransportMarkerInfo selectedVehicle;
    private NewRoute selectedVehicleRoute;
    private ArrayList<NewRoute> routes;
    private int updateIntervalSec;
    private FloatingActionButton zoomIn;
    private FloatingActionButton zoomOut;
    private final int REQUEST_CODE_STORAGE_PERMISSION = 123;
    private final int REQUEST_CODE_LOCATION_PERMISSION = 124;

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$null$3(ConnectionResult connectionResult) {
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    public static /* synthetic */ void lambda$null$6(DialogInterface dialogInterface, int i) {
    }

    @Override // com.noillicedert.bus_unofficial_client.fragments.TransportMapFragment.OnFragmentInteractionListener
    public void markerClicked(NewStop newStop) {
    }

    @Override // com.google.android.gms.common.api.GoogleApiClient.ConnectionCallbacks
    public void onConnectionSuspended(int i) {
    }

    @Override // androidx.appcompat.app.AppCompatActivity, androidx.fragment.app.FragmentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        if (WamSettings.isNightNow(this)) {
            setTheme(R.style.DarkAppTheme);
        }
        super.onCreate(bundle);
        setContentView(R.layout.activity_transport_map_location);
        WamMapA11y.installVehicleMap(this);
        this.rName = (TextView) findViewById(R.id.route_name);
        this.rFrom = (TextView) findViewById(R.id.route_from);
        this.rTo = (TextView) findViewById(R.id.route_to);
        this.rGos = (TextView) findViewById(R.id.route_gos);
        this.rLast = (TextView) findViewById(R.id.route_last);
        this.noRoutesTV = (TextView) findViewById(R.id.no_routes);
        this.routeStopsButton = (Button) findViewById(R.id.route_stops_button);
        if (this.routeStopsButton != null) {
            this.routeStopsButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    if (TransportMapLocationActivity.this.selectedVehicle != null
                            && TransportMapLocationActivity.this.selectedVehicleRoute != null) {
                        TransportMarkerInfo vehicle = TransportMapLocationActivity.this.selectedVehicle;
                        TripStopsActivity.start(TransportMapLocationActivity.this,
                                TransportMapLocationActivity.this.selectedVehicleRoute,
                                vehicle.getVehId(), vehicle.getGosNum(), "",
                                TransportMapLocationActivity.this.cityConfig.getId());
                    }
                }
            });
        }
        this.bottomView = (LinearLayout) findViewById(R.id.bottom_sheet);
        Toolbar toolbar = (Toolbar) findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        this.mBottomSheetBehavior = BottomSheetBehavior.from(this.bottomView);
        this.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
        this.mBottomSheetBehavior.setBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback() { // from class: com.noillicedert.bus_unofficial_client.activities.TransportMapLocationActivity.1
            @Override // com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
            public void onSlide(View view, float f) {
            }

            @Override // com.google.android.material.bottomsheet.BottomSheetBehavior.BottomSheetCallback
            public void onStateChanged(View view, int i) {
                if (i == 5) {
                    if (TransportMapLocationActivity.this.current != null) {
                        TransportMapLocationActivity.this.current.clearRoutesCoordinates();
                        TransportMapLocationActivity.this.current.clearStops();
                    }
                    TransportMapLocationActivity.this.getSupportActionBar().setHomeAsUpIndicator(0);
                }
                if (i == 3 || i == 4) {
                    TransportMapLocationActivity.this.getSupportActionBar().setHomeAsUpIndicator(Storage.getColoredDrawable(TransportMapLocationActivity.this, R.drawable.all_close_24dp, R.color.icons));
                }
                TransportMapLocationActivity.this.updateFabInNavigationBarSpace();
            }
        });
        this.zoomIn = (FloatingActionButton) findViewById(R.id.fh_fab_zoom_in);
        this.zoomIn.setOnClickListener(new View.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$4INw6UumrV8c1UKzlDkAh8KxrGE
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                TransportMapLocationActivity.lambda$onCreate$1(TransportMapLocationActivity.this, view);
            }
        });
        this.zoomOut = (FloatingActionButton) findViewById(R.id.fh_fab_zoom_out);
        this.zoomOut.setOnClickListener(new View.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$5AJZTnyD7Qy13h-CEIj2xlWgG80
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                TransportMapLocationActivity.lambda$onCreate$2(TransportMapLocationActivity.this, view);
            }
        });
        this.fabLocation = (FloatingActionButton) findViewById(R.id.fab_location);
        this.locationButtonListener = new View.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$PzcYB6wvdk57ZSNpe2rESFRWi-M
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                TransportMapLocationActivity.lambda$onCreate$4(TransportMapLocationActivity.this, view);
            }
        };
        this.fabLocation.setOnClickListener(this.locationButtonListener);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.coordination),
                new androidx.core.view.OnApplyWindowInsetsListener() {
                    @Override
                    public WindowInsetsCompat onApplyWindowInsets(View view, WindowInsetsCompat insets) {
                        int bottom = 0;
                        if (Build.VERSION.SDK_INT >= 35) {
                            bottom = insets.getInsets(
                                    WindowInsetsCompat.Type.navigationBars()
                                            | WindowInsetsCompat.Type.displayCutout()).bottom;
                        }
                        TransportMapLocationActivity.this.navBottomInset = bottom;
                        TransportMapLocationActivity.this.updateFabInNavigationBarSpace();
                        return insets;
                    }
                });
        ViewCompat.requestApplyInsets(findViewById(R.id.coordination));
        this.cityDB = CityDatabaseHelper.getInstance(this, GlobalDatabaseHelper.getCurrentCityId(this));
        this.cityConfig = new GlobalDatabaseHelper(this).getCityInfo(GlobalDatabaseHelper.getCurrentCityId(this));
        this.updateIntervalSec = PreferenceStorage.getAutoUpdateInterval(this);
        Intent intent = getIntent();
        if (intent.getIntExtra("type", 1) == 0) {
            NewRoute route = this.cityDB.getRoute(new RouteId(intent.getIntExtra("routeId", 1), intent.getIntExtra("routeType", 1)));
            this.routes = this.cityDB.getAllRoutesWithNum(route);
            getSupportActionBar().setTitle(Storage.getRouteLongName(this, route));
        } else {
            RoutesList fullRoutesList = this.cityDB.getFullRoutesList(intent.getLongExtra("rlId", 1L));
            this.routes = fullRoutesList;
            getSupportActionBar().setTitle(fullRoutesList.getName());
        }
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        toolbar.setOnMenuItemClickListener(getMenuItemListener());
        this.previousCurk = 0;
    }

    public static /* synthetic */ void lambda$onCreate$1(TransportMapLocationActivity transportMapLocationActivity, View view) {
        if (transportMapLocationActivity.current != null) {
            transportMapLocationActivity.current.zoomIn();
        }
    }

    public static /* synthetic */ void lambda$onCreate$2(TransportMapLocationActivity transportMapLocationActivity, View view) {
        if (transportMapLocationActivity.current != null) {
            transportMapLocationActivity.current.zoomOut();
        }
    }

    public static /* synthetic */ void lambda$onCreate$4(TransportMapLocationActivity transportMapLocationActivity, View view) {
        if (!WamPermissions.hasLocation(transportMapLocationActivity)) {
            WamPermissions.requestLocation(transportMapLocationActivity, 124);
            return;
        }
        transportMapLocationActivity.mGoogleApiClient = new GoogleApiClient.Builder(transportMapLocationActivity).addConnectionCallbacks(transportMapLocationActivity).addOnConnectionFailedListener(new GoogleApiClient.OnConnectionFailedListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$g-KMfD3ThiHoOHMbMOIdU1WrJKs
            @Override // com.google.android.gms.common.api.GoogleApiClient.OnConnectionFailedListener
            public final void onConnectionFailed(ConnectionResult connectionResult) {
                TransportMapLocationActivity.lambda$null$3(connectionResult);
            }
        }).addApi(LocationServices.API).build();
        transportMapLocationActivity.mGoogleApiClient.connect();
    }

    public static void start(Context context, RouteId routeId) {
        Intent intent = new Intent(context, TransportMapLocationActivity.class);
        intent.putExtra("type", 0);
        intent.putExtra("routeId", routeId.getId());
        intent.putExtra("routeType", routeId.getIntType());
        context.startActivity(intent);
    }

    public static void start(Context context, long j) {
        Intent intent = new Intent(context, TransportMapLocationActivity.class);
        intent.putExtra("type", 1);
        intent.putExtra("rlId", j);
        context.startActivity(intent);
    }

    private void refreshMarkers(ArrayList<NewRoute> arrayList) {
        if (!arrayList.isEmpty()) {
            if (PreferenceStorage.isMapAutoUpdateEnabled(this)) {
                createRepeatingAsyncTask(arrayList);
                return;
            }
            startMarkersLoad(arrayList);
            this.lastUpdateTime = Calendar.getInstance();
            return;
        }
        this.noRoutes = true;
        this.zoomIn.hide();
        this.zoomOut.hide();
        this.fabLocation.hide();
        this.noRoutesTV.setVisibility(android.view.View.VISIBLE);
    }

    /** Р—Р°РіСЂСѓР¶Р°РµС‚ РјР°С€РёРЅС‹ Р±РµР· СЃСЃС‹Р»РєРё РЅР° Activity РІ С„РѕРЅРѕРІРѕР№ Р·Р°РґР°С‡Рµ. */
    private void startMarkersLoad(ArrayList<NewRoute> routesToLoad) {
        cancelMarkersLoad();
        final long generation = markersGeneration;
        final long lastUpdateMs = lastUpdateTime == null ? 0L : lastUpdateTime.getTimeInMillis();
        final VehicleMarkersLoader.Request request = new VehicleMarkersLoader.Request(
                getApplicationContext(), cityConfig, routesToLoad, previousCurk, lastUpdateMs);
        try {
            markersFuture = MARKERS_EXECUTOR.submit(new Runnable() {
                @Override
                public void run() {
                    final VehicleMarkersLoader.Result result = VehicleMarkersLoader.load(request);
                    if (Thread.currentThread().isInterrupted()) {
                        return;
                    }
                    markersHandler.post(new Runnable() {
                        @Override
                        public void run() {
                            if (generation != markersGeneration
                                    || isFinishing() || isDestroyed()) {
                                return;
                            }
                            markersFuture = null;
                            applyMarkersResult(result);
                        }
                    });
                }
            });
        } catch (RejectedExecutionException error) {
            markersFuture = null;
            Log.e(TAG, "markers executor rejected task", error);
        }
    }

    private void cancelMarkersLoad() {
        markersGeneration++;
        markersHandler.removeCallbacksAndMessages(null);
        Future<?> running = markersFuture;
        markersFuture = null;
        if (running != null) {
            running.cancel(true);
        }
    }

    private void applyMarkersResult(VehicleMarkersLoader.Result result) {
        previousCurk = result.nextCurk;
        if (result.staleReset) {
            lastUpdateTime = null;
        }
        if (result.noInternet) {
            Toast.makeText(this, "РћС‚СЃСѓС‚СЃС‚РІСѓРµС‚ РїРѕРґРєР»СЋС‡РµРЅРёРµ Рє РёРЅС‚РµСЂРЅРµС‚Сѓ", Toast.LENGTH_LONG).show();
            return;
        }
        ArrayList<TransportMarkerInfo> markers = result.markers;
        if (current == null || result.recreateView) {
            GeoPoint center;
            double zoom;
            if (current != null) {
                center = current.getCenterPoint();
                zoom = current.getZoom();
            } else {
                center = new GeoPoint(cityConfig.getLat(), cityConfig.getLng());
                zoom = 0.0d;
            }
            if (!getSupportFragmentManager().isStateSaved()) {
                current = new TransportMapFragment();
                FragmentTransaction transaction = getSupportFragmentManager().beginTransaction();
                transaction.replace(R.id.map_holder, current);
                transaction.setTransition(FragmentTransaction.TRANSIT_FRAGMENT_OPEN);
                transaction.commit();
                current.setCenter(center);
                if (zoom != 0.0d) {
                    current.setZoom(zoom);
                }
                current.setMarkerTransport(markers);
            }
        } else {
            current.updateMarkerLocationWithAnimation(markers);
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity, androidx.core.app.ActivityCompat.OnRequestPermissionsResultCallback
    public void onRequestPermissionsResult(int i, String[] strArr, int[] iArr) {
        if (i == 123) {
            if (iArr[0] != 0) {
                Toast.makeText(this, "РќРµС‚ РґРѕСЃС‚СѓРїР° Рє РЅР°РєРѕРїРёС‚РµР»СЋ", android.widget.Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = getIntent();
            finish();
            startActivity(intent);
            return;
        }
        super.onRequestPermissionsResult(i, strArr, iArr);
    }

    private Toolbar.OnMenuItemClickListener getMenuItemListener() {
        return new Toolbar.OnMenuItemClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$KaWG_MOAKmDtLeGMZC3JeX_ZOJM
            @Override // androidx.appcompat.widget.Toolbar.OnMenuItemClickListener
            public final boolean onMenuItemClick(MenuItem menuItem) {
                return TransportMapLocationActivity.lambda$getMenuItemListener$7(TransportMapLocationActivity.this, menuItem);
            }
        };
    }

    public static /* synthetic */ boolean lambda$getMenuItemListener$7(final TransportMapLocationActivity transportMapLocationActivity, MenuItem menuItem) {
        switch (menuItem.getItemId()) {
            case R.id.action_autorefresh /* 2131361807 */:
                boolean z = !menuItem.isChecked();
                PreferenceStorage.setMapAutoUpdateEnabled(transportMapLocationActivity, z);
                menuItem.setChecked(z);
                if (menuItem.isChecked()) {
                    transportMapLocationActivity.refreshMarkers(transportMapLocationActivity.routes);
                    break;
                } else {
                    transportMapLocationActivity.autoUpdateTimer.cancel();
                    break;
                }
            case R.id.action_delete /* 2131361817 */:
                if (transportMapLocationActivity.routes instanceof RoutesList) {
                    final RoutesList routesList = (RoutesList) transportMapLocationActivity.routes;
                    AlertDialog.Builder builder = new AlertDialog.Builder(transportMapLocationActivity);
                    builder.setTitle("РЈРґР°Р»РµРЅРёРµ СЃРїРёСЃРєР° РјР°СЂС€СЂСѓС‚РѕРІ");
                    builder.setMessage("РЎРїРёСЃРѕРє РјР°СЂС€СЂСѓС‚РѕРІ " + routesList.getName() + " Р±СѓРґРµС‚ СѓРґР°Р»С‘РЅ");
                    builder.setPositiveButton("РЈРґР°Р»РёС‚СЊ", new DialogInterface.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$u7bVq0RFz_YHqCtHrII-aGeHx6M
                        @Override // android.content.DialogInterface.OnClickListener
                        public final void onClick(DialogInterface dialogInterface, int i) {
                            TransportMapLocationActivity.lambda$null$5(transportMapLocationActivity, routesList, dialogInterface, i);
                        }
                    });
                    builder.setNegativeButton("РћС‚РјРµРЅР°", new DialogInterface.OnClickListener() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$6ReGJCtbu4OZgPZ23PNteuwZ460
                        @Override // android.content.DialogInterface.OnClickListener
                        public final void onClick(DialogInterface dialogInterface, int i) {
                            TransportMapLocationActivity.lambda$null$6(dialogInterface, i);
                        }
                    });
                    builder.create().show();
                    break;
                }
                break;
            case R.id.action_edit /* 2131361820 */:
                if (transportMapLocationActivity.routes instanceof RoutesList) {
                    EditRoutesListActivity.Companion.showActivity(transportMapLocationActivity, ((RoutesList) transportMapLocationActivity.routes).getId(), false);
                    break;
                }
                break;
            case R.id.action_refresh /* 2131361830 */:
                transportMapLocationActivity.previousCurk = 0;
                transportMapLocationActivity.refreshMarkers(transportMapLocationActivity.routes);
                break;
            case R.id.action_routes /* 2131361831 */:
                if (!transportMapLocationActivity.noRoutes) {
                    TransportRoutesActivity.startRoutesList(transportMapLocationActivity, transportMapLocationActivity.getIntent().getLongExtra("rlId", 0L));
                    break;
                }
                break;
        }
        return false;
    }

    public static /* synthetic */ void lambda$null$5(TransportMapLocationActivity transportMapLocationActivity, RoutesList routesList, DialogInterface dialogInterface, int i) {
        transportMapLocationActivity.cityDB.deleteRoutesList(routesList.getId());
        transportMapLocationActivity.finish();
    }

    @Override // android.app.Activity
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.transport_map_location, menu);
        if (getIntent().getIntExtra("type", -1) == 1) {
            getMenuInflater().inflate(R.menu.transport_map_location_routes_list, menu);
        }
        getMenuInflater().inflate(R.menu.auto_refresh_item, menu);
        menu.findItem(R.id.action_autorefresh).setChecked(PreferenceStorage.isMapAutoUpdateEnabled(this));
        MenuTintUtils.tintAllIcons(menu);
        return super.onCreateOptionsMenu(menu);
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

    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    public void onBackPressed() {
        if (this.mBottomSheetBehavior.getState() != com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN) {
            this.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN);
        } else {
            super.onBackPressed();
        }
    }

    @Override // com.noillicedert.bus_unofficial_client.fragments.TransportMapFragment.OnFragmentInteractionListener
    public void markerClicked(TransportMarkerInfo transportMarkerInfo, Transport transport, NewRoute newRoute) {
        if (transportMarkerInfo == null || newRoute == null) {
            return;
        }
        this.rName.setText(Storage.getRouteLongName(this, newRoute));
        this.rFrom.setText(this.cityDB.getStation(newRoute.getFromStId(), newRoute.getRouteId().getSimpleType()).getName());
        this.rTo.setText(this.cityDB.getStation(newRoute.getToStId(), newRoute.getRouteId().getSimpleType()).getName());
        this.rGos.setText(transportMarkerInfo.getGosNum());
        TextView textView = this.rLast;
        textView.setText(transportMarkerInfo.minutesLast() + " РјРёРЅ. РЅР°Р·Р°Рґ");
        this.mBottomSheetBehavior.setPeekHeight((int) getCardHeight());
        this.mBottomSheetBehavior.setState(com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_COLLAPSED);
        this.selectedVehicle = transportMarkerInfo;
        this.selectedVehicleRoute = newRoute;
        if (this.routeStopsButton != null) {
            String id = transportMarkerInfo.getVehId();
            boolean canShow = id != null && id.trim().length() > 0;
            this.routeStopsButton.setVisibility(canShow ? View.VISIBLE : View.GONE);
            if (canShow) {
                String routeName = WamForecastA11y.routeOf(
                        newRoute.getType() + "-" + newRoute.getNum());
                this.routeStopsButton.setContentDescription(WamTripStops.TITLE + ": "
                        + WamTripStops.tripTitle(routeName, transportMarkerInfo.getGosNum()));
            }
        }
        this.current.clearStops();
        this.mVehForecastTask = new VehicleForecast();
        this.mVehForecastTask.execute(transportMarkerInfo.getVehId(), String.valueOf(newRoute.getRouteId().getSimpleType()));
        this.current.drawRoutesCoordinates(newRoute);
        WamVehicleCardA11y.update(this);
    }

    private void createRepeatingAsyncTask(ArrayList<NewRoute> arrayList) {
        if (this.autoUpdateTimer != null) {
            this.autoUpdateTimer.cancel();
        }
        this.autoUpdateTimer = new Timer();
        this.autoUpdateTimer.schedule(createAutoUpdatingTask(arrayList), 0L, this.updateIntervalSec * 1000);
    }

    /* JADX INFO: Access modifiers changed from: package-private */
    /* renamed from: com.noillicedert.bus_unofficial_client.activities.TransportMapLocationActivity$2  reason: invalid class name */
    /* loaded from: classes.dex */
    public class AnonymousClass2 extends TimerTask {
        final /* synthetic */ Handler val$handler;
        final /* synthetic */ ArrayList val$routes;

        AnonymousClass2(Handler handler, ArrayList arrayList) {
            this.val$handler = handler;
            this.val$routes = arrayList;
        }

        @Override // java.util.TimerTask, java.lang.Runnable
        public void run() {
            Handler handler = this.val$handler;
            final ArrayList arrayList = this.val$routes;
            handler.post(new Runnable() { // from class: com.noillicedert.bus_unofficial_client.activities.-$$Lambda$TransportMapLocationActivity$2$6kOh4P4pbhhu3sjhbdKYajoQQHc
                @Override // java.lang.Runnable
                public final void run() {
                    TransportMapLocationActivity.AnonymousClass2.lambda$run$0(TransportMapLocationActivity.AnonymousClass2.this, TransportMapLocationActivity.this, arrayList);
                }
            });
        }

        public static /* synthetic */ void lambda$run$0(AnonymousClass2 anonymousClass2, TransportMapLocationActivity transportMapLocationActivity, ArrayList arrayList) {
            if (transportMapLocationActivity.markersFuture != null
                    || transportMapLocationActivity.isFinishing()
                    || transportMapLocationActivity.isDestroyed()) {
                return;
            }
            Toast.makeText(transportMapLocationActivity.getApplicationContext(), "Р—Р°РіСЂСѓР·РєР° РґР°РЅРЅС‹С…", android.widget.Toast.LENGTH_SHORT).show();
            transportMapLocationActivity.startMarkersLoad(arrayList);
        }
    }

    private TimerTask createAutoUpdatingTask(ArrayList<NewRoute> arrayList) {
        return new AnonymousClass2(new Handler(), arrayList);
    }

    @Override // androidx.appcompat.app.AppCompatActivity, androidx.fragment.app.FragmentActivity, android.app.Activity
    protected void onStart() {
        super.onStart();
        refreshMarkers(this.routes);
    }

    /* JADX INFO: Access modifiers changed from: protected */
    @Override // androidx.fragment.app.FragmentActivity, android.app.Activity
    public void onPause() {
        super.onPause();
        if (this.autoUpdateTimer != null) {
            this.autoUpdateTimer.cancel();
        }
        cancelMarkersLoad();
        if (this.mVehForecastTask != null) {
            this.mVehForecastTask.cancel(true);
            this.mVehForecastTask = null;
        }
        this.lastUpdateTime = Calendar.getInstance();
    }

    @Override
    protected void onDestroy() {
        if (this.autoUpdateTimer != null) {
            this.autoUpdateTimer.cancel();
            this.autoUpdateTimer = null;
        }
        cancelMarkersLoad();
        if (this.mVehForecastTask != null) {
            this.mVehForecastTask.cancel(true);
            this.mVehForecastTask = null;
        }
        super.onDestroy();
    }

@Override // com.google.android.gms.common.api.GoogleApiClient.ConnectionCallbacks
public void onConnected(Bundle bundle) {
    if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION)
            != android.content.pm.PackageManager.PERMISSION_GRANTED
            && ContextCompat.checkSelfPermission(this,
            android.Manifest.permission.ACCESS_COARSE_LOCATION)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
        GoogleApiClient googleApiClient = this.mGoogleApiClient;
        if (googleApiClient != null) googleApiClient.disconnect();
        return;
    }
Location lastLocation = LocationServices.FusedLocationApi.getLastLocation(this.mGoogleApiClient);
        if (lastLocation != null && this.current != null) {
            this.current.drawUserLocation(lastLocation);
        }
        this.mGoogleApiClient.disconnect();
    }

    /* loaded from: classes.dex */
    private class VehicleForecast extends AsyncTask<String, Void, TreeMap<Integer, NewStop>> {
        private VehicleForecast() {
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // android.os.AsyncTask
        public TreeMap<Integer, NewStop> doInBackground(String... strArr) {
            TreeMap<Integer, NewStop> treeMap = new TreeMap<>();
            try {
                JSONArray jSONArray = new JSONArray(HtmlHelper.getResponse(new URL(TransportMapLocationActivity.this.cityConfig.getVehicleForecastUrl(strArr[0], strArr[1]))));
                for (int i = 0; i < jSONArray.length(); i++) {
                    JSONObject jSONObject = jSONArray.getJSONObject(i);
                    int i2 = jSONObject.getInt("arrt");
                    treeMap.put(Integer.valueOf(i2), new NewStop(42, "Рђ", jSONObject.getString("stname"), jSONObject.getString("stdescr"), Integer.parseInt(jSONObject.getString("lat0")), Integer.parseInt(jSONObject.getString("lng0"))));
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
            return treeMap;
        }

        /* JADX INFO: Access modifiers changed from: protected */
        @Override // android.os.AsyncTask
        public void onPostExecute(TreeMap<Integer, NewStop> treeMap) {
            super.onPostExecute(treeMap);
            for (Map.Entry<Integer, NewStop> entry : treeMap.entrySet()) {
                TransportMapLocationActivity.this.current.drawStop(entry.getValue(), entry.getKey().intValue() / 60);
            }
            ViewGroup.LayoutParams layoutParams = TransportMapLocationActivity.this.bottomView.getLayoutParams();
            layoutParams.height = (int) TransportMapLocationActivity.this.getCardHeight();
            TransportMapLocationActivity.this.bottomView.setLayoutParams(layoutParams);
            TransportMapLocationActivity.this.current.invalidate();
        }
    }

    private float getHeaderHeight() {
        return getPixelsFromDp(78);
    }

    private float getCardHeight() {
        return getHeaderHeight() + getPixelsFromDp(72);
    }

    private void updateFabInNavigationBarSpace() {
        float offset = 0.0f;
        if (this.mBottomSheetBehavior != null
                && this.mBottomSheetBehavior.getState() == com.google.android.material.bottomsheet.BottomSheetBehavior.STATE_HIDDEN) {
            offset = -this.navBottomInset;
        }
        if (this.fabLocation != null) {
            this.fabLocation.setTranslationY(offset);
        }
        if (this.zoomIn != null) {
            this.zoomIn.setTranslationY(offset);
        }
        if (this.zoomOut != null) {
            this.zoomOut.setTranslationY(offset);
        }
    }

    private float getPixelsFromDp(int i) {
        return TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_DIP, i, getResources().getDisplayMetrics());
    }

}
