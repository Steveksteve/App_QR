# Room, WorkManager, OkHttp et ML Kit fournissent leurs propres règles R8.
# On garde les noms des enums stockés en base (Verdict, FindingType…) car ils sont
# relus avec valueOf().
-keepclassmembers enum com.qrsafepro.app.domain.model.** { *; }
