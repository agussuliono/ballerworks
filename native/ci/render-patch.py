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
 testRuntimeOnly("org.junit.vintage:junit-vintage-engine:5.10.3")
 debugImplementation("androidx.compose.ui:ui-test-manifest")
}
'''
build.write_text(text)
# Run 48697765432: tes asing RenderSkorTest/RenderTahapTest
# masih lolos walau delta dan ci/ bersih dari nama itu.
# Jalur masuknya tar aset CI dari checkout: workflow lama
# mengekstraknya utuh ke native/ lalu menimpa delta di
# atasnya, dan overlay tidak menghapus berkas ekstra.
# Pembersihan lama di sini hanya menghapus *.kt di paket
# id/ballerworks/app, sehingga berkas tes asing di paket
# lain, berkas .java, .class, .jar, atau resource tes
# tetap hidup dan ikut kompilasi/eksekusi render.
# Sekarang SELURUH pohon app/src/test dibuang (delta tidak
# punya app/src/test) dan hanya harness v0.20 disalin.
test_root = root / "app" / "src" / "test"
shutil.rmtree(test_root, ignore_errors=True)
dst = test_root / "java" / "id" / "ballerworks" / "app"
dst.mkdir(parents=True, exist_ok=True)
shutil.copy2(root / "ci" / "RenderV020Test.kt", dst / "RenderV020Test.kt")
# Assert daftar kelas tes render persis sebelum Gradle jalan:
# satu berkas, satu deklarasi kelas, namanya RenderV020Test.
berkas = sorted(str(f.relative_to(test_root)) for f in test_root.rglob("*") if f.is_file())
assert berkas == ["java/id/ballerworks/app/RenderV020Test.kt"], berkas
import re
kelas = re.findall(r"^class (\w+)", (dst / "RenderV020Test.kt").read_text(), re.M)
# Kelas pembantu non-tes di berkas yang sama boleh ada;
# kelas *Test wajib persis satu: RenderV020Test.
kelas_tes = [k for k in kelas if k.endswith("Test")]
assert kelas_tes == ["RenderV020Test"], kelas
print("render patch ok: kelas tes render persis RenderV020Test")
