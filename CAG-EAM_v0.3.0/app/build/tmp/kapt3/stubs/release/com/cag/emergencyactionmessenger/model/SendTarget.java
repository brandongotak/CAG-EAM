package com.cag.emergencyactionmessenger.model;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000\u001e\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0002\b\u0005\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\b6\u0018\u00002\u00020\u0001:\u0004\u0003\u0004\u0005\u0006B\u0007\b\u0004\u00a2\u0006\u0002\u0010\u0002\u0082\u0001\u0004\u0007\b\t\n\u00a8\u0006\u000b"}, d2 = {"Lcom/cag/emergencyactionmessenger/model/SendTarget;", "", "()V", "Group", "Individual", "ManualNumber", "None", "Lcom/cag/emergencyactionmessenger/model/SendTarget$Group;", "Lcom/cag/emergencyactionmessenger/model/SendTarget$Individual;", "Lcom/cag/emergencyactionmessenger/model/SendTarget$ManualNumber;", "Lcom/cag/emergencyactionmessenger/model/SendTarget$None;", "app_release"})
public abstract class SendTarget {
    
    private SendTarget() {
        super();
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000*\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0010\u000b\n\u0000\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0010\u000e\n\u0000\b\u0086\b\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\t\u0010\u0007\u001a\u00020\u0003H\u00c6\u0003J\u0013\u0010\b\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u0003H\u00c6\u0001J\u0013\u0010\t\u001a\u00020\n2\b\u0010\u000b\u001a\u0004\u0018\u00010\fH\u00d6\u0003J\t\u0010\r\u001a\u00020\u000eH\u00d6\u0001J\t\u0010\u000f\u001a\u00020\u0010H\u00d6\u0001R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0005\u0010\u0006\u00a8\u0006\u0011"}, d2 = {"Lcom/cag/emergencyactionmessenger/model/SendTarget$Group;", "Lcom/cag/emergencyactionmessenger/model/SendTarget;", "group", "Lcom/cag/emergencyactionmessenger/data/ContactGroupEntity;", "(Lcom/cag/emergencyactionmessenger/data/ContactGroupEntity;)V", "getGroup", "()Lcom/cag/emergencyactionmessenger/data/ContactGroupEntity;", "component1", "copy", "equals", "", "other", "", "hashCode", "", "toString", "", "app_release"})
    public static final class Group extends com.cag.emergencyactionmessenger.model.SendTarget {
        @org.jetbrains.annotations.NotNull()
        private final com.cag.emergencyactionmessenger.data.ContactGroupEntity group = null;
        
        public Group(@org.jetbrains.annotations.NotNull()
        com.cag.emergencyactionmessenger.data.ContactGroupEntity group) {
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.cag.emergencyactionmessenger.data.ContactGroupEntity getGroup() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.cag.emergencyactionmessenger.data.ContactGroupEntity component1() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.cag.emergencyactionmessenger.model.SendTarget.Group copy(@org.jetbrains.annotations.NotNull()
        com.cag.emergencyactionmessenger.data.ContactGroupEntity group) {
            return null;
        }
        
        @java.lang.Override()
        public boolean equals(@org.jetbrains.annotations.Nullable()
        java.lang.Object other) {
            return false;
        }
        
        @java.lang.Override()
        public int hashCode() {
            return 0;
        }
        
        @java.lang.Override()
        @org.jetbrains.annotations.NotNull()
        public java.lang.String toString() {
            return null;
        }
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000*\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0018\u0002\n\u0002\b\u0006\n\u0002\u0010\u000b\n\u0000\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0010\u000e\n\u0000\b\u0086\b\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\t\u0010\u0007\u001a\u00020\u0003H\u00c6\u0003J\u0013\u0010\b\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u0003H\u00c6\u0001J\u0013\u0010\t\u001a\u00020\n2\b\u0010\u000b\u001a\u0004\u0018\u00010\fH\u00d6\u0003J\t\u0010\r\u001a\u00020\u000eH\u00d6\u0001J\t\u0010\u000f\u001a\u00020\u0010H\u00d6\u0001R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0005\u0010\u0006\u00a8\u0006\u0011"}, d2 = {"Lcom/cag/emergencyactionmessenger/model/SendTarget$Individual;", "Lcom/cag/emergencyactionmessenger/model/SendTarget;", "contact", "Lcom/cag/emergencyactionmessenger/data/ContactEntity;", "(Lcom/cag/emergencyactionmessenger/data/ContactEntity;)V", "getContact", "()Lcom/cag/emergencyactionmessenger/data/ContactEntity;", "component1", "copy", "equals", "", "other", "", "hashCode", "", "toString", "", "app_release"})
    public static final class Individual extends com.cag.emergencyactionmessenger.model.SendTarget {
        @org.jetbrains.annotations.NotNull()
        private final com.cag.emergencyactionmessenger.data.ContactEntity contact = null;
        
        public Individual(@org.jetbrains.annotations.NotNull()
        com.cag.emergencyactionmessenger.data.ContactEntity contact) {
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.cag.emergencyactionmessenger.data.ContactEntity getContact() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.cag.emergencyactionmessenger.data.ContactEntity component1() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.cag.emergencyactionmessenger.model.SendTarget.Individual copy(@org.jetbrains.annotations.NotNull()
        com.cag.emergencyactionmessenger.data.ContactEntity contact) {
            return null;
        }
        
        @java.lang.Override()
        public boolean equals(@org.jetbrains.annotations.Nullable()
        java.lang.Object other) {
            return false;
        }
        
        @java.lang.Override()
        public int hashCode() {
            return 0;
        }
        
        @java.lang.Override()
        @org.jetbrains.annotations.NotNull()
        public java.lang.String toString() {
            return null;
        }
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000&\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0000\n\u0002\u0010\u000e\n\u0002\b\u0006\n\u0002\u0010\u000b\n\u0000\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\b\n\u0002\b\u0002\b\u0086\b\u0018\u00002\u00020\u0001B\r\u0012\u0006\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\u0002\u0010\u0004J\t\u0010\u0007\u001a\u00020\u0003H\u00c6\u0003J\u0013\u0010\b\u001a\u00020\u00002\b\b\u0002\u0010\u0002\u001a\u00020\u0003H\u00c6\u0001J\u0013\u0010\t\u001a\u00020\n2\b\u0010\u000b\u001a\u0004\u0018\u00010\fH\u00d6\u0003J\t\u0010\r\u001a\u00020\u000eH\u00d6\u0001J\t\u0010\u000f\u001a\u00020\u0003H\u00d6\u0001R\u0011\u0010\u0002\u001a\u00020\u0003\u00a2\u0006\b\n\u0000\u001a\u0004\b\u0005\u0010\u0006\u00a8\u0006\u0010"}, d2 = {"Lcom/cag/emergencyactionmessenger/model/SendTarget$ManualNumber;", "Lcom/cag/emergencyactionmessenger/model/SendTarget;", "phoneNumber", "", "(Ljava/lang/String;)V", "getPhoneNumber", "()Ljava/lang/String;", "component1", "copy", "equals", "", "other", "", "hashCode", "", "toString", "app_release"})
    public static final class ManualNumber extends com.cag.emergencyactionmessenger.model.SendTarget {
        @org.jetbrains.annotations.NotNull()
        private final java.lang.String phoneNumber = null;
        
        public ManualNumber(@org.jetbrains.annotations.NotNull()
        java.lang.String phoneNumber) {
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String getPhoneNumber() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final java.lang.String component1() {
            return null;
        }
        
        @org.jetbrains.annotations.NotNull()
        public final com.cag.emergencyactionmessenger.model.SendTarget.ManualNumber copy(@org.jetbrains.annotations.NotNull()
        java.lang.String phoneNumber) {
            return null;
        }
        
        @java.lang.Override()
        public boolean equals(@org.jetbrains.annotations.Nullable()
        java.lang.Object other) {
            return false;
        }
        
        @java.lang.Override()
        public int hashCode() {
            return 0;
        }
        
        @java.lang.Override()
        @org.jetbrains.annotations.NotNull()
        public java.lang.String toString() {
            return null;
        }
    }
    
    @kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u0000\f\n\u0002\u0018\u0002\n\u0002\u0018\u0002\n\u0002\b\u0002\b\u00c6\u0002\u0018\u00002\u00020\u0001B\u0007\b\u0002\u00a2\u0006\u0002\u0010\u0002\u00a8\u0006\u0003"}, d2 = {"Lcom/cag/emergencyactionmessenger/model/SendTarget$None;", "Lcom/cag/emergencyactionmessenger/model/SendTarget;", "()V", "app_release"})
    public static final class None extends com.cag.emergencyactionmessenger.model.SendTarget {
        @org.jetbrains.annotations.NotNull()
        public static final com.cag.emergencyactionmessenger.model.SendTarget.None INSTANCE = null;
        
        private None() {
        }
    }
}