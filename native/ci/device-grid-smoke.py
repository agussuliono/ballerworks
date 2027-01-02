"""Smoke exact shipped QA APK using Android's actual permission UI and MediaStore."""
import pathlib, re, subprocess, time, xml.etree.ElementTree as ET, zlib, struct
OUT=pathlib.Path("grid-device-out"); OUT.mkdir(exist_ok=True)
PKG="id.ballerworks.native.qa.polish.preview"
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
def find(predicate, label, seconds=40):
    end=time.monotonic()+seconds
    while time.monotonic()<end:
        crash=adb("logcat","-d","-b","crash").decode(errors="replace")
        if "Process: "+PKG in crash:
            snap("app-crashed")
            raise AssertionError(crash)
        root=tree()
        if root is not None:
            for node in root.iter("node"):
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
    assert shell("pidof",PKG,check=False).strip(),"App not running"
    crash=adb("logcat","-d","-b","crash").decode(errors="replace")
    assert "Process: "+PKG not in crash,crash
def png(path,r,g,b):
    def chunk(t,v):return struct.pack(">I",len(v))+t+v+struct.pack(">I",zlib.crc32(t+v)&0xffffffff)
    data=zlib.compress((b"\0"+bytes([r,g,b])*200)*160)
    path.write_bytes(b"\x89PNG\r\n\x1a\n"+chunk(b"IHDR",struct.pack(">2I5B",200,160,8,2,0,0,0))+chunk(b"IDAT",data)+chunk(b"IEND",b""))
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
    shell("am","force-stop",PKG)
    sdk=int(shell("getprop","ro.build.version.sdk").strip())
    shell("pm","grant",PKG,"android.permission.READ_MEDIA_IMAGES" if sdk>=33 else "android.permission.READ_EXTERNAL_STORAGE")
    menu()
    find(text_is("Pilih Foto"),"gallery-title")
    find(text_is("Belum ada foto"),"empty-gallery")
    assert_alive();snap("03-open-gallery")
    # Scan actual MediaStore files, not a fake ContentProvider.
    shell("am","force-stop",PKG)
    shell("mkdir","-p","/sdcard/DCIM/BWQA")
    for i in range(6):
        p=OUT/f"seed-{i}.png"
        png(p,25*i,110,180)
        remote=f"/sdcard/DCIM/BWQA/{p.name}"
        adb("push",str(p),remote)
        shell("am","broadcast","-a","android.intent.action.MEDIA_SCANNER_SCAN_FILE","-d","file://"+remote,check=False)
    time.sleep(6)
    media=shell("content","query","--uri","content://media/external/images/media","--projection","_id:_display_name",check=False)
    (OUT/"mediastore.txt").write_text(media)
    assert "seed-" in media,"MediaStore did not index seeded files"
    menu()
    tap(find(text_is("Pilih folder"),"folder-control"))
    find(text_is("Folder"),"folder-sheet");snap("04a-folder")
    tap(find(text_is("Tutup folder"),"close-folder"))
    tap(find(text_is("Urutkan foto"),"sort-control"))
    find(text_is("Urutan Terbaru"),"default-sort");snap("04b-sort")
    tap(find(text_is("Tutup urutan"),"close-sort"))
    tap(find(text_is("Foto 1"),"photo-1"))
    tap(find(text_is("Foto 2"),"photo-2"))
    snap("04-selected")
    tap(find(lambda a:"Selesai memilih" in a.get("content-desc","") or a.get("text")=="Selesai","done"))
    first=find(lambda a:a.get("text")=="Mengerti" or "Foto 1 dari 2" in a.get("content-desc",""),"editor-or-tutorial")
    if first.get("text")=="Mengerti":tap(first)
    find(lambda a:"Foto 1 dari 2" in a.get("content-desc",""),"editor-photo")
    assert_alive();snap("05-editor")
    shell("input","keyevent","4")
    find(text_is("Pilih Foto"),"back-to-gallery")
    assert_alive();snap("06-return-gallery")
    print("PASS: menu, permission denial, full grant, real MediaStore, selection and editor")
try:main()
finally:
    (OUT/"crash.txt").write_bytes(adb("logcat","-d","-b","crash",check=False))
    (OUT/"logcat.txt").write_bytes(adb("logcat","-d","-t","1500",check=False))
