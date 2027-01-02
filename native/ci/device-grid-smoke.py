"""Smoke exact shipped QA APK using Android's actual permission UI and MediaStore."""
import pathlib, re, subprocess, time, xml.etree.ElementTree as ET
OUT=pathlib.Path("grid-device-out"); OUT.mkdir(exist_ok=True)
PKG="id.ballerworks.native.qa.precision.preview"
def adb(*args, check=True):
    return subprocess.run(["adb",*args],check=check,stdout=subprocess.PIPE,stderr=subprocess.STDOUT).stdout
def shell(*args,check=True):
    return adb("shell",*args,check=check).decode(errors="replace")
def snap(name):
    (OUT/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))
def tree():
    shell("uiautomator","dump","/sdcard/bw-window.xml", check=False)
    data=adb("exec-out","cat","/sdcard/bw-window.xml",check=False)
    (OUT/"latest-window.xml").write_bytes(data)
    try:return ET.fromstring(data)
    except ET.ParseError:return None
def check_app_anr():
    events=adb("logcat","-d","-b","events","-s","am_anr",check=False).decode(errors="replace")
    assert not any(PKG in line for line in events.splitlines() if "am_anr" in line),events
def find(predicate, label, seconds=40):
    end=time.monotonic()+seconds
    launcher_waited=False
    while time.monotonic()<end:
        check_app_anr()
        crash=adb("logcat","-d","-b","crash").decode(errors="replace")
        if "Process: "+PKG in crash:
            snap("app-crashed")
            raise AssertionError(crash)
        root=tree()
        if root is not None:
            # A fresh API34 emulator has occasionally overlaid its *own* Pixel
            # Launcher ANR on a successfully rendered BallerWorks home. Record
            # the exact system dialog and allow one Wait, never an app ANR.
            nodes=list(root.iter("node"))
            if label=="home" and not launcher_waited and any(
                n.get("package")=="android" and n.get("resource-id")=="android:id/alertTitle"
                and n.get("text")=="Pixel Launcher isn't responding" for n in nodes):
                wait=next((n.attrib for n in nodes if n.get("package")=="android"
                    and n.get("resource-id")=="android:id/aerr_wait"),None)
                if wait is not None:
                    snap("system-pixel-launcher-anr")
                    (OUT/"system-pixel-launcher-anr.xml").write_bytes((OUT/"latest-window.xml").read_bytes())
                    print("INFRA: Pixel Launcher ANR; waited once, still require all BallerWorks checks")
                    tap(wait)
                    launcher_waited=True
                    time.sleep(2)
                    continue
            for node in nodes:
                if predicate(node.attrib):
                    return node.attrib
        time.sleep(1)
    snap("missing-"+re.sub(r"[^a-zA-Z0-9]+","-",label))
    raise AssertionError("UI missing: "+label)
