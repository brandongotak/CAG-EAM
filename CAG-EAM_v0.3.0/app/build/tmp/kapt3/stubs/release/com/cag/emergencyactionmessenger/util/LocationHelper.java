package com.cag.emergencyactionmessenger.util;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u00004\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u000e\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0006\n\u0000\n\u0002\u0010\u000b\n\u0000\b\u00c6\u0002\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J\u0016\u0010\u0003\u001a\u00020\u00042\u0006\u0010\u0005\u001a\u00020\u00062\u0006\u0010\u0007\u001a\u00020\u0004J\u0016\u0010\b\u001a\b\u0012\u0004\u0012\u00020\u00060\t2\u0006\u0010\n\u001a\u00020\u000bH\u0007J\u0018\u0010\f\u001a\u00020\u00042\u0006\u0010\r\u001a\u00020\u000e2\u0006\u0010\u000f\u001a\u00020\u0010H\u0002\u00a8\u0006\u0011"}, d2 = {"Lcom/cag/emergencyactionmessenger/util/LocationHelper;", "", "()V", "formatLocation", "", "loc", "Landroid/location/Location;", "format", "locationFlow", "Lkotlinx/coroutines/flow/Flow;", "context", "Landroid/content/Context;", "toDms", "degrees", "", "isLat", "", "app_release"})
public final class LocationHelper {
    @org.jetbrains.annotations.NotNull()
    public static final com.cag.emergencyactionmessenger.util.LocationHelper INSTANCE = null;
    
    private LocationHelper() {
        super();
    }
    
    @android.annotation.SuppressLint(value = {"MissingPermission"})
    @org.jetbrains.annotations.NotNull()
    public final kotlinx.coroutines.flow.Flow<android.location.Location> locationFlow(@org.jetbrains.annotations.NotNull()
    android.content.Context context) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String formatLocation(@org.jetbrains.annotations.NotNull()
    android.location.Location loc, @org.jetbrains.annotations.NotNull()
    java.lang.String format) {
        return null;
    }
    
    private final java.lang.String toDms(double degrees, boolean isLat) {
        return null;
    }
}