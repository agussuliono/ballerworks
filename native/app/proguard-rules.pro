# BallerWorks native: keep hanya entry point & FileProvider agar R8 optimal.
-keep class id.ballerworks.app.MainActivity { *; }
-keep class androidx.core.content.FileProvider { *; }