def tap(a):
    x1,y1,x2,y2=map(int,re.findall(r"\d+",a["bounds"]))
    shell("input","tap",str((x1+x2)//2),str((y1+y2)//2))
def text_is(value):
    return lambda a:a.get("text")==value or a.get("content-desc")==value
def start_home():
    shell("am","start","-W","-n",PKG+"/id.ballerworks.app.MainActivity")
    find(lambda a:"BallerWorks — sentuh untuk membuka menu" in a.get("content-desc","") or a.get("text")=="BallerWorks","home")
def open_menu(label):
    tap(find(lambda a:"BallerWorks — sentuh untuk membuka menu" in a.get("content-desc","") or a.get("text")=="BallerWorks","home-menu"))
    tap(find(lambda a:label+" — buka "+label in a.get("content-desc","") or a.get("text")==label,"menu-"+label))
def menu():
    start_home()
    open_menu("Grid Foto")
def checked_theme(root,theme):
    # Compose exports the radio state on the parent and the human-readable
    # label on a descendant. Assert one and only one checked theme radio.
    if root is None:return False
    names={"Tema Gelap","Tema Terang","Tema Sesuai Sistem"}
    states={}
    for node in root.iter("node"):
        if node.get("checkable")!="true":continue
        labels={child.get("content-desc") for child in node.iter("node")}&names
        if len(labels)==1:
            states[labels.pop()]=node.get("checked")=="true" or node.get("selected")=="true"
    return set(states)==names and [k for k,v in states.items() if v]==["Tema "+theme]
def wait_checked_theme(theme):
    end=time.monotonic()+35
    while time.monotonic()<end:
        assert_alive()
        if checked_theme(tree(),theme):return
        time.sleep(1)
    snap("missing-theme-selected")
    raise AssertionError("Expected exactly one checked theme: "+theme)
def workspace_smoke():
    start_home()
    tap(find(lambda a:"Case Sisa Awal:" in a.get("content-desc",""),"sisa-case"))
    tap(find(text_is("Angka 7"),"key-7"))
    find(lambda a:"Case Sisa Awal: 7" in a.get("content-desc",""),"value-7")
    snap("00a-numpad")
    tap(find(text_is("Tutup numpad"),"close-numpad"))
    # Physical recording reproduced: context controls and weekend coexist.
    tap(find(text_is("Akhir Pekan"),"weekend-on"))
    tap(find(lambda a:"Shift 1 — ketuk untuk mengubah" in a.get("content-desc",""),"shift-context"))
    tap_target=find(text_is("Shift 2"),"shift-option")
    snap("00d-weekend-shift")
    tap(tap_target)
    find(lambda a:"Shift 2 — ketuk untuk mengubah" in a.get("content-desc",""),"shift-changed")
    tap(find(lambda a:"Mesin — ketuk untuk mengubah" in a.get("content-desc","") or
        a.get("content-desc","").endswith(" — ketuk untuk mengubah") and
        not a.get("content-desc","").startswith("Shift") and
        not re.match(r"\d{2}/\d{2}/\d{4}",a.get("content-desc","")),"machine-context"))
    machine=find(text_is("Nama mesin"),"machine-field")
    tap(machine)
    shell("input","text","BWQA")
    find(lambda a:"BWQA" in a.get("text","") or a.get("content-desc","").startswith("BWQA"),"machine-typed")
    (OUT/"machine-ime.txt").write_text(shell("dumpsys","input_method"))
    snap("00e-weekend-machine-ime")
    tap(find(lambda a:a.get("package")==PKG and text_is("Selesai")(a),"machine-done"))
    find(lambda a:"BWQA — ketuk untuk mengubah" in a.get("content-desc",""),"machine-saved")
    tap(find(lambda a:re.match(r"\d{2}/\d{2}/\d{4} — ketuk untuk mengubah",a.get("content-desc","")) is not None,"date-context"))
    find(text_is("Pilih tanggal"),"date-band")
    snap("00f-weekend-date")
    tap(find(lambda a:a.get("package")==PKG and text_is("Selesai")(a),"date-done"))
    tap(find(text_is("Akhir Pekan"),"weekend-off"))
    assert_alive()
    print("PASS: actual weekend, shift, machine keyboard and date context")
    tap(find(text_is("Lihat Rincian"),"open-report"))
    find(text_is("Rincian Laporan"),"report")
    snap("00b-report")
    tap(find(text_is("Tutup Rincian"),"close-report"))
    open_menu("Pengaturan")
    find(text_is("Pengaturan"),"settings")
    theme="Gelap" if int(shell("getprop","ro.build.version.sdk").strip())<34 else "Terang"
    tap(find(text_is("Tema "+theme),"theme-"+theme))
    wait_checked_theme(theme)
    (OUT/("00c-settings-"+theme.lower()+".xml")).write_bytes((OUT/"latest-window.xml").read_bytes())
    snap("00c-settings-"+theme.lower())
    tap(find(text_is("Kembali dari Pengaturan"),"settings-back"))
    assert_alive()
    print("PASS: actual home input, numpad, report, settings and "+theme)
def assert_alive():
    check_app_anr()
    assert shell("pidof",PKG,check=False).strip(),"App not running"
    crash=adb("logcat","-d","-b","crash").decode(errors="replace")
    assert "Process: "+PKG not in crash,crash
def publish_media_fixture():
    # Separate synthetic owner: do not give BallerWorks extra rights or
    # scan pending files produced by adb push on Android 11.
    output=shell("am","instrument","-w","-r","id.ballerworks.qa.mediafixture/.SeedInstrumentation")
    (OUT/"seed-instrumentation.txt").write_text(output)
    assert "Published six synthetic MediaStore images" in output,output
    # Raw instrumentation emits the result code; pretty output does not.
    codes=re.findall(r"INSTRUMENTATION_CODE:\s*(-?\d+)",output)
    assert not codes or codes==["-1"],output
    expected=[(f"seed-{i}.png","0","id.ballerworks.qa.mediafixture") for i in range(6)]
    deadline=time.monotonic()+45
    while time.monotonic()<deadline:
        media=shell("content","query","--uri","content://media/external/images/media",
            "--projection","_id:_display_name:is_pending:owner_package_name",check=False)
        (OUT/"mediastore.txt").write_text(media)
        rows=re.findall(r"_display_name=(seed-[0-5]\.png), is_pending=(\d+), owner_package_name=([^\s,]+)",media)
        if sorted(rows)==expected:
            print("PASS: six published photos owned by independent fixture")
            return
        time.sleep(2)
    raise AssertionError("Test MediaStore did not publish six exact fixture rows")
def main():
    adb("logcat","-c")
    shell("pm","clear",PKG)
    workspace_smoke()
    menu()
    # Deny first, exercise actual denial handling; then relaunch with full permission.
    deny=find(lambda a:a.get("resource-id","").endswith(":id/permission_deny_button"),"permission-deny")
    snap("01-permission-dialog")
    tap(deny)
    find(text_is("Pilih foto dengan aman"),"denied")
    assert_alive();snap("02-denied")
    # Use the real Android permission dialog for the regrant. Both the
    # Android 11 and Android 14 permission controllers have full-access choices.
    tap(find(text_is("Izinkan Galeri"),"allow-gallery"))
    allow=find(lambda a:a.get("resource-id","").endswith((":id/permission_allow_button",":id/permission_allow_all_button"))
        or a.get("text") in {"Allow","Allow all"},"permission-allow-full")
    snap("02b-permission-regrant")
    tap(allow)
    find(text_is("Pilih Foto"),"gallery-title")
    find(text_is("Belum ada foto"),"empty-gallery")
    assert_alive();snap("03-open-gallery")
    (OUT/"permissions.txt").write_text(shell("dumpsys","package",PKG)+"\n"+shell("cmd","appops","get",PKG))
    # Relaunch after publishing, identical to the previously failing path.
    shell("am","force-stop",PKG)
    publish_media_fixture()
    menu()
    for i in range(1,7):
        find(text_is(f"Foto {i}"),f"photo-{i}")
    snap("04-loaded")
    tap(find(text_is("Pilih folder"),"folder-control"))
    find(text_is("Folder"),"folder-sheet");snap("04a-folder")
    tap(find(text_is("Tutup folder"),"close-folder"))
    tap(find(text_is("Urutkan foto"),"sort-control"))
    find(text_is("Urutan Terbaru"),"default-sort");snap("04b-sort")
    tap(find(text_is("Tutup urutan"),"close-sort"))
    tap(find(text_is("Foto 1"),"photo-1"))
    tap(find(text_is("Foto 2"),"photo-2"))
    find(lambda a:"Selesai memilih 2 foto" in a.get("content-desc",""),"two-selected")
    snap("04-selected")
    tap(find(lambda a:"Selesai memilih" in a.get("content-desc","") or a.get("text")=="Selesai","done"))
    first=find(lambda a:a.get("text")=="Mengerti" or "Foto 1 dari 2" in a.get("content-desc",""),"editor-or-tutorial")
    if first.get("text")=="Mengerti":tap(first)
    find(lambda a:"Foto 1 dari 2" in a.get("content-desc",""),"editor-photo")
    assert_alive();snap("05-editor")
    shell("input","keyevent","4")
    find(text_is("Pilih Foto"),"back-to-gallery")
    assert_alive()
    find(lambda a:"Selesai memilih 2 foto" in a.get("content-desc",""),"selection-retained")
    snap("06-return-gallery")
    print("PASS: menu, permission denial, full grant, real MediaStore, selection and editor")
if __name__=="__main__":
    try:main()
    finally:
        (OUT/"crash.txt").write_bytes(adb("logcat","-d","-b","crash",check=False))
        (OUT/"logcat.txt").write_bytes(adb("logcat","-d","-t","1500",check=False))
        (OUT/"anr-events.txt").write_bytes(adb("logcat","-d","-b","events","-s","am_anr",check=False))
