package com.cag.emergencyactionmessenger.ui.screens;

@kotlin.Metadata(mv = {1, 9, 0}, k = 2, xi = 48, d1 = {"\u0000L\n\u0000\n\u0002\u0010\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\b\n\u0002\b\u0006\n\u0002\u0010\u000e\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\f\n\u0002\u0010 \n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0010\u000b\n\u0000\u001a*\u0010\u0000\u001a\u00020\u00012\u0012\u0010\u0002\u001a\u000e\u0012\u0004\u0012\u00020\u0004\u0012\u0004\u0012\u00020\u00010\u00032\f\u0010\u0005\u001a\b\u0012\u0004\u0012\u00020\u00010\u0006H\u0003\u001aX\u0010\u0007\u001a\u00020\u00012\u0006\u0010\b\u001a\u00020\u00042\u0006\u0010\t\u001a\u00020\n2\u0006\u0010\u000b\u001a\u00020\n2\f\u0010\f\u001a\b\u0012\u0004\u0012\u00020\u00010\u00062\f\u0010\r\u001a\b\u0012\u0004\u0012\u00020\u00010\u00062\f\u0010\u000e\u001a\b\u0012\u0004\u0012\u00020\u00010\u00062\f\u0010\u0005\u001a\b\u0012\u0004\u0012\u00020\u00010\u0006H\u0003\u001aB\u0010\u000f\u001a\u00020\u00012\u0006\u0010\u0010\u001a\u00020\u00112\u0006\u0010\u0012\u001a\u00020\u00112\u0006\u0010\u0013\u001a\u00020\u00112\u0012\u0010\u0014\u001a\u000e\u0012\u0004\u0012\u00020\u0011\u0012\u0004\u0012\u00020\u00010\u00032\f\u0010\u0005\u001a\b\u0012\u0004\u0012\u00020\u00010\u0006H\u0003\u001a\u001a\u0010\u0015\u001a\u00020\u00012\u0006\u0010\u0016\u001a\u00020\u00172\b\b\u0002\u0010\u0018\u001a\u00020\u0019H\u0007\u001ad\u0010\u001a\u001a\u00020\u00112\u0006\u0010\u001b\u001a\u00020\u00112\u0006\u0010\u001c\u001a\u00020\u00112\u0006\u0010\u001d\u001a\u00020\u00112\u0006\u0010\u001e\u001a\u00020\u00112\u0006\u0010\u001f\u001a\u00020\u00112\u0006\u0010 \u001a\u00020\u00112\u0006\u0010!\u001a\u00020\u00112\u0006\u0010\"\u001a\u00020\u00112\u0006\u0010#\u001a\u00020\u00112\u0006\u0010$\u001a\u00020\u00112\f\u0010%\u001a\b\u0012\u0004\u0012\u00020\u00040&\u001a,\u0010\'\u001a\u00020\u0001*\u00020(2\u0006\u0010)\u001a\u00020\u00112\f\u0010*\u001a\b\u0012\u0004\u0012\u00020\u00010\u00062\b\b\u0002\u0010+\u001a\u00020,H\u0003\u00a8\u0006-"}, d2 = {"AddCommsDialog", "", "onAdd", "Lkotlin/Function1;", "Lcom/cag/emergencyactionmessenger/ui/screens/CommsEntry;", "onDismiss", "Lkotlin/Function0;", "EditCommsDialog", "entry", "index", "", "total", "onMoveUp", "onMoveDown", "onRemove", "FillLocationDialog", "dd", "", "dms", "mgrs", "onSelect", "SendEamScreen", "viewModel", "Lcom/cag/emergencyactionmessenger/ui/AppViewModel;", "modifier", "Landroidx/compose/ui/Modifier;", "buildEamBody", "callsign", "location", "people", "defenseCapable", "securityStatus", "securityCapability", "preparedness", "medical", "mobility", "commsStatus", "commsMethods", "", "ToolButton", "Landroidx/compose/foundation/layout/RowScope;", "label", "onClick", "enabled", "", "app_release"})
public final class SendEamScreenKt {
    
    @kotlin.OptIn(markerClass = {androidx.compose.foundation.layout.ExperimentalLayoutApi.class})
    @androidx.compose.runtime.Composable()
    public static final void SendEamScreen(@org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.ui.AppViewModel viewModel, @org.jetbrains.annotations.NotNull()
    androidx.compose.ui.Modifier modifier) {
    }
    
    @androidx.compose.runtime.Composable()
    private static final void ToolButton(androidx.compose.foundation.layout.RowScope $this$ToolButton, java.lang.String label, kotlin.jvm.functions.Function0<kotlin.Unit> onClick, boolean enabled) {
    }
    
    @kotlin.OptIn(markerClass = {androidx.compose.material3.ExperimentalMaterial3Api.class})
    @androidx.compose.runtime.Composable()
    private static final void AddCommsDialog(kotlin.jvm.functions.Function1<? super com.cag.emergencyactionmessenger.ui.screens.CommsEntry, kotlin.Unit> onAdd, kotlin.jvm.functions.Function0<kotlin.Unit> onDismiss) {
    }
    
    @androidx.compose.runtime.Composable()
    private static final void FillLocationDialog(java.lang.String dd, java.lang.String dms, java.lang.String mgrs, kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSelect, kotlin.jvm.functions.Function0<kotlin.Unit> onDismiss) {
    }
    
    @androidx.compose.runtime.Composable()
    private static final void EditCommsDialog(com.cag.emergencyactionmessenger.ui.screens.CommsEntry entry, int index, int total, kotlin.jvm.functions.Function0<kotlin.Unit> onMoveUp, kotlin.jvm.functions.Function0<kotlin.Unit> onMoveDown, kotlin.jvm.functions.Function0<kotlin.Unit> onRemove, kotlin.jvm.functions.Function0<kotlin.Unit> onDismiss) {
    }
    
    @org.jetbrains.annotations.NotNull()
    public static final java.lang.String buildEamBody(@org.jetbrains.annotations.NotNull()
    java.lang.String callsign, @org.jetbrains.annotations.NotNull()
    java.lang.String location, @org.jetbrains.annotations.NotNull()
    java.lang.String people, @org.jetbrains.annotations.NotNull()
    java.lang.String defenseCapable, @org.jetbrains.annotations.NotNull()
    java.lang.String securityStatus, @org.jetbrains.annotations.NotNull()
    java.lang.String securityCapability, @org.jetbrains.annotations.NotNull()
    java.lang.String preparedness, @org.jetbrains.annotations.NotNull()
    java.lang.String medical, @org.jetbrains.annotations.NotNull()
    java.lang.String mobility, @org.jetbrains.annotations.NotNull()
    java.lang.String commsStatus, @org.jetbrains.annotations.NotNull()
    java.util.List<com.cag.emergencyactionmessenger.ui.screens.CommsEntry> commsMethods) {
        return null;
    }
}