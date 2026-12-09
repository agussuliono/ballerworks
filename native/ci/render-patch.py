#!/usr/bin/env python3
# Patch salinan CI saja untuk render Roborazzi (APK final sudah dibangun
# sebelum patch ini): minify mati + testOptions + dependensi test.
import pathlib, shutil, sys

root = pathlib.Path(__file__).resolve().parent.parent  # native/
build = root / "app" / "build.gradle.kts"
text = build.read_text()
text = text.replace("isMinifyEnabled=true", "isMinifyEnabled=false")
text = text.replace("isShrinkResources=true", "isShrinkResources=false")
text += '''
android{
 testOptions{unitTests{
  isIncludeAndroidResources=true
  all{
   it.systemProperty("roborazzi.test.record","true")
   it.systemProperty("render.out",System.getenv("RENDER_OUT")?:"/tmp/render-out")
   it.jvmArgs("--add-opens=java.base/java.lang=ALL-UNNAMED",
    "--add-opens=java.base/java.util=ALL-UNNAMED",
    "--add-opens=java.base/java.io=ALL-UNNAMED",
    "--add-opens=java.base/java.net=ALL-UNNAMED",
    "--add-opens=java.base/java.nio=ALL-UNNAMED",
    "--add-opens=java.base/sun.nio.ch=ALL-UNNAMED",
    "--add-opens=java.base/java.awt=ALL-UNNAMED",
    "--add-opens=java.desktop/java.awt.font=ALL-UNNAMED")
  }
 }}
}
dependencies{
 testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.0")
 testImplementation("org.robolectric:robolectric:4.13")
 testImplementation(platform(libs.compose.bom))
 testImplementation("androidx.compose.ui:ui-test-junit4")
 testImplementation("androidx.test.ext:junit:1.2.1")
 testImplementation("junit:junit:4.13.2")
 debugImplementation("androidx.compose.ui:ui-test-manifest")
}
'''
build.write_text(text)
dst = root / "app" / "src" / "test" / "java" / "id" / "ballerworks" / "app"
dst.mkdir(parents=True, exist_ok=True)
for name in ("RenderV010Test.kt", "RenderV010bTest.kt"):
    shutil.copy2(root / "ci" / name, dst / name)
print("render patch ok")
