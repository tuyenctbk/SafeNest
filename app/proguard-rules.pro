# Preserve line numbers for Play Console crash deobfuscation while hiding source file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep runtime annotations and generic signatures used by Firestore & AndroidX reflection
-keepattributes RuntimeVisibleAnnotations,Signature

# Narrowly keep Firestore POJO model classes deserialized via DocumentSnapshot.toObject()
-keep class com.example.data.ParentProfile { *; }
-keep class com.example.data.ChildProfile { *; }
-keep class com.example.data.SafetyAlert { *; }
-keep class com.example.data.DailySummary { *; }
-keep class com.example.data.UsageQuotaLedger { *; }
