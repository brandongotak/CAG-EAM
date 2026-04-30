package com.cag.emergencyactionmessenger.ui.composables;

@kotlin.Metadata(mv = {1, 9, 0}, k = 2, xi = 48, d1 = {"\u0000P\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0010\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\u0004\n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\t\n\u0002\b\t\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0003\n\u0002\u0018\u0002\n\u0002\b\u0005\u001a,\u0010\u0005\u001a\u00020\u00062\u0006\u0010\u0007\u001a\u00020\b2\u0006\u0010\t\u001a\u00020\b2\u0012\u0010\n\u001a\u000e\u0012\u0004\u0012\u00020\b\u0012\u0004\u0012\u00020\u00060\u000bH\u0007\u001a6\u0010\f\u001a\u00020\u00062\u0006\u0010\u0007\u001a\u00020\b2\u0006\u0010\r\u001a\u00020\b2\u0012\u0010\u000e\u001a\u000e\u0012\u0004\u0012\u00020\b\u0012\u0004\u0012\u00020\u00060\u000b2\b\b\u0002\u0010\u000f\u001a\u00020\u0010H\u0007\u001a;\u0010\u0011\u001a\u00020\u00062\f\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\u00140\u00132\b\u0010\u0015\u001a\u0004\u0018\u00010\u00162\u0014\u0010\u0017\u001a\u0010\u0012\u0006\u0012\u0004\u0018\u00010\u0014\u0012\u0004\u0012\u00020\u00060\u000bH\u0007\u00a2\u0006\u0002\u0010\u0018\u001a\"\u0010\u0019\u001a\u00020\u00062\u0006\u0010\u001a\u001a\u00020\b2\u0006\u0010\u001b\u001a\u00020\b2\b\b\u0002\u0010\u000f\u001a\u00020\u0010H\u0007\u001a:\u0010\u001c\u001a\u00020\u00062\u0006\u0010\u0007\u001a\u00020\b2\f\u0010\u001d\u001a\b\u0012\u0004\u0012\u00020\b0\u00132\u0006\u0010\t\u001a\u00020\b2\u0012\u0010\n\u001a\u000e\u0012\u0004\u0012\u00020\b\u0012\u0004\u0012\u00020\u00060\u000bH\u0007\u001a@\u0010\u001e\u001a\u00020\u00062\f\u0010\u0012\u001a\b\u0012\u0004\u0012\u00020\u00140\u00132\f\u0010\u001f\u001a\b\u0012\u0004\u0012\u00020 0\u00132\u0006\u0010!\u001a\u00020\"2\u0012\u0010#\u001a\u000e\u0012\u0004\u0012\u00020\"\u0012\u0004\u0012\u00020\u00060\u000bH\u0007\u001a\u001e\u0010$\u001a\u00020\u00062\u0006\u0010%\u001a\u00020&2\u0006\u0010\u0007\u001a\u00020\b2\u0006\u0010\'\u001a\u00020\b\u001a\u0015\u0010(\u001a\u00020\u00012\u0006\u0010)\u001a\u00020\bH\u0002\u00a2\u0006\u0002\u0010*\"\u0010\u0010\u0000\u001a\u00020\u0001X\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\u0002\"\u0010\u0010\u0003\u001a\u00020\u0001X\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\u0002\"\u0010\u0010\u0004\u001a\u00020\u0001X\u0082\u0004\u00a2\u0006\u0004\n\u0002\u0010\u0002\u00a8\u0006+"}, d2 = {"StatusGreen", "Landroidx/compose/ui/graphics/Color;", "J", "StatusRed", "StatusYellow", "ColorChoice", "", "label", "", "selected", "onSelected", "Lkotlin/Function1;", "DeadEndButton", "message", "onMessage", "modifier", "Landroidx/compose/ui/Modifier;", "GroupSelector", "groups", "", "Lcom/cag/emergencyactionmessenger/data/ContactGroupEntity;", "selectedId", "", "onSelect", "(Ljava/util/List;Ljava/lang/Long;Lkotlin/jvm/functions/Function1;)V", "MessageCard", "title", "body", "SegmentedChoice", "options", "SendTargetSelector", "contacts", "Lcom/cag/emergencyactionmessenger/data/ContactEntity;", "target", "Lcom/cag/emergencyactionmessenger/model/SendTarget;", "onTargetChange", "copyToClipboard", "context", "Landroid/content/Context;", "text", "statusColor", "option", "(Ljava/lang/String;)J", "app_release"})
public final class CommonKt {
    private static final long StatusRed = 0L;
    private static final long StatusYellow = 0L;
    private static final long StatusGreen = 0L;
    
    private static final long statusColor(java.lang.String option) {
        return 0L;
    }
    
    @androidx.compose.runtime.Composable()
    public static final void ColorChoice(@org.jetbrains.annotations.NotNull()
    java.lang.String label, @org.jetbrains.annotations.NotNull()
    java.lang.String selected, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSelected) {
    }
    
    @androidx.compose.runtime.Composable()
    public static final void SegmentedChoice(@org.jetbrains.annotations.NotNull()
    java.lang.String label, @org.jetbrains.annotations.NotNull()
    java.util.List<java.lang.String> options, @org.jetbrains.annotations.NotNull()
    java.lang.String selected, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onSelected) {
    }
    
    @androidx.compose.runtime.Composable()
    public static final void MessageCard(@org.jetbrains.annotations.NotNull()
    java.lang.String title, @org.jetbrains.annotations.NotNull()
    java.lang.String body, @org.jetbrains.annotations.NotNull()
    androidx.compose.ui.Modifier modifier) {
    }
    
    @androidx.compose.runtime.Composable()
    public static final void DeadEndButton(@org.jetbrains.annotations.NotNull()
    java.lang.String label, @org.jetbrains.annotations.NotNull()
    java.lang.String message, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super java.lang.String, kotlin.Unit> onMessage, @org.jetbrains.annotations.NotNull()
    androidx.compose.ui.Modifier modifier) {
    }
    
    /**
     * GroupSelector is defined here so both GroupsScreen and SendTargetSelector can use it.
     */
    @androidx.compose.runtime.Composable()
    public static final void GroupSelector(@org.jetbrains.annotations.NotNull()
    java.util.List<com.cag.emergencyactionmessenger.data.ContactGroupEntity> groups, @org.jetbrains.annotations.Nullable()
    java.lang.Long selectedId, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.cag.emergencyactionmessenger.data.ContactGroupEntity, kotlin.Unit> onSelect) {
    }
    
    @androidx.compose.runtime.Composable()
    public static final void SendTargetSelector(@org.jetbrains.annotations.NotNull()
    java.util.List<com.cag.emergencyactionmessenger.data.ContactGroupEntity> groups, @org.jetbrains.annotations.NotNull()
    java.util.List<com.cag.emergencyactionmessenger.data.ContactEntity> contacts, @org.jetbrains.annotations.NotNull()
    com.cag.emergencyactionmessenger.model.SendTarget target, @org.jetbrains.annotations.NotNull()
    kotlin.jvm.functions.Function1<? super com.cag.emergencyactionmessenger.model.SendTarget, kotlin.Unit> onTargetChange) {
    }
    
    public static final void copyToClipboard(@org.jetbrains.annotations.NotNull()
    android.content.Context context, @org.jetbrains.annotations.NotNull()
    java.lang.String label, @org.jetbrains.annotations.NotNull()
    java.lang.String text) {
    }
}