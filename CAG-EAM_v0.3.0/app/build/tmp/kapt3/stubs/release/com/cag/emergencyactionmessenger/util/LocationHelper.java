package com.cag.emergencyactionmessenger.util;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000B\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0002\n\u0002\u0010\u0006\n\u0000\n\u0002\u0010\u0011\n\u0002\u0010\u000e\n\u0002\b\u0006\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\t\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0002\b\u0002\b\u00c6\u0002\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002J(\u0010\r\u001a\u0014\u0012\u0004\u0012\u00020\u0007\u0012\u0004\u0012\u00020\u0007\u0012\u0004\u0012\u00020\u00070\u000e2\u0006\u0010\u000f\u001a\u00020\u00102\u0006\u0010\u0011\u001a\u00020\u0007J\u000e\u0010\u0012\u001a\u00020\u00072\u0006\u0010\u0013\u001a\u00020\u0004J\u0016\u0010\u0014\u001a\u00020\u00072\u0006\u0010\u000f\u001a\u00020\u00102\u0006\u0010\u0015\u001a\u00020\u0007J\u0016\u0010\u0016\u001a\u00020\u00072\u0006\u0010\u0017\u001a\u00020\u00042\u0006\u0010\u0018\u001a\u00020\u0004J\u0016\u0010\u0019\u001a\b\u0012\u0004\u0012\u00020\u00100\u001a2\u0006\u0010\u001b\u001a\u00020\u001cH\u0007J\u0018\u0010\u001d\u001a\u00020\u00072\u0006\u0010\u001e\u001a\u00020\u00042\u0006\u0010\u001f\u001a\u00020 H\u0002J\u0016\u0010!\u001a\u00020\u00072\u0006\u0010\u0017\u001a\u00020\u00042\u0006\u0010\u0018\u001a\u00020\u0004R\u000e\u0010\u0003\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u0016\u0010\u0005\u001a\b\u0012\u0004\u0012\u00020\u00070\u0006X\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\bR\u000e\u0010\t\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\n\u001a\u00020\u0004X\u0082T\u00a2\u0006\u0002\n\u0000R\u000e\u0010\u000b\u001a\u00020\u0007X\u0082T\u00a2\u0006\u0002\n\u0000R\u0016\u0010\f\u001a\b\u0012\u0004\u0012\u00020\u00070\u0006X\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\b\u00a8\u0006\""}, d2 = {"Lcom/cag/emergencyactionmessenger/util/LocationHelper;", "", "()V", "A", "", "COL_LETTERS", "", "", "[Ljava/lang/String;", "E2", "K0", "LAT_BANDS", "ROW_LETTERS", "formatAll", "Lkotlin/Triple;", "loc", "Landroid/location/Location;", "gpsFormat", "formatElevation", "meters", "formatLocation", "format", "formatMGRS", "lat", "lon", "locationFlow", "Lkotlinx/coroutines/flow/Flow;", "context", "Landroid/content/Context;", "toDms", "degrees", "isLat", "", "toMGRS", "app_release"})
public final class LocationHelper {
    private static final double A = 6378137.0;
    private static final double E2 = 0.00669437999014;
    private static final double K0 = 0.9996;
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String LAT_BANDS = "CDEFGHJKLMNPQRSTUVWX";
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String[] COL_LETTERS = {"ABCDEFGH", "JKLMNPQR", "STUVWXYZ"};
    @org.jetbrains.annotations.NotNull()
    private static final java.lang.String[] ROW_LETTERS = {"ABCDEFGHJKLMNPQRSTUV", "FGHJKLMNPQRSTUVABCDE"};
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
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String formatMGRS(double lat, double lon) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String formatElevation(double meters) {
        return null;
    }
    
    /**
     * Returns (formattedLine1, mgrs, elevation). Elevation is empty when unavailable.
     */
    @org.jetbrains.annotations.NotNull()
    public final kotlin.Triple<java.lang.String, java.lang.String, java.lang.String> formatAll(@org.jetbrains.annotations.NotNull()
    android.location.Location loc, @org.jetbrains.annotations.NotNull()
    java.lang.String gpsFormat) {
        return null;
    }
    
    @org.jetbrains.annotations.NotNull()
    public final java.lang.String toMGRS(double lat, double lon) {
        return null;
    }
    
    private final java.lang.String toDms(double degrees, boolean isLat) {
        return null;
    }
}